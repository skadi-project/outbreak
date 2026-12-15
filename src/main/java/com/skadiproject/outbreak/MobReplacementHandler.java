package com.skadiproject.outbreak;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Замена враждебных мобов и жителей на зомби (S3.2, S3.4) и блокировка
 * ванильного лечения зомби-жителей золотым яблоком.
 *
 * <p>Механика: на {@link EntityJoinLevelEvent} (срабатывает и при спавне,
 * и при загрузке сущности из чанка) враждебный моб/житель Верхнего мира
 * отменяется и ставится в очередь замены. Очередь обрабатывается в конце
 * тика сервера: во время загрузки чанка событие может прийти до статуса
 * FULL, и добавлять замену в этот момент нельзя (риск дедлока загрузки чанков).
 *
 * <p>Животное или житель остаётся в мире до успешной замены.
 * При обработке очереди лимит проверяется заново.
 *
 * <p>Животные с волны 2 идут тремя путями (S58.1, S58.2): уже живое
 * животное превращается при загрузке чанка и старте волны независимо от
 * цели обычного спавна; мировая попытка спавна (натуральный спавн,
 * потомство) подменяется одним заражённым того же вида в рамках цели и
 * лимитов, а при отказе остаётся мирным; ручной спавн (яйцо, раздатчик,
 * {@code /summon}) при появлении не трогается. Вид без излечимого варианта
 * не заменяется и не удаляется. Потомство двух иммунных родителей рождается
 * иммунным ({@link ImmunityInheritanceHandler}) и общим правилам не подчиняется.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class MobReplacementHandler {

    /**
     * Отложенная замена: снимок исходного моба для спавна в конце тика.
     * kind — какая сущность будет создана: InfectedZombie или ZombieVillager.
     */
    private record Replacement(
            ResourceKey<Level> dimension,
            double x, double y, double z,
            float yRot,
            EntityType<? extends LivingEntity> kind,
            int origin,
            double maxHealth, double health,
            double speed,
            double attackDamage,
            VillagerProfession profession,
            int villagerLevel,
            boolean baby,
            LivingEntity original,
            boolean ordinary,
            // S73.1: путь «заражённой деревни» (удалённое заражение RemoteVillageInfection,
            // ночной рейд через forceInfect с деревенским происхождением) — зомби получает шлем.
            boolean villageOrigin) {
    }

    private static final Queue<Replacement> PENDING = new ConcurrentLinkedQueue<>();

    /**
     * Число замен в очереди (для тестов лимита S3.8).
     */
    public static int pendingCount() {
        return PENDING.size();
    }

    /** 1.3.1 (тесты S40.4): очистить очередь замен (изолировать тест батча). */
    public static void clearPendingForTests() {
        PENDING.clear();
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Entity entity = event.getEntity();

        // Боссы из конфига удаляются и не спавнятся на любой волне
        if (isRemovedBoss(entity)) {
            event.setCanceled(true);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Removed boss {} (loadedFromDisk={})",
                        entity.getType(), event.loadedFromDisk());
            }
            return;
        }

        // Ванильный зомби-житель остаётся как есть: он нужен для антидота (S5.5)
        if (entity instanceof ZombieVillager) {
            return;
        }
        // S72.1 (полевой фикс S76.2-ответ): участник ванильного рейда разбойников
        // при появлении (SpawnReason.RAID: волна рейда) НЕ подменяется —
        // иначе полоса рейда есть, а рейдеры превращаются в заражённых зомби.
        if (entity instanceof net.minecraft.world.entity.raid.Raider raider
                && raider.getCurrentRaid() != null) {
            return;
        }

        // 1.3.1 (S40.4, правило 14): иммунитет во всех путях заражения —
        // иммунная сущность не заменяется ни при спавне, ни при загрузке
        // чанка (один гейт до всех ветвей: животные, жители, враги)
        if (entity instanceof LivingEntity living && InfectionImmunity.has(living)) {
            return;
        }

        // Животные (волна 2+): мирные и нейтральные, кроме прирученных (S3.5).
        // Новые детёныши и потомство попадают сюда же при спавне.
        // S66.1: превращение животных — только Верхний мир. В Нижнем мире
        // курица (маунт джокки) и прочие животные не превращаются и не
        // удаляются, иначе детёныш пиглина/пиглин верхом на курице исчезают.
        if (entity instanceof Animal animal && Config.INFECT_ANIMALS.get()) {
            if (!animalConversionAllowed(level)) {
                return;
            }
            WaveState waveState = WaveState.get(level.getServer().overworld());
            if (waveState.getWave() < 2 || isTamed(animal)) return;
            // S58.2: подменяется и превращается только вид, у которого есть
            // излечимый заражённый вариант (MobOrigins). Неподдерживаемые
            // виды остаются обычными и не удаляются.
            if (!hasCurableVariant(animal.getType())) return;
            if (event.loadedFromDisk()) {
                // Превращение уже живого животного (S58.1): не зависит от
                // цели обычного спавна, мировой и локальный cap обязательны.
                queueAnimalConversion(animal, level);
            } else if (!isManualSpawn(animal.getSpawnType()) && !replacementBlocked(level, animal)) {
                // Подмена мировой попытки спавна (S58.2): замена встаёт на
                // место оригинала в конце тика, оригинал остаётся при отказе.
                queueExisting(animal, level);
                if (Config.DEBUG.get()) {
                    Outbreak.LOGGER.info("[Outbreak] Queued animal substitution {} ({}) at ({}, {}, {})",
                            animal.getType(), animal.getSpawnType(), animal.getX(), animal.getY(), animal.getZ());
                }
            }
            return;
        }

        // Житель (волна 1+): превращается в зомби-жителя (S3.4)
        if (entity instanceof Villager && Config.INFECT_VILLAGERS.get()) {
            WaveState waveState = WaveState.get(level.getServer().overworld());
            if (waveState.getWave() >= 1) {
                if (replacementBlocked(level, entity)) {
                    return;
                }
                queueExisting((LivingEntity) entity, level);
                if (Config.DEBUG.get()) {
                    Outbreak.LOGGER.info("[Outbreak] Queued villager conversion at ({}, {}, {})",
                            entity.getX(), entity.getY(), entity.getZ());
                }
                return;
            }
            return;
        }

        if (!Config.REPLACE_HOSTILE_MOBS.get()) {
            return;
        }
        // Только Верхний мир
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        // Наши зомби и невраждебные мобы не заменяются
        if (entity instanceof InfectedZombie || !(entity instanceof Enemy)) {
            return;
        }
        // Только с волны 1 (в Безумии волна заведомо >= 10)
        WaveState waveState = WaveState.get(level.getServer().overworld());
        if (waveState.getWave() < 1) {
            return;
        }

        if (!(entity instanceof LivingEntity living)) {
            return;
        }

        // S30.7: при переполненном лимите моб не остаётся ванильным (иначе на
        // высокой волне мир полон обычных мобов) и не превращается в зомби
        // (иначе лимит не работает). Моб просто уходит из мира.
        if (replacementBlocked(level, entity)) {
            if (event.loadedFromDisk() && ZombieCapHandler.isCapped(entity.getType())) {
                return;
            }
            event.setCanceled(true);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] DROP hostile above cap {} at ({}, {}, {})",
                        entity.getType(), entity.getX(), entity.getY(), entity.getZ());
            }
            return;
        }

        event.setCanceled(true);
        PENDING.add(snapshot(living, level, null, true, false));
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Queued replacement of {} at ({}, {}, {})",
                    entity.getType(), entity.getX(), entity.getY(), entity.getZ());
        }
    }

    private static boolean replacementBlocked(ServerLevel level, Entity entity) {
        return ZombieDensityController.ordinaryTargetReached(level)
                || ZombieCapHandler.capReached(level, entity.getX(), entity.getY(), entity.getZ());
    }

    /**
     * Блокировка ванильного лечения зомби-жителя золотым яблоком (S3.4).
     * Лечение зомби-жителей в этом моде делает антидот (S5.5).
     */
    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getTarget() instanceof ZombieVillager)) {
            return;
        }
        ItemStack held = event.getItemStack();
        if (!held.is(Items.GOLDEN_APPLE)) {
            return;
        }
        event.setCanceled(true);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Blocked vanilla curing attempt on ZombieVillager by {}",
                    event.getEntity().getName().getString());
        }
    }

    /**
     * Обработка очереди замен в конце тика сервера.
     * Проверяем лимит на фактический момент спавна, так как несколько
     * мобов могут попасть в очередь до создания первого заражённого.
     */
    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        Replacement r;
        while ((r = PENDING.poll()) != null) {
            ServerLevel level = server.getLevel(r.dimension());
            LivingEntity original = r.original();
            boolean peaceful = original instanceof Animal || original instanceof Villager;
            if (level == null || (original != null && (!original.isAlive() || original.level() != level
                    || InfectionImmunity.has(original)))
                    || (peaceful && level.getEntity(original.getUUID()) != original)
                    || (original instanceof Animal && MobOrigins.typeFor(r.origin()) != original.getType())
                    || (r.ordinary() && ZombieDensityController.ordinaryTargetReached(level))) {
                continue;
            }
            double x = original != null ? original.getX() : r.x();
            double y = original != null ? original.getY() : r.y();
            double z = original != null ? original.getZ() : r.z();
            if (ZombieCapHandler.capReached(level, x, y, z)) {
                continue;
            }
            LivingEntity spawned = r.kind().create(level);
            if (spawned == null) {
                continue;
            }
            spawned.moveTo(x, y, z, original != null ? original.getYRot() : r.yRot(), 0.0F);
            // S73.1: зомби пути заражённой деревни (удалённое заражение, ночной рейд) — шлем от солнца
            if (r.villageOrigin()) {
                maybeEquipVillageHelmet(spawned);
            }

            if (spawned instanceof InfectedZombie zombie) {
                zombie.setOrigin(r.origin());
                // S75.1: вариация животного происхождения (21-34) — текстура носителя origin_<вид> вместо базового
                if (r.origin() >= 21 && r.origin() <= 34) {
                    String carrierId = TextureRegistry.carrierIdForOrigin(r.origin());
                    if (carrierId != null) {
                        zombie.setVariantId(carrierId);
                    }
                }
                // Базовые характеристики оригинала (S3.2): здоровье, скорость, урон
                copyAttribute(zombie.getAttribute(Attributes.MAX_HEALTH), r.maxHealth());
                zombie.setHealth((float) Math.min(r.maxHealth(), r.health()));
                copyAttribute(zombie.getAttribute(Attributes.MOVEMENT_SPEED), r.speed());
                if (r.attackDamage() > 0.0) {
                    copyAttribute(zombie.getAttribute(Attributes.ATTACK_DAMAGE), r.attackDamage());
                }
                // S6.1: вид из реестра — только для зомби «ванильного» происхождения
                // (мобы-носители 1-10); атрибуты вида поверх базовых
                if (r.origin() >= 1 && r.origin() <= 10) {
                    int wave = WaveState.get(level.getServer().overworld()).getWave();
                    var variant = ZombieVariants.pick(wave, level.getRandom());
                    if (variant != null) {
                        zombie.setVariantId(variant.id());
                        zombie.applyVariant(variant);
                    }
                }
            } else if (spawned instanceof ZombieVillager zombieVillager) {
                // Профессия, уровень и возраст сохраняются; здоровье переносится.
                // Скорость и урон остаются ванильными для зомби-жителя.
                if (r.profession() != null) {
                    zombieVillager.setVillagerData(zombieVillager.getVillagerData()
                            .setProfession(r.profession())
                            .setLevel(r.villagerLevel()));
                }
                zombieVillager.setBaby(r.baby());
                double maxHealth = zombieVillager.getAttribute(Attributes.MAX_HEALTH).getValue();
                zombieVillager.setHealth((float) Math.min(maxHealth, r.health()));
            }

            if (peaceful && spawned instanceof Mob mob) {
                mob.setCustomName(original.getCustomName());
                mob.setCustomNameVisible(original.isCustomNameVisible());
                mob.setBaby(original.isBaby());
                if (original instanceof Animal || (original instanceof Mob source && source.isPersistenceRequired())) {
                    mob.setPersistenceRequired();
                }
                if (level.getBlockCollisions(mob, mob.getBoundingBox()).iterator().hasNext()) {
                    continue;
                }
            }
            if (!level.addFreshEntity(spawned)) {
                continue;
            }
            // S73.1: шлем после добавления в мир — если экипировка списалась при добавлении
            if (r.villageOrigin()) {
                maybeEquipVillageHelmet(spawned);
            }
            if (original != null) {
                original.discard();
            }
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Spawned {} (origin={}) replacing mob at ({}, {}, {})",
                        r.kind().toShortString(), r.origin(), x, y, z);
            }
        }
    }

    /**
     * Снимок характеристик исходного моба. Для жителя — превращение в зомби-жителя
     * с сохранением профессии; для остальных — InfectedZombie.
     *
     * @param villageOrigin путь «заражённой деревни» (S73.1): зомби получит шлем
     */
    private static Replacement snapshot(LivingEntity original, ServerLevel level,
            LivingEntity originalToReplace, boolean ordinary, boolean villageOrigin) {
        EntityType<? extends LivingEntity> kind = Outbreak.INFECTED_ZOMBIE.get();
        int origin = MobOrigins.codeFor(original.getType());
        double maxHealth = valueOf(original.getAttribute(Attributes.MAX_HEALTH));
        double health = Math.min(original.getHealth(), maxHealth);
        double speed = valueOf(original.getAttribute(Attributes.MOVEMENT_SPEED));
        double attackDamage = valueOf(original.getAttribute(Attributes.ATTACK_DAMAGE));
        VillagerProfession profession = null;
        int villagerLevel = 0;

        if (original instanceof Villager villager) {
            kind = EntityType.ZOMBIE_VILLAGER;
            origin = MobOrigins.VILLAGER;
            profession = villager.getVillagerData().getProfession();
            villagerLevel = villager.getVillagerData().getLevel();
            // Скорость/урон/макс. здоровье остаются ванильными для зомби-жителя
            maxHealth = 0.0;
            speed = 0.0;
            attackDamage = 0.0;
        }

        return new Replacement(
                level.dimension(),
                original.getX(), original.getY(), original.getZ(),
                original.getYRot(),
                kind,
                origin,
                maxHealth,
                health,
                speed,
                attackDamage,
                profession,
                villagerLevel,
                original.isBaby(), originalToReplace, ordinary, villageOrigin);
    }

    /**
     * S73.1: шлем зомби пути заражённой деревни (только InfectedZombie/зомби-житель
     * из этой очереди; шанс/предмет из конфига, 0 = старое поведение). Неизвестный
     * id предмета — без шлема (разовое предупреждение). Действует на слот головы:
     * ванильный Zombie.isSunSensitive() при непустом слое головы — не загорается.
     */
    private static void maybeEquipVillageHelmet(LivingEntity spawned) {
        if (!Config.VILLAGE_INFECTED_HELMET_ENABLED.get()) {
            return;
        }
        double chance = Config.VILLAGE_INFECTED_HELMET_CHANCE.get();
        if (chance <= 0.0 || spawned.getRandom().nextDouble() >= chance) {
            return;
        }
        ItemStack helmet = Config.villageInfectedHelmetItem();
        if (helmet.isEmpty()) {
            return;
        }
        spawned.setItemSlot(EquipmentSlot.HEAD, helmet);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Village-infection zombie helmet: {} (chance {})",
                    helmet.getItem().toString(), chance);
        }
    }

    /** S73.1 (тесты): прямая выдача шлема в обход очереди. */
    public static void maybeEquipVillageHelmetForTests(LivingEntity spawned) {
        maybeEquipVillageHelmet(spawned);
    }

    /**
     * Принудительное заражение сущности вне спавна (S10.1: рейды на деревни —
     * «жители, которых не защитили, заражаются»). Ставит сущность в очередь
     * замен как если бы она только что заспавнилась: житель превращается в
     * зомби-жителя с сохранением профессии.
     *
     * @param villageOrigin S73.1: true — деревенский путь (зомби со шлемом)
     */
    public static void forceInfect(LivingEntity entity, ServerLevel level) {
        forceInfect(entity, level, false);
    }

    public static void forceInfect(LivingEntity entity, ServerLevel level, boolean villageOrigin) {
        if (level.isClientSide() || entity.isRemoved()) return;
        if (entity instanceof InfectedZombie || entity instanceof ZombieVillager) return;
        // 1.3.1 (S40.4, правило 14): иммунная сущность не заражается
        // принудительно и замены в очереди не оставляет
        if (InfectionImmunity.has(entity)) return;
        if (ZombieCapHandler.capReached(level, entity.getX(), entity.getY(), entity.getZ())) return;
        PENDING.add(snapshot(entity, level, entity, false, villageOrigin));
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Force infect {} at ({}, {}, {})",
                    entity.getType(), entity.getX(), entity.getY(), entity.getZ());
        }
    }

    private static double valueOf(AttributeInstance attribute) {
        return attribute == null ? 0.0 : attribute.getValue();
    }

    /**
     * Замена уже существующего моба в загруженном чанке (S3.3, старт волны):
     * оригинал удаляется только после успешного добавления замены.
     */
    static void queueExisting(LivingEntity original, ServerLevel level) {
        PENDING.add(snapshot(original, level, original, true, false));
    }

    static void queueAnimalConversion(Animal animal, ServerLevel level) {
        PENDING.add(snapshot(animal, level, animal, false, false));
    }

    /**
     * S58.2: у вида есть излечимый заражённый вариант — код носителя из
     * {@link MobOrigins} возвращает тот же вид, и антидот восстанавливает
     * исходное животное. Неподдерживаемые виды не подменяются и не удаляются.
     */
    /**
     * S66.1: превращение/удаление животных разрешено только в Верхнем мире.
     * В Нижнем мире курица-джиг (маунт пиглина-джокки) и другие животные не
     * трогаются — иначе детёныш пиглина и пиглин верхом на курице пропадают.
     */
    static boolean animalConversionAllowed(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD;
    }

    static boolean hasCurableVariant(EntityType<?> type) {
        return MobOrigins.typeFor(MobOrigins.codeFor(type)) == type;
    }

    /**
     * S58.2: ручной спавн не подменяется при появлении. Яйцо и раздатчик
     * исключены с S58.1; {@code /summon} (COMMAND) и ведро — те же ручные
     * источники: животное появляется обычным и может превратиться позже
     * только как уже живое (смена волны, загрузка чанка). Прочие причины
     * появления — мировые (натуральный спавн, спавнер, структура, потомство),
     * как и добавление в мир без причины.
     */
    static boolean isManualSpawn(@org.jetbrains.annotations.Nullable MobSpawnType type) {
        return type == MobSpawnType.COMMAND || type == MobSpawnType.SPAWN_EGG
                || type == MobSpawnType.DISPENSER || type == MobSpawnType.BUCKET;
    }

    static boolean queueVillageInfection(Villager villager, ServerLevel level) {
        if (villager.isRemoved() || InfectionImmunity.has(villager) || replacementBlocked(level, villager)) {
            return false;
        }
        // S72.1: житель с активным ванильным рейдом разбойников у позиции не заражается силой
        if (VillageRaidHandler.vanillaRaidActiveAt(level, villager.blockPosition())) {
            return false;
        }
        // S73.1: путь «заражённой деревни» — зомби-житель получает шлем из конфига
        PENDING.add(snapshot(villager, level, villager, false, true));
        return true;
    }

    /**
     * Приручённое животное (волк, кот, попугай, лошадь) остаётся обычным.
     */
    static boolean isTamed(Entity entity) {
        if (entity instanceof TamableAnimal tamable) {
            return tamable.isTame();
        }
        if (entity instanceof AbstractHorse horse) {
            return horse.isTamed();
        }
        return false;
    }

    private static void copyAttribute(AttributeInstance target, double value) {
        if (target != null && value > 0.0) {
            target.setBaseValue(value);
        }
    }

    private static boolean isRemovedBoss(Entity entity) {
        ResourceLocation key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (key == null) {
            return false;
        }
        String id = key.toString();
        List<? extends String> bosses = Config.REMOVED_BOSSES.get();
        return bosses != null && bosses.contains(id);
    }
}
