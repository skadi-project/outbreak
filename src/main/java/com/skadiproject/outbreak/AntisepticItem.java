package com.skadiproject.outbreak;

import net.minecraft.world.item.ItemStack;

/**
 * S5.6: антисептик — многоразовый очиститель заражённого мяса (4 применения).
 *
 * <p>В крафте очистки возвращает себя с прочностью на 1 меньше (ванильный
 * {@code craftRemainder} не сохраняет компоненты, поэтому remainder
 * переопределён). Прочность 0 — остаток не возвращается.
 */
public class AntisepticItem extends MedicalItem {

    public AntisepticItem(Properties properties, String descriptionKey) {
        super(properties, descriptionKey, UseKind.CRAFT_ONLY);
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        // Ослабленный антисептик: +1 damage; сломанный не возвращается
        if (stack.getMaxDamage() <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack remainder = stack.copy();
        int damage = remainder.getDamageValue() + 1;
        if (damage >= remainder.getMaxDamage()) {
            return ItemStack.EMPTY;
        }
        remainder.setDamageValue(damage);
        return remainder;
    }
}
