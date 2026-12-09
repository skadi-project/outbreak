package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.3.1 (S39.1): обратное отображение кодов носителя ({@link MobOrigins#idFor},
 * {@link MobOrigins#typeFor}).
 *
 * <p>Юнит-тест невозможен: test classpath не содержит Minecraft
 * (build.gradle «does not use NeoForge API»), реестры недоступны в JUnit —
 * покрытие GameTest'ом (допущение записано в PROGRESS.md).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class MobOriginsGameTest {

    /**
     * Каждый код из карты даёт непустой идентификатор и тип сущности,
     * каждая запись карты имеет обратный код; неизвестные коды
     * (0, 12-20, 27-30) — пустые.
     */
    @GameTest(template = "empty_test", batch = "s391Origins")
    public static void reverseMappingCoversAllCodes(GameTestHelper helper) {
        // Каждая запись карты: id -> code -> id (обратный код) и непустой тип
        for (String id : MobOrigins.idsInRange(1, 30)) {
            int code = MobOrigins.codeForId(id);
            helper.assertTrue(code >= 1 && code <= 30,
                    "Код " + id + " вне диапазона: " + code);
            helper.assertTrue(id.equals(MobOrigins.idFor(code)),
                    "Обратный код " + code + " даёт " + MobOrigins.idFor(code)
                            + ", ожидался " + id);
            EntityType<?> type = MobOrigins.typeFor(code);
            helper.assertTrue(type != null,
                    "Код " + code + " (" + id + ") не даёт тип сущности");
        }
        // Неизвестные коды: и идентификатор, и тип пустые
        for (int code = 0; code <= 30; code++) {
            if (MobOrigins.idFor(code) != null) {
                continue;
            }
            helper.assertTrue(MobOrigins.typeFor(code) == null,
                    "Неизвестный код " + code + " дал тип сущности");
        }
        helper.succeed();
    }
}
