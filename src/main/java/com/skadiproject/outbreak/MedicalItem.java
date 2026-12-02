package com.skadiproject.outbreak;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * S5.1: предметы лечения (PLAN.md раздел 8).
 *
 * <p>Пока только регистрация, названия и описания в тултипе; механики
 * применения подключаются в S5.3–S5.6. Антисептик — многоразовый
 * (4 применения по PLAN.md), поэтому durability вместо стака.
 */
public class MedicalItem extends Item {

    /** Ключ описания: "item.outbreak.<name>.desc" (две строки в lang). */
    private final String descriptionKey;

    public MedicalItem(Properties properties, String descriptionKey) {
        super(properties);
        this.descriptionKey = descriptionKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        // Описание — серым, как у ванильных особых предметов
        tooltip.add(Component.translatable(descriptionKey).withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
