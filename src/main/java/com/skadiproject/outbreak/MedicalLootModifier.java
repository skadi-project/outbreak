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
 * S5.7: глобальный модификатор лута — добавляет лекарства из под-таблицы
 * {@code outbreak:chests/medical_loot} в сундуки структур с шансом из
 * конфига (PLAN.md: «шансы настраиваются»). Данные в JSON задают только
 * целевые таблицы (условия) и под-таблицу; шанс — в конфиге.
 */
public class MedicalLootModifier extends LootModifier {

    public static final MapCodec<MedicalLootModifier> CODEC = RecordCodecBuilder.mapCodec(
            instance -> codecStart(instance).and(
                    ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("table").forGetter(m -> m.table))
                    .apply(instance, MedicalLootModifier::new));

    private final ResourceKey<LootTable> table;

    public MedicalLootModifier(LootItemCondition[] conditions, ResourceKey<LootTable> table) {
        super(conditions);
        this.table = table;
    }

    @SuppressWarnings("deprecation")
    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        double chance = Config.CHEST_MEDICAL_LOOT_CHANCE.get() / 100.0;
        if (context.getRandom().nextDouble() >= chance) {
            return generatedLoot;
        }
        context.getResolver().get(Registries.LOOT_TABLE, this.table).ifPresent(extraTable -> {
            // Под-таблица без своих модификаторов — чтобы не задвоить шанс
            extraTable.value().getRandomItemsRaw(context,
                    LootTable.createStackSplitter(context.getLevel(), generatedLoot::add));
        });
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return Outbreak.MEDICAL_LOOT_MODIFIER_TYPE.get();
    }
}
