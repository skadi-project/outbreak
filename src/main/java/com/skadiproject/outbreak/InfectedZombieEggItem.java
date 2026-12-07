package com.skadiproject.outbreak;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * S23.1: яйцо призыва — один предмет {@code infected_zombie_egg} для всех
 * зомби мода; конкретный зомби задаётся компонентом {@code zombie_spawn}
 * (PLAN 1.2, раздел 5). Только Креатив: без рецептов и лута (S23.5 проверяет).
 *
 * <p>Название строится по содержимому:
 * «Яйцо призыва: &lt;вид&gt;» (ключи видов в переводах мода),
 * для носителей «Яйцо призыва: Заражённый &lt;оригинал&gt;» — название
 * оригинала из ванильного перевода, один ключ-шаблон на оба языка,
 * без новых ключей на каждого носителя.
 */
public class InfectedZombieEggItem extends Item {

    public InfectedZombieEggItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.outbreak.infected_zombie_egg", subject(stack));
    }

    /** Часть названия после «Яйцо призыва: » — по содержимому компонента. */
    private Component subject(ItemStack stack) {
        ZombieSpawn spawn = stack.get(Outbreak.ZOMBIE_SPAWN.get());
        if (spawn != null && spawn.origin().isPresent()) {
            // Носитель: ванильное название оригинала (namespace из MobOrigins — minecraft)
            Component original = Component.translatable("entity.minecraft." + spawn.origin().get());
            return Component.translatable("item.outbreak.infected_zombie_egg.carrier", original);
        }
        if (spawn != null && spawn.variant().isPresent()) {
            return Component.translatable("entity.outbreak.infected_zombie." + spawn.variant().get());
        }
        return Component.translatable("entity.outbreak.infected_zombie");
    }
}
