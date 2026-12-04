package com.skadiproject.outbreak;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * S10.3 (PLAN.md раздел 9: «стержни ифрита добываются только из сундуков
 * крепостей»): глобальный модификатор лута — добавляет стержни ифрита
 * ({@code minecraft:blaze_rod}) в сундуки крепостей Нижнего мира
 * ({@code minecraft:chests/nether_bridge}). Блейзы сами не спавнятся
 * (NetherSpawnHandler блокирует весь враждебный спавн Нижнего мира),
 * поэтому их дроп недоступен — стержни приходят из сундуков.
 *
 * <p>Число стержней — из конфига ({@code netherBlazeRodCount}).
 */
public class NetherLootModifier extends LootModifier {

    public static final MapCodec<NetherLootModifier> CODEC = RecordCodecBuilder.mapCodec(
            instance -> codecStart(instance).apply(instance, NetherLootModifier::new));

    public NetherLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        int count = Config.NETHER_BLAZE_ROD_COUNT.get();
        if (count <= 0) return generatedLoot;
        generatedLoot.add(new ItemStack(net.minecraft.world.item.Items.BLAZE_ROD, count));
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return Outbreak.NETHER_LOOT_MODIFIER_TYPE.get();
    }
}
