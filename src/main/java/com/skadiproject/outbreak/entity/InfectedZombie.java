package com.skadiproject.outbreak.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import com.skadiproject.outbreak.SunRuleHandler;
import com.skadiproject.outbreak.Outbreak;
import com.skadiproject.outbreak.MobOrigins;
import com.skadiproject.outbreak.ZombieEggCatalog;

/**
 * Единая сущность зомби для мода Outbreak.
 * Все зомби-версии мобов используют эту сущность с различными variant и origin.
 */
public class InfectedZombie extends Zombie {
    // Идентификаторы синхронизируемых данных
    private static final EntityDataAccessor<Integer> DATA_ID_VARIANT = SynchedEntityData.defineId(InfectedZombie.class, EntityDataSerializers.INT);
    // S6.1: идентификатор вида из реестра ZombieVariants ("base" — базовый вид)
    private static final EntityDataAccessor<String> DATA_ID_VARIANT_ID = SynchedEntityData.defineId(InfectedZombie.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_ID_ORIGIN = SynchedEntityData.defineId(InfectedZombie.class, EntityDataSerializers.INT);
    // S14.4: состояние способности для клиентской позы (не сохраняется в NBT)
    private static final EntityDataAccessor<Byte> DATA_ID_ABILITY = SynchedEntityData.defineId(InfectedZombie.class, EntityDataSerializers.BYTE);
    // S18.6: круг босса (0 — первый, 1+ — усиленный облик второго круга)
    private static final EntityDataAccessor<Byte> DATA_ID_BOSS_ROUND = SynchedEntityData.defineId(InfectedZombie.class, EntityDataSerializers.BYTE);
    /** Тики до сброса abilityState в NONE. */
    private static final int ABILITY_TICKS = com.skadiproject.outbreak.AbilityState.DEFAULT_TICKS;
    private int abilityTicks;
    // S4.5: игрок, из которого получился этот зомби (для скина в рендерере)
    private static final EntityDataAccessor<java.util.Optional<UUID>> DATA_ID_PLAYER_UUID =
            SynchedEntityData.defineId(InfectedZombie.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> DATA_ID_PLAYER_NAME =
            SynchedEntityData.defineId(InfectedZombie.class, EntityDataSerializers.STRING);

    // Конструктор для регистрации сущности
    public InfectedZombie(EntityType<? extends InfectedZombie> type, Level level) {
        super(type, level);
    }

    // Конструктор для спавна
    public InfectedZombie(Level level) {
        super(Outbreak.INFECTED_ZOMBIE.get(), level);
    }

    @Override
    protected Component getTypeName() {
        String origin = MobOrigins.idFor(getOrigin());
        String nameKey = getType().getDescriptionId();
        // Carriers can also roll a wave variant; the original mob identifies them.
        if (origin != null && getOrigin() != MobOrigins.ZOMBIE) {
            return Component.translatable(nameKey + ".origin." + origin);
        }
        String variant = getVariantId();
        if (ZombieEggCatalog.VARIANTS.contains(variant) || ZombieEggCatalog.BOSSES.contains(variant)) {
            return Component.translatable(nameKey + "." + variant);
        }
        return super.getTypeName();
    }

    /** Предметы, которые зомби несёт «в кармане» (инвентарь игрока-двойника). */
    private final List<ItemStack> carriedItems = new ArrayList<>();

    /** S7.1: цель открывания дверей (умение DOORS, волна 2+); null, пока не включена. */
    private net.minecraft.world.entity.ai.goal.OpenDoorGoal openDoorGoal;

    /** S7.2: цель прыжка через препятствие (умение JUMP, волна 3+); null, пока не включена. */
    private com.skadiproject.outbreak.ZombieJumpGoal jumpGoal;

    /**
     * S7.1: умение DOORS — зомби открывает двери. Включает прокладывание
     * пути через двери и добавляет/снимает цель OpenDoorGoal.
     */
    public void setCanOpenDoors(boolean canOpenDoors) {
        if (this.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation nav) {
            nav.setCanOpenDoors(canOpenDoors);
        }
        if (canOpenDoors && this.openDoorGoal == null) {
            this.openDoorGoal = new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this, true);
            this.goalSelector.addGoal(3, this.openDoorGoal);
        } else if (!canOpenDoors && this.openDoorGoal != null) {
            this.goalSelector.removeGoal(this.openDoorGoal);
            this.openDoorGoal = null;
        }
    }

    /**
     * S7.1: включена ли цель открывания дверей (для тестов).
     */
    public boolean canOpenDoors() {
        return this.openDoorGoal != null;
    }

    /**
     * S7.2: умение JUMP — зомби прыгает через препятствие в 1 блок.
     * Добавляет/снимает цель ZombieJumpGoal.
     */
    public void setCanJump(boolean canJump) {
        if (canJump && this.jumpGoal == null) {
            this.jumpGoal = new com.skadiproject.outbreak.ZombieJumpGoal(this);
            this.goalSelector.addGoal(2, this.jumpGoal);
        } else if (!canJump && this.jumpGoal != null) {
            this.goalSelector.removeGoal(this.jumpGoal);
            this.jumpGoal = null;
        }
    }

    /**
     * S7.2: включена ли цель прыжка (для тестов).
     */
    public boolean canJump() {
        return this.jumpGoal != null;
    }

    /** S7.3: цель ломки блоков (умение BREAK_BLOCKS, волна 4+); null, пока не включена. */
    private com.skadiproject.outbreak.ZombieBreakBlockGoal breakBlockGoal;

    /**
     * S7.3: умение BREAK_BLOCKS — зомби ломает блоки на пути.
     */
    public void setCanBreakBlocks(boolean canBreakBlocks) {
        if (canBreakBlocks && this.breakBlockGoal == null) {
            this.breakBlockGoal = new com.skadiproject.outbreak.ZombieBreakBlockGoal(this);
            // Приоритет 3 (ниже строительства и лазания): ломка — когда
            // лезть и строить нельзя; проверка этапа S7 показала, что
            // ломка с приоритетом 2 перебивала строительство Прораба
            this.goalSelector.addGoal(3, this.breakBlockGoal);
        } else if (!canBreakBlocks && this.breakBlockGoal != null) {
            this.goalSelector.removeGoal(this.breakBlockGoal);
            this.breakBlockGoal = null;
        }
    }

    /**
     * S7.3: включена ли цель ломки блоков (для тестов).
     */
    public boolean canBreakBlocks() {
        return this.breakBlockGoal != null;
    }

    /**
     * S7.8: зарегистрированная цель ломки (для тестов лимита ломающих).
     */
    public com.skadiproject.outbreak.ZombieBreakBlockGoal breakBlockGoal() {
        return this.breakBlockGoal;
    }

    /**
     * S7.8: ломает ли зомби блок прямо сейчас (для лимита одновременных
     * ломающих).
     */
    public boolean isBreakingBlock() {
        return this.breakBlockGoal != null && this.breakBlockGoal.isBreaking();
    }

    /**
     * S7.8: строит ли зомби блок прямо сейчас (кулдаун установки идёт) —
     * для лимита одновременных строящих.
     */
    public boolean isBuildingBlock() {
        return this.buildGoal != null && this.buildGoal.isBuilding();
    }

    /** S7.4: цель строительства (умение BUILD, волна 5+); null, пока не включена. */
    private com.skadiproject.outbreak.ZombieBuildGoal buildGoal;

    /**
     * S7.4: умение BUILD — зомби ставит блоки (ступеньки, мосты) и подбирает
     * BlockItem с земли в запас.
     */
    public void setCanBuild(boolean canBuild) {
        if (canBuild && this.buildGoal == null) {
            this.buildGoal = new com.skadiproject.outbreak.ZombieBuildGoal(this);
            this.buildGoal.addSupply(com.skadiproject.outbreak.Config.BUILD_START_SUPPLY.get());
            // Приоритет 2: строительство важнее ломки (3) — Прораб у башни
            // строит сразу, а не после отсрочки ломки (задержка с проверки
            // этапа S7); лазание (1) всё равно главное у стены
            this.goalSelector.addGoal(2, this.buildGoal);
            this.setCanPickUpLoot(true);
        } else if (!canBuild && this.buildGoal != null) {
            this.goalSelector.removeGoal(this.buildGoal);
            this.buildGoal = null;
            this.setCanPickUpLoot(false);
        }
    }

    /**
     * S7.4: включена ли цель строительства (для тестов).
     */
    public boolean canBuild() {
        return this.buildGoal != null;
    }

    /**
     * S7.4: цель строительства (для тестов и подбора блоков).
     */
    public com.skadiproject.outbreak.ZombieBuildGoal buildGoal() {
        return this.buildGoal;
    }

    /**
     * S7.4: зомби со строительством подбирает с земли только блоки
     * (BlockItem) и только пока есть место в запасе.
     */
    @Override
    public boolean wantsToPickUp(net.minecraft.world.item.ItemStack stack) {
        if (this.buildGoal != null) {
            return com.skadiproject.outbreak.ZombieBuildGoal.isBuildableItem(stack)
                    && this.buildGoal.supply() < com.skadiproject.outbreak.Config.BUILD_MAX_SUPPLY.get();
        }
        return super.wantsToPickUp(stack);
    }

    /**
     * S7.4: подобранный блок идёт в запас строительства (не в руки).
     */
    @Override
    protected void pickUpItem(net.minecraft.world.entity.item.ItemEntity itemEntity) {
        if (this.buildGoal != null
                && com.skadiproject.outbreak.ZombieBuildGoal.isBuildableItem(itemEntity.getItem())) {
            ItemStack stack = itemEntity.getItem();
            int taken = Math.min(stack.getCount(),
                    com.skadiproject.outbreak.Config.BUILD_MAX_SUPPLY.get() - this.buildGoal.supply());
            if (taken > 0) {
                this.buildGoal.addSupply(taken);
                this.onItemPickup(itemEntity);
                this.take(itemEntity, taken);
                stack.shrink(taken);
                if (stack.isEmpty()) {
                    itemEntity.discard();
                }
            }
            return;
        }
        super.pickUpItem(itemEntity);
    }

    /** S7.5: флаг «на стене» (поведение паука) — управляется ZombieClimbGoal. */
    private boolean climbingWall;

    /**
     * S7.5: зомби на вертикальной стене — ваниль ограничивает падение
     * (handleOnClimbable) и позволяет подъём при движении вперёд.
     */
    @Override
    public boolean onClimbable() {
        return this.climbingWall || super.onClimbable();
    }

    /**
     * S7.5: включить/выключить лазание по стенам (вызывает ZombieClimbGoal).
     */
    public void setClimbing(boolean climbing) {
        this.climbingWall = climbing;
    }

    /**
     * S7.5: лезет ли зомби по стене сейчас (для тестов).
     */
    public boolean isClimbingWall() {
        return this.climbingWall;
    }

    /**
     * S30.2: зомби мода не занимают ванильный лимит категории
     * {@link net.minecraft.world.entity.MobCategory#MONSTER}.
     *
     * <p>{@code NaturalSpawner.SpawnState} считает мобов по
     * {@code entity.getClassification(true)} (строки 68–90, 73) и через
     * {@code LocalMobCapCalculator} ограничивает число мобов на игрока.
     * Возвращая {@code MISC} при {@code forSpawnCount = true}, зомби мода
     * перестают съедать лимит в 70 монстров на область из 289 чанков, но
     * остаются монстрами по данным {@code EntityType}: спавн, проверки
     * позиции и удаление вдали (128 блоков) не меняются.
     *
     * <p>Для всех прочих запросов возвращается обычная категория, чтобы
     * {@code isFriendly()} и прочие флаги работали как раньше.
     */
    @Override
    public net.minecraft.world.entity.MobCategory getClassification(boolean forSpawnCount) {
        if (forSpawnCount) {
            return net.minecraft.world.entity.MobCategory.MISC;
        }
        return super.getClassification(forSpawnCount);
    }

    /**
     * S9.4: нейтральность голубой луны — неспровоцированный зомби в период
     * события не может выбрать игрока целью (NearestAttackableTargetGoal и
     * прочие цели проверяют canAttack). Спровоцированный (NBT-флаг от удара
     * игрока) и цели-не-игроки (жители, големы) не затронуты.
     */
    @Override
    public boolean canAttack(net.minecraft.world.entity.LivingEntity target) {
        if (target instanceof net.minecraft.server.level.ServerPlayer
                && this.level() instanceof net.minecraft.server.level.ServerLevel serverLevel
                && com.skadiproject.outbreak.BlueMoonHandler.isBlueMoon(serverLevel)
                && !this.getPersistentData().getBoolean(com.skadiproject.outbreak.BlueMoonHandler.PROVOKED_KEY)) {
            return false;
        }
        return super.canAttack(target);
    }

    /**
     * S69.1 (преследование): при нейтральной голубой луне моду не берёт цель-игрока
     * ни одним путём (спавн-контроллер, Орда, ночная толпа, вход в мир, тики
     * цели-гола) — цель не назначается вовсе, а не только сбрасывается с задержкой,
     * поэтому зомби не идёт за игроком. Спровоцированный и цели не-игроки — ок.
     */
    @Override
    public void setTarget(net.minecraft.world.entity.LivingEntity target) {
        if (target instanceof net.minecraft.world.entity.player.Player
                && this.level() instanceof net.minecraft.server.level.ServerLevel level
                && com.skadiproject.outbreak.BlueMoonHandler.isBlueMoon(level)
                && !this.getPersistentData().getBoolean(com.skadiproject.outbreak.BlueMoonHandler.PROVOKED_KEY)) {
            return; // нейтральность: цель-игрок не назначается
        }
        super.setTarget(target);
    }

    /** S7.5: цель лазания по стенам (умение CLIMB, волна 6+); null, пока не включена. */
    private com.skadiproject.outbreak.ZombieClimbGoal climbGoal;

    /**
     * S7.5: умение CLIMB — зомби взбирается по вертикальным стенам.
     * Приоритет 1 (выше ломки и атаки): зомби, упёршийся в стену с целью
     * выше, лезет, а не ломает — иначе ломка (тоже приоритет 2 и тот же
     * флаг MOVE) всегда отбирала движение, и лазание не включалось.
     */
    public void setCanClimb(boolean canClimb) {
        if (canClimb && this.climbGoal == null) {
            this.climbGoal = new com.skadiproject.outbreak.ZombieClimbGoal(this);
            this.goalSelector.addGoal(1, this.climbGoal);
        } else if (!canClimb && this.climbGoal != null) {
            this.goalSelector.removeGoal(this.climbGoal);
            this.climbGoal = null;
        }
    }

    /**
     * S7.5: включена ли цель лазания (для тестов).
     */
    public boolean canClimb() {
        return this.climbGoal != null;
    }

    /** S7.6: цель группового поведения (умение CROWD, волна 7+); null, пока не включена. */
    private com.skadiproject.outbreak.ZombieCrowdGoal crowdGoal;

    /**
     * S7.6: умение CROWD — толпы и обход укреплений.
     */
    public void setCanCrowd(boolean canCrowd) {
        if (canCrowd && this.crowdGoal == null) {
            this.crowdGoal = new com.skadiproject.outbreak.ZombieCrowdGoal(this);
            this.goalSelector.addGoal(4, this.crowdGoal);
        } else if (!canCrowd && this.crowdGoal != null) {
            this.goalSelector.removeGoal(this.crowdGoal);
            this.crowdGoal = null;
        }
    }

    /**
     * S7.6: включена ли цель группового поведения (для тестов).
     */
    public boolean canCrowd() {
        return this.crowdGoal != null;
    }

    /** S7.7: цель приоритета хранилищ (умение STORAGE, волна 8+); null, пока не включена. */
    private com.skadiproject.outbreak.ZombieStorageGoal storageGoal;

    /**
     * S7.7: умение STORAGE — зомби идут ломать хранилища, когда игрок далеко.
     */
    public void setCanRaidStorages(boolean canRaidStorages) {
        if (canRaidStorages && this.storageGoal == null) {
            this.storageGoal = new com.skadiproject.outbreak.ZombieStorageGoal(this);
            this.goalSelector.addGoal(3, this.storageGoal);
        } else if (!canRaidStorages && this.storageGoal != null) {
            this.goalSelector.removeGoal(this.storageGoal);
            this.storageGoal = null;
        }
    }

    /**
     * S7.7: включена ли цель хранилищ (для тестов).
     */
    public boolean canRaidStorages() {
        return this.storageGoal != null;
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
     * Идентификатор вида из реестра (S6.1); "base" — базовый вид.
     */
    public String getVariantId() {
        return this.entityData.get(DATA_ID_VARIANT_ID);
    }

    /**
     * Устанавливает вид по идентификатору реестра (S6.1).
     * Существующий числовой variant (origin-заглушка) не трогается.
     */
    public void setVariantId(String variantId) {
        this.entityData.set(DATA_ID_VARIANT_ID,
                variantId == null || variantId.isEmpty() ? com.skadiproject.outbreak.ZombieVariants.BASE_ID : variantId);
        refreshDimensions();
    }

    /**
     * Габариты по виду (S14.3). Вызывается при спавне и после загрузки
     * из NBT; детёныш уменьшается ванильным {@code isBaby()}.
     */
    @Override
    public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(
            net.minecraft.world.entity.Pose pose) {
        net.minecraft.world.entity.EntityDimensions dims =
                com.skadiproject.outbreak.ZombieDimensions.forVariant(this.getVariantId());
        return this.isBaby() ? dims.scale(0.5F) : dims;
    }

    /**
     * Масштаб модели босса (S18.2).
     *
     * <p>{@code getDimension}' ванильно уже умножает габариты на
     * {@code getScale()}, поэтому переопределять сам {@code getScale()}
     * нельзя: хитбокс вырос бы дважды. Вместо этого габариты вида делятся
     * на масштаб — рендерер рисует модель крупнее, а хитбокс остаётся
     * заявленным в {@link com.skadiproject.outbreak.ZombieDimensions}.
     */
    private float modelScale() {
        var dims = com.skadiproject.outbreak.ZombieDimensions.forVariant(this.getVariantId());
        return Math.max(1.0F, dims.height() / 1.95F);
    }

    /**
     * Масштаб отрисовки: используется рендерером через {@code getScale()}.
     * Хитбокс при этом не меняется — он задан {@code getDimensions()}.
     */
    public float getRenderScale() {
        return this.modelScale();
    }

    /**
     * Применяет атрибуты вида (S6.1): здоровье, скорость, урон — с
     * конфиг-множителями. Вызывается при спавне; текущее здоровье
     * выставляется на максимум вида.
     */
    public void applyVariant(com.skadiproject.outbreak.ZombieVariant variant) {
        if (variant == null) {
            return;
        }
        var maxHealth = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        var speed = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        var damage = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        if (maxHealth != null) {
            double health = variant.maxHealth() * com.skadiproject.outbreak.Config.VARIANT_HEALTH_SCALE.get();
            maxHealth.setBaseValue(health);
            setHealth((float) health);
        }
        if (speed != null) {
            speed.setBaseValue(variant.speed() * com.skadiproject.outbreak.Config.VARIANT_SPEED_SCALE.get());
        }
        if (damage != null && variant.attackDamage() > 0.0) {
            damage.setBaseValue(variant.attackDamage() * com.skadiproject.outbreak.Config.VARIANT_DAMAGE_SCALE.get());
        }
        // S6.5: Броненосец — броня и стойкость к снарядам
        if ("armadillo".equals(variant.id())) {
            com.skadiproject.outbreak.VariantAbilities.applyArmadilloAttributes(this);
        }
    }

    @Override
    public void tick() {
        super.tick();
        // S14.4: сброс состояния способности по таймеру
        if (this.abilityTicks > 0) {
            this.abilityTicks--;
            if (this.abilityTicks == 0
                    && getAbilityState() != com.skadiproject.outbreak.AbilityState.NONE) {
                this.entityData.set(DATA_ID_ABILITY,
                        (byte) com.skadiproject.outbreak.AbilityState.NONE.ordinal());
            }
        }
        if (!this.level().isClientSide()) {
            // 1.3.1 (S40.6, решение 26): лечение антидотом не мгновенное —
            // случайные 2-5 минут (образец: ванильная конвертация зомби-жителя)
            if (this.cureTicks > 0) {
                this.cureTicks--;
                if (this.cureTicks % 100 == 0 && !this.isSilent()) {
                    //_feedback в процессе: лёгкий «отрывистый» звук зомби-жителя
                    this.playSound(net.minecraft.sounds.SoundEvents.ZOMBIE_VILLAGER_AMBIENT,
                            1.0F, 0.6F + this.random.nextFloat() * 0.4F);
                }
                if (this.cureTicks == 0) {
                    com.skadiproject.outbreak.AntidoteHandler.cureInfectedZombie(this);
                }
            }
            // S7.1: умения применяются один раз после спавна (волна уже
            // известна — виды и умения выбираются в момент спавна)
            if (this.level() instanceof ServerLevel serverLevel && !this.skillsApplied) {
                this.skillsApplied = true;
                com.skadiproject.outbreak.ZombieSkillManager.applySkills(this,
                        com.skadiproject.outbreak.WaveState.get(serverLevel).getWave());
            }
            // S6.3: тиковые особенности вида (Плевун, Крикун)
            com.skadiproject.outbreak.VariantAbilities.onZombieTick(this);
            // S7.8: счётчик застревания — зомби ломает блок, только если
            // реально упирается в него не меньше BREAK_STUCK_DELAY_TICKS.
            // Без этого зомби ломали любой ломаемый блок перед собой,
            // включая перепрыгиваемые ступеньки, и вблизи игрока вместо
            // атаки/преследования (проверка этапа S7, шаги 4-5 и
            // наблюдение «ломают вместо атаки»)
            if (this.getTarget() != null && this.horizontalCollision) {
                this.stuckTicks++;
            } else {
                this.stuckTicks = 0;
            }
        }
    }

    // --- 1.3.1 (S40.6, решение 26): конвертация при лечении ----------------

    /** Тиков до окончания лечения (-1/0: не лечится). Переживает перезапуск. */
    private int cureTicks = -1;

    /**
     * Начать лечение: случайная длительность из конфига
     * {@code cure.minSeconds..cure.maxSeconds} (по умолчанию 2-5 минут).
     * Шприц уже израсходован применяющим. Повторный вызов игнорируется.
     *
     * @return true, если лечение начато (первый вызов)
     */
    public boolean startCure() {
        if (this.cureTicks > 0) {
            return false;
        }
        int min = com.skadiproject.outbreak.Config.CURE_MIN_SECONDS.get() * 20;
        int max = Math.max(min, com.skadiproject.outbreak.Config.CURE_MAX_SECONDS.get() * 20);
        // минимум 1 тик: нулевая длительность означает «завершится в следующем тике»
        this.cureTicks = Math.max(1, min >= max ? min : min + this.random.nextInt(max - min + 1));
        // Как ванильная конвертация: лечимый моб не деспавнится
        this.setPersistenceRequired();
        // Старт: как ваниль (снятие слабости + сила + звук начала лечения)
        this.removeEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
        this.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, this.cureTicks, 0));
        if (!this.isSilent() && this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, getX(), getEyeY(), getZ(),
                    net.minecraft.sounds.SoundEvents.ZOMBIE_VILLAGER_CURE,
                    net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        if (com.skadiproject.outbreak.Config.DEBUG.get()) {
            com.skadiproject.outbreak.Outbreak.LOGGER.info(
                    "[Outbreak] Cure started for zombie {} (origin {}): {} ticks",
                    this.getId(), getOrigin(), this.cureTicks);
        }
        return true;
    }

    /** Идёт ли лечение (для тестов и повторного применения шприца). */
    public boolean isCuring() {
        return this.cureTicks > 0;
    }

    /** Оставшиеся тики лечения (для тестов). */
    public int cureTicks() {
        return this.cureTicks;
    }

    /**
     * S7.8: сколько тиков подряд зомби упирается в блок при активной цели
     * (для отсрочки начала ломки). Публично — тесты ставят вручную
     * (мок-зомби не тикает физику).
     */
    public int stuckTicks;

    /** S7.1: применены ли умения после спавна (не сохраняется — повторное применение идемпотентно). */
    private boolean skillsApplied;

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        boolean hurt = super.doHurtTarget(target);
        // S6.3: отбрасывание Тяжеловеса при ударе по игроку
        if (hurt && target instanceof net.minecraft.world.entity.player.Player player) {
            com.skadiproject.outbreak.VariantAbilities.onZombieAttack(this, player);
        }
        return hurt;
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource damageSource) {
        // S6.4: Подрывник взрывается при смерти (до обычной обработки смерти)
        com.skadiproject.outbreak.VariantAbilities.onBomberDeath(this, damageSource);
        // S6.5: Токсик оставляет облако отравы при смерти
        com.skadiproject.outbreak.VariantAbilities.onToxicDeath(this);
        super.die(damageSource);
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

    /** Круг босса: 0 — первый, 1 и выше — усиленный (S18.6). */
    public int getBossRound() {
        return this.entityData.get(DATA_ID_BOSS_ROUND);
    }

    /** Усиленный ли облик (второй круг и дальше). */
    public boolean isEmpowered() {
        return getBossRound() >= 1;
    }

    /** Устанавливает круг босса; синхронизируется клиенту. */
    public void setBossRound(int round) {
        this.entityData.set(DATA_ID_BOSS_ROUND, (byte) Math.max(0, Math.min(127, round)));
    }

    /**
     * Текущее состояние способности (S14.4). Клиент по нему включает позу.
     */
    public com.skadiproject.outbreak.AbilityState getAbilityState() {
        byte id = this.entityData.get(DATA_ID_ABILITY);
        return id >= 0 && id < com.skadiproject.outbreak.AbilityState.values().length
                ? com.skadiproject.outbreak.AbilityState.values()[id]
                : com.skadiproject.outbreak.AbilityState.NONE;
    }

    /**
     * Включает состояние способности на {@code ticks} тиков (по умолчанию
     * {@link com.skadiproject.outbreak.AbilityState#DEFAULT_TICKS}).
     * Логику способности не меняет: только синхронизирует позу.
     */
    public void setAbilityState(com.skadiproject.outbreak.AbilityState state, int ticks) {
        this.entityData.set(DATA_ID_ABILITY, (byte) (state == null
                ? com.skadiproject.outbreak.AbilityState.NONE.ordinal()
                : state.ordinal()));
        this.abilityTicks = Math.max(1, ticks);
    }

    /** Включает состояние на время по умолчанию. */
    public void setAbilityState(com.skadiproject.outbreak.AbilityState state) {
        setAbilityState(state, ABILITY_TICKS);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ID_VARIANT, 0);
        builder.define(DATA_ID_VARIANT_ID, com.skadiproject.outbreak.ZombieVariants.BASE_ID);
        builder.define(DATA_ID_ORIGIN, 0);
        builder.define(DATA_ID_ABILITY, (byte) 0);
        builder.define(DATA_ID_BOSS_ROUND, (byte) 0);
        builder.define(DATA_ID_PLAYER_UUID, java.util.Optional.empty());
        builder.define(DATA_ID_PLAYER_NAME, "");
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", getVariant());
        tag.putString("VariantId", getVariantId());
        tag.putInt("Origin", getOrigin());
        tag.putInt("BossRound", getBossRound());
        // 1.3.1 (решение 26): лечение переживает перезапуск
        if (this.cureTicks > 0) {
            tag.putInt("CureTicks", this.cureTicks);
        }
        if (getPlayerUuid() != null) {
            tag.putUUID("SourcePlayer", getPlayerUuid());
            tag.putString("SourcePlayerName", getPlayerName());
        }
        ListTag carried = new ListTag();
        for (ItemStack stack : this.carriedItems) {
            if (!stack.isEmpty()) {
                carried.add(stack.save(this.registryAccess()));
            }
        }
        tag.put("CarriedItems", carried);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // S18.6: усиленный облик переживает перезагрузку
        if (tag.contains("BossRound")) {
            setBossRound(tag.getInt("BossRound"));
        }
        // 1.3.1 (решение 26): лечение переживает перезапуск
        if (tag.contains("CureTicks") && tag.getInt("CureTicks") > 0) {
            this.cureTicks = tag.getInt("CureTicks");
        }
        if (tag.contains("Variant")) {
            this.entityData.set(DATA_ID_VARIANT, tag.getInt("Variant"));
        }
        if (tag.contains("VariantId")) {
            this.entityData.set(DATA_ID_VARIANT_ID, tag.getString("VariantId"));
        }
        if (tag.contains("Origin")) {
            this.entityData.set(DATA_ID_ORIGIN, tag.getInt("Origin"));
        }
        if (tag.hasUUID("SourcePlayer")) {
            UUID uuid = tag.getUUID("SourcePlayer");
            String name = tag.contains("SourcePlayerName") ? tag.getString("SourcePlayerName") : "";
            this.entityData.set(DATA_ID_PLAYER_UUID, java.util.Optional.of(uuid));
            this.entityData.set(DATA_ID_PLAYER_NAME, name);
        }
        this.carriedItems.clear();
        ListTag carried = tag.getList("CarriedItems", Tag.TAG_COMPOUND);
        for (int i = 0; i < carried.size(); i++) {
            ItemStack.parse(this.registryAccess(), carried.getCompound(i)).ifPresent(this.carriedItems::add);
        }
    }

