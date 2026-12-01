package com.skadiproject.outbreak.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import com.skadiproject.outbreak.SunRuleHandler;
import com.skadiproject.outbreak.Outbreak;

/**
 * Единая сущность зомби для мода Outbreak.
 * Все зомби-версии мобов используют эту сущность с различными variant и origin.
 */
public class InfectedZombie extends Zombie {
    // Идентификаторы синхронизируемых данных
    private static final EntityDataAccessor<Integer> DATA_ID_VARIANT = SynchedEntityData.defineId(InfectedZombie.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ID_ORIGIN = SynchedEntityData.defineId(InfectedZombie.class, EntityDataSerializers.INT);

    // Конструктор для регистрации сущности
    public InfectedZombie(EntityType<? extends InfectedZombie> type, Level level) {
        super(type, level);
    }

    // Конструктор для спавна
    public InfectedZombie(Level level) {
        super(Outbreak.INFECTED_ZOMBIE.get(), level);
    }

    /**
     * Устанавливает вид зомби (variant).
     * Variant = 0: стандартный зомби (базовый вид)
     * Variant > 0: специальные виды зомби (бегун, тяжеловес и т. д.)
     */
    public void setVariant(int variant) {
        this.entityData.set(DATA_ID_VARIANT, variant);
    }

    /**
     * Возвращает вид зомби.
     */
    public int getVariant() {
        return this.entityData.get(DATA_ID_VARIANT);
    }

    /**
     * Устанавливает исходный моб (origin).
     * Origin кодирует тип моба, из которого был создан зомби:
     * 0: неизвестно
     * 1-10: ванильные мобы (зомби, скелет, крипер и т. д.)
     * 11-20: жители
     * 21-30: животные (корова, свинья и т. д.)
     */
    public void setOrigin(int origin) {
        this.entityData.set(DATA_ID_ORIGIN, origin);
    }

    /**
     * Возвращает исходный моб.
     */
    public int getOrigin() {
        return this.entityData.get(DATA_ID_ORIGIN);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ID_VARIANT, 0);
        builder.define(DATA_ID_ORIGIN, 0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", getVariant());
        tag.putInt("Origin", getOrigin());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Variant")) {
            this.entityData.set(DATA_ID_VARIANT, tag.getInt("Variant"));
        }
        if (tag.contains("Origin")) {
            this.entityData.set(DATA_ID_ORIGIN, tag.getInt("Origin"));
        }
    }

    /**
     * Происхождение — животное (S3.5): диапason кодов 21-30.
     * Такие зомби дают заражённое мясо (S3.6).
     */
    public boolean isAnimalOrigin() {
        return getOrigin() >= 21 && getOrigin() <= 30;
    }

    /**
     * Зомби-версии животных дают заражённое мясо вместо гнилой плоти (S3.6),
     * остальные — ванильную таблицу зомби (гнилая плоть).
     */
    @Override
    protected ResourceKey<LootTable> getDefaultLootTable() {
        if (isAnimalOrigin()) {
            return ResourceKey.create(Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "entities/infected_zombie_animal"));
        }
        return super.getDefaultLootTable();
    }

    /**
     * Правило солнца (S3.7): с волны 3 не горят. Пока волна меньше,
     * горят как ванильные зомби.
     */
    @Override
    protected boolean isSunSensitive() {
        if (level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            return !SunRuleHandler.isSunShielded(this);
        }
        return super.isSunSensitive();
    }
}
