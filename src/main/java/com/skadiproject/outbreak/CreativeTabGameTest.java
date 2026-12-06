package com.skadiproject.outbreak;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest вкладки Креатива (S22.1+, S22.6 расширяет): вкладка зарегистрирована,
 * иконка создаётся без ошибок, содержимое совпадает с реестром за вычетом
 * исключений из TAB_SPEC.md.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class CreativeTabGameTest {

    /**
     * S22.1: вкладка outbreak:outbreak зарегистрирована в реестре,
     * иконка создаётся (лениво) без исключений.
     */
    @GameTest(template = "empty_test", batch = "s221Tab")
    public static void tabRegisteredAndIconBuilds(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "outbreak");
        CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(id);
        if (tab == null) {
            helper.fail("Вкладка outbreak:outbreak не зарегистрирована");
            return;
        }
        try {
            // Иконка строится лениво при построении вкладки; здесь проверяем,
            // что создание ItemStack не бросает и не роняет сервер.
            tab.getIconItem();
        } catch (Exception e) {
            helper.fail("Иконка вкладки упала: " + e);
            return;
        }
        helper.succeed();
    }
}
