package com.skadiproject.outbreak;

import com.mojang.serialization.DataResult;
import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest обработки ошибок яиц (S24.4): яйцо с неизвестным видом или
 * носителем, некорректный путь origin, битый компонент, сбой цвета —
 * сервер не падает, зомби из мусора не создаётся, предупреждение в лог
 * одно на идентификатор.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class EggErrorGameTest {

    /** Яйцо с заданным компонентом (null — без компонента). */
    private static ItemStack egg(ZombieSpawn spawn) {
        ItemStack stack = new ItemStack(Outbreak.INFECTED_ZOMBIE_EGG.get());
        if (spawn != null) {
            stack.set(Outbreak.ZOMBIE_SPAWN.get(), spawn);
        }
        return stack;
    }

    /** Яйцо с неизвестным видом: зомби не создаётся, повтор не падает. */
    @GameTest(template = "empty_test", batch = "s244EggErrors")
    public static void unknownVariantDoesNotSpawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos target = helper.absolutePos(new BlockPos(1, 1, 1));
        ZombieSpawn unknown = ZombieSpawn.forVariant("unknown_kind_s244");

        InfectedZombie zombie = InfectedZombieEggItem.spawnZombie(level, target, unknown);
        helper.assertTrue(zombie == null, "Неизвестный вид не должен создавать зомби");
        InfectedZombie again = InfectedZombieEggItem.spawnZombie(level, target, unknown);
        helper.assertTrue(again == null, "Повторный призыв неизвестного вида — тоже без зомби");
        helper.succeed();
    }

    /** Яйцо с неизвестным носителем (валидный путь, нет в реестре). */
    @GameTest(template = "empty_test", batch = "s244EggErrors")
    public static void unknownCarrierDoesNotSpawn(GameTestHelper helper) {
        InfectedZombie zombie = InfectedZombieEggItem.spawnZombie(helper.getLevel(),
                helper.absolutePos(new BlockPos(1, 1, 1)), ZombieSpawn.forOrigin("unknown_beast_s244"));
        helper.assertTrue(zombie == null, "Неизвестный носитель не должен создавать зомби");
        helper.succeed();
    }

    /**
     * Некорректный путь origin («minecraft:cow»): без проверки
     * {@code ResourceLocation.withDefaultNamespace} в codeForId бросал
     * InvalidPathException и ронял сервер. Регрессионная охрана S24.4.
     */
    @GameTest(template = "empty_test", batch = "s244EggErrors")
    public static void invalidCarrierPathDoesNotSpawn(GameTestHelper helper) {
        InfectedZombie zombie = InfectedZombieEggItem.spawnZombie(helper.getLevel(),
                helper.absolutePos(new BlockPos(1, 1, 1)), ZombieSpawn.forOrigin("minecraft:cow"));
        helper.assertTrue(zombie == null, "Некорректный путь носителя — без зомби и без падения");
        helper.succeed();
    }

    /**
     * Некорректный компонент: типы полей не совпадают — кодек возвращает
     * ошибку разбора (не исключение); валидная строка с неизвестным видом
     * разбирается и отклоняется позже, при призыве.
     */
    @GameTest(template = "empty_test", batch = "s244EggErrors")
    public static void corruptedComponentIsRejectedNotCrash(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);

        CompoundTag notAString = new CompoundTag();
        notAString.putInt("variant", 123);
        DataResult<ZombieSpawn> bad = ZombieSpawn.CODEC.parse(ops, notAString);
        helper.assertTrue(bad.error().isPresent(),
                "Битый компонент (число вместо строки) — ошибка разбора, не исключение");

        CompoundTag objectField = new CompoundTag();
        objectField.put("origin", new CompoundTag());
        DataResult<ZombieSpawn> bad2 = ZombieSpawn.CODEC.parse(ops, objectField);
        helper.assertTrue(bad2.error().isPresent(),
                "Битый компонент (объект вместо строки) — ошибка разбора, не исключение");

        CompoundTag unknownKind = new CompoundTag();
        unknownKind.putString("variant", "no_such_kind_s244");
        DataResult<ZombieSpawn> ok = ZombieSpawn.CODEC.parse(ops, unknownKind);
        helper.assertTrue(ok.result().isPresent(),
                "Строковый компонент с неизвестным видом разбирается — отклоняется при призыве");
        helper.succeed();
    }

    /** Стек без компонента (или после сброса битого) — базовое яйцо. */
    @GameTest(template = "empty_test", batch = "s244EggErrors")
    public static void missingComponentIsBaseEgg(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        InfectedZombie zombie = InfectedZombieEggItem.spawnZombie(
                level, helper.absolutePos(new BlockPos(1, 1, 1)), null);
        helper.assertTrue(zombie != null, "Стек без компонента — базовый зомби создаётся");
        if (zombie != null) {
            helper.assertTrue(zombie.getOrigin() == MobOrigins.ZOMBIE,
                    "Без компонента origin — заражённый зомби");
            helper.assertTrue(ZombieVariants.BASE_ID.equals(zombie.getVariantId()),
                    "Без компонента вид — базовый");
        }
        // Базовый цвет (не должен быть затронут обработкой ошибок)
        helper.assertTrue((EggColors.primary(egg(null)) >>> 24) == 0xFF,
                "Цвет базового яйца непрозрачный");
        helper.succeed();
    }

    /**
     * Ошибка создания иконки: мусорный origin/вид — запасной цвет,
     * альфа непрозрачная (иначе «невидимое яйцо»), без исключений.
     */
    @GameTest(template = "empty_test", batch = "s244EggErrors")
    public static void corruptedOriginColorFallsBack(GameTestHelper helper) {
        int primary = EggColors.primary(egg(ZombieSpawn.forOrigin("minecraft:cow")));
        helper.assertTrue((primary >>> 24) == 0xFF,
                "Некорректный носитель: запасной цвет непрозрачный, без падения");
        int secondary = EggColors.secondary(egg(ZombieSpawn.forVariant("BAD ID!")));
        helper.assertTrue((secondary >>> 24) == 0xFF,
                "Мусорный вид: цвет пятен непрозрачный, без падения");
        helper.succeed();
    }

    /**
     * Запасной перевод (S24.4): у яйца с неизвестным видом/носителем
     * читаемое имя из идентификатора вместо сырого ключа перевода.
     */
    @GameTest(template = "empty_test", batch = "s244EggErrors")
    public static void eggNamesFallBackWithoutTranslation(GameTestHelper helper) {
        String name = egg(ZombieSpawn.forVariant("unknown_kind_s244")).getHoverName().getString();
        helper.assertTrue(name.contains("Unknown kind"),
                "Запасное имя вида из идентификатора, получили: " + name);
        helper.assertTrue(!name.contains("entity.outbreak"),
                "Сырой ключ перевода вида не показывается: " + name);

        String carrier = egg(ZombieSpawn.forOrigin("unknown_beast_s244")).getHoverName().getString();
        helper.assertTrue(carrier.contains("Unknown beast"),
                "Запасное имя носителя из идентификатора, получили: " + carrier);
        helper.assertTrue(!carrier.contains("entity.minecraft."),
                "Сырой ключ перевода носителя не показывается: " + carrier);

        String base = egg(null).getHoverName().getString();
        helper.assertTrue(base.contains("Infected Zombie"),
                "Базовое название без изменений, получили: " + base);
        helper.succeed();
    }

    /** Одно предупреждение на идентификатор (утилита WarnOnce). */
    @GameTest(template = "empty_test", batch = "s244EggErrors")
    public static void warnOnceDeduplicates(GameTestHelper helper) {
        helper.assertTrue(WarnOnce.first("s244-test:dedup-check"),
                "Первое появление идентификатора — предупреждение пишется");
        helper.assertTrue(!WarnOnce.first("s244-test:dedup-check"),
                "Повтор того же идентификатора — без предупреждения");
        helper.assertTrue(WarnOnce.seen("s244-test:dedup-check"),
                "Идентификатор запомнен");
        helper.assertTrue(WarnOnce.first("s244-test:dedup-other"),
                "Другой идентификатор — предупреждение пишется");
        helper.succeed();
    }
}