    // --- S4.5: зомби-двойник игрока ---------------------------------------

    /** UUID игрока, из которого получился зомби (null — обычный зомби мода). */
    public UUID getPlayerUuid() {
        return this.entityData.get(DATA_ID_PLAYER_UUID).orElse(null);
    }

    public String getPlayerName() {
        return this.entityData.get(DATA_ID_PLAYER_NAME);
    }

    public void setPlayerOwner(UUID uuid, String name) {
        this.entityData.set(DATA_ID_PLAYER_UUID, java.util.Optional.ofNullable(uuid));
        this.entityData.set(DATA_ID_PLAYER_NAME, name == null ? "" : name);
    }

    /** Забирает все предметы игрока: броня/руки надеваются, остальное носится с собой. */
    public void takePlayerItems(Player player) {
        // Броня и руки — на зомби (видно визуально)
        for (EquipmentSlot slot : new EquipmentSlot[] {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
                EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND }) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                this.setItemSlot(slot, stack.copy());
            }
        }
        // Остальное (инвентарь) — с собой, выпадет при убийстве зомби
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && !isEquippedCopy(stack)) {
                this.carriedItems.add(stack.copy());
            }
        }
        player.getInventory().clearContent();
    }

    /** true, если стак — копия того, что уже надет на зомби. */
    private boolean isEquippedCopy(ItemStack stack) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (ItemStack.isSameItemSameComponents(getItemBySlot(slot), stack)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Смерть зомби-двойника: выпадает всё, что он нёс — и надетое (броня,
     * оружие игрока), и «в кармане» (инвентарь). Вызывается до ванильного
     * dropEquipment, поэтому очищенные слоты не выпадут второй раз.
     */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, damageSource, recentlyHit);
        // S10.4: зомби-версии эндерменов (origin=enderman) выпадают с
        // жемчугом Края (PLAN.md: без Энда жемчуг доступен только так)
        if (this.getOrigin() == com.skadiproject.outbreak.MobOrigins.ENDERMAN
                && level.random.nextInt(100) < com.skadiproject.outbreak.Config.ENDERMAN_PEARL_CHANCE.get()) {
            int count = com.skadiproject.outbreak.Config.ENDERMAN_PEARL_COUNT.get();
            if (count > 0) {
                this.spawnAtLocation(new ItemStack(net.minecraft.world.item.Items.ENDER_PEARL, count));
            }
        }
        // 1.3.1 (S39.2): дополнительный дроп материалов носителя (один бросок
        // drops.extraChance на смерть; боссы и двойники не дают — PLAN 2.1)
        com.skadiproject.outbreak.InfectedDrops.dropFor(this, level);
        for (ItemStack stack : this.carriedItems) {
            if (!stack.isEmpty()) {
                this.spawnAtLocation(stack.copy());
            }
        }
        this.carriedItems.clear();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack equipped = this.getItemBySlot(slot);
            if (!equipped.isEmpty()) {
                this.spawnAtLocation(equipped.copy());
                this.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
    }

    /** Список ItemEntity с выпавшими предметами вокруг зомби (для тестов). */
    public static List<ItemEntity> droppedItems(net.minecraft.world.level.Level level, double x, double y, double z, double radius) {
        List<ItemEntity> result = new ArrayList<>();
        for (var entity : level.getEntitiesOfClass(ItemEntity.class,
                new net.minecraft.world.phys.AABB(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius))) {
            result.add(entity);
        }
        return result;
    }

    /**
     * 1.3.1 (S40.2): выпадение снаряжения и «кармана» рядом (д7) — то же
     * правило, что при смерти двойника, но для лечения антидотом (без
     * жемчуга и лут-таблицы). Очищает слоты и карман.
     */
    public void dropCarriedItems() {
        for (ItemStack stack : this.carriedItems) {
            if (!stack.isEmpty()) {
                this.spawnAtLocation(stack.copy());
            }
        }
        this.carriedItems.clear();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack equipped = this.getItemBySlot(slot);
            if (!equipped.isEmpty()) {
                this.spawnAtLocation(equipped.copy());
                this.setItemSlot(slot, ItemStack.EMPTY);
            }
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
