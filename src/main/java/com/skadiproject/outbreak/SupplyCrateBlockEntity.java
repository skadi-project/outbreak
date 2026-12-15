package com.skadiproject.outbreak;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Ящик с припасами (S9.2, PLAN.md раздел 10/11): появляется при событии
 * {@code supply_drop} в радиусе до 1000 блоков от игрока, внутри гарантированно
 * лекарства и еда. При первом открытии любым игроком запускается таймер
 * стягивания зомби ({@link SupplyDropHandler}).
 *
 * <p>Лут заполняется сервером сразу при установке ящика (не через
 * loot_table-механику ванили, чтобы гарантировать «лекарства и еда»),
 * поэтому класс — обычный BlockEntity с инвентарём.
 */
public class SupplyCrateBlockEntity extends BlockEntity implements Container,
        net.minecraft.world.MenuProvider {

    /** Число слотов (3x9, как сундук). */
    public static final int SLOTS = 27;

    private NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

    /** Ранее заполнен лутом (защита от повторного заполнения). */
    private boolean lootFilled;

    /** Толпа к ящику уже выпущена (NBT-флаг, чтобы не стрелять дважды). */
    private boolean crowdFired;

    /** Очередь стягивания поднята (NBT-флаг; S60.2: перезагрузка чанка не дублирует). */
    private boolean crowdPending;

    /** Игрок, первым открывший ящик (для таймера стягивания; не сохраняется). */
    @Nullable
    private Player firstOpener;

    /** Тик первого открытия на уровне (0 = ещё не открывался). */
    private long openedAtGameTime;

    public SupplyCrateBlockEntity(BlockPos pos, BlockState state) {
        super(Outbreak.SUPPLY_CRATE_BLOCK_ENTITY.get(), pos, state);
    }

    // ------------------------------------------------------------------
    // Лут
    // ------------------------------------------------------------------

    /**
     * Заполнить инвентарь начальным лутом (лекарства + еда), если ещё
     * не заполнен. Вызывается при установке ящика на сервере.
     */
    public void fillWithLoot() {
        if (this.lootFilled || this.level == null || this.level.isClientSide) return;
        SupplyDropHandler.fillCrateLoot(this.items);
        this.lootFilled = true;
        this.setChanged();
    }

    public boolean isLootFilled() {
        return this.lootFilled;
    }

    // ------------------------------------------------------------------
    // Открытие (таймер стягивания)
    // ------------------------------------------------------------------

    /**
     * Отметить первое открытие. Возвращает true, если это было первое
     * открытие (и таймер только что запущен). S60.2: поднимает NBT-флаг
     * очереди (crowdPending), чтобы события/перезагрузка не дублировали.
     */
    public boolean markOpened(Player player) {
        if (this.openedAtGameTime <= 0 && this.level != null) {
            this.openedAtGameTime = this.level.getGameTime();
            this.crowdPending = true;
            this.firstOpener = player;
            this.setChanged();
            return true;
        }
        return false;
    }

    /** Тик первого открытия (0 = ещё не открывался). */
    public long openedAtGameTime() {
        return this.openedAtGameTime;
    }

    /** Уже был открыт? */
    public boolean wasOpened() {
        return this.openedAtGameTime > 0;
    }

    /** Толпа к ящику уже выпущена (S60.2: повторное открытие/перезагрузка не дублируют). */
    public boolean hasFiredCrowd() {
        return this.crowdFired;
    }

    /** Очередь стягивания поднята? (S60.2: поглощается при выпуске.) */
    public boolean isCrowdPending() {
        return this.crowdPending;
    }

    /** Пометить выпуск толпы (S60.2: NBT-флаг против повторного стягивания). */
    public void setCrowdFired(boolean fired) {
        this.crowdFired = fired;
        if (fired) {
            this.crowdPending = false;
        }
        this.setChanged();
    }

    @Nullable
    public Player firstOpener() {
        return this.firstOpener;
    }

    // ------------------------------------------------------------------
    // Сохранение / загрузка
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, this.items, registries);
        tag.putBoolean("LootFilled", this.lootFilled);
        tag.putBoolean("CrowdFired", this.crowdFired);
        tag.putBoolean("CrowdPending", this.crowdPending);
        tag.putLong("OpenedAt", this.openedAtGameTime);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, this.items, registries);
        this.lootFilled = tag.getBoolean("LootFilled");
        this.crowdFired = tag.getBoolean("CrowdFired");
        this.crowdPending = tag.getBoolean("CrowdPending");
        this.openedAtGameTime = tag.getLong("OpenedAt");
    }

    // ------------------------------------------------------------------
    // Container
    // ------------------------------------------------------------------

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(this.items, slot, amount);
        if (!removed.isEmpty()) this.setChanged();
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack removed = ContainerHelper.takeItem(this.items, slot);
        if (!removed.isEmpty()) this.setChanged();
        return removed;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        if (stack.getCount() > this.getMaxStackSize()) {
            stack.setCount(this.getMaxStackSize());
        }
        this.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.level == null || this.level.getBlockEntity(this.worldPosition) != this) return false;
        return player.distanceToSqr(this.worldPosition.getX() + 0.5,
                this.worldPosition.getY() + 0.5, this.worldPosition.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clearContent() {
        this.items.clear();
        this.setChanged();
    }

    // ------------------------------------------------------------------
    // MenuProvider
    // ------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.outbreak.supply_crate");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return ChestMenu.threeRows(id, playerInventory, this);
    }

    // ------------------------------------------------------------------
    // Статические утилиты (для тестов)
    // ------------------------------------------------------------------

    /** Сериализация инвентаря в ListTag (для тестов и отладки). */
    public ListTag itemsAsTag(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ItemStack stack : this.items) {
            CompoundTag itemTag = new CompoundTag();
            if (!stack.isEmpty()) {
                stack.save(registries, itemTag);
            }
            list.add(itemTag);
        }
        return list;
    }
    /** Число непустых слотов (для тестов). */
    public int filledSlots() {
        int n = 0;
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) n++;
        }
        return n;
    }

    /** Есть ли в ящике хотя бы один предмет заданного класса (для тестов). */
    public boolean hasItem(java.util.function.Predicate<ItemStack> predicate) {
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty() && predicate.test(stack)) return true;
        }
        return false;
    }
}
