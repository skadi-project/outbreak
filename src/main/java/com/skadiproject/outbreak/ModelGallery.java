package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Стенд просмотра моделей (S14.6): расставляет зомби рядами перед игроком,
 * ставит им таблички с именем и убирает по команде.
 *
 * <p>Зомби галереи: без ИИ, неуязвимы, не исчезают, помечены тегом
 * {@link #TAG}, не считаются в лимитах ({@link ZombieCapHandler} их
 * пропускает по тегу) и смотрят на игрока.
 */
public final class ModelGallery {

    /** Тег зомби галереи: по нему лимит и уборка находят своих. */
    public static final String TAG = "outbreak_gallery";

    /** Группы для команды {@code /outbreak gallery <группа>}. */
    public enum Group {
        VARIANTS("variants"),
        BOSSES("bosses"),
        CARRIERS("carriers"),
        ALL("all");

        private final String key;

        Group(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }

        public static Group byKey(String key) {
            for (Group g : values()) {
                if (g.key.equals(key)) {
                    return g;
                }
            }
            return ALL;
        }
    }

    private ModelGallery() {
    }

    /**
     * Идентификаторы для группы в порядке показа.
     */
    public static List<String> ids(Group group) {
        List<String> out = new ArrayList<>();
        if (group == Group.VARIANTS || group == Group.ALL) {
            for (String id : VARIANT_IDS) {
                out.add(id);
            }
        }
        if (group == Group.BOSSES || group == Group.ALL) {
            out.addAll(BOSS_IDS);
        }
        if (group == Group.CARRIERS || group == Group.ALL) {
            out.addAll(CARRIER_IDS);
        }
        if (group == Group.ALL) {
            out.add("zombie_villager");
        }
        return out;
    }

    private static final List<String> VARIANT_IDS = List.of(
            "runner", "brute", "digger", "spitter", "screamer", "foreman", "climber",
            "tracker", "bomber", "phantom", "toxic", "armadillo", "mutant", "queen");

    private static final List<String> BOSS_IDS = List.of(
            "patient_zero", "colossus", "hive_queen", "executioner", "necromancer");

    /** Носители: id и код origin для каждого. */
    private static final List<String> CARRIER_IDS = List.of(
            "origin_zombie", "origin_skeleton", "origin_creeper", "origin_spider",
            "origin_enderman", "origin_witch", "origin_drowned", "origin_husk",
            "origin_stray", "origin_cave_spider", "origin_cow", "origin_pig",
            "origin_sheep", "origin_chicken", "origin_horse", "origin_rabbit",
            "origin_bee", "origin_dolphin", "origin_fox", "origin_goat",
            "origin_llama", "origin_panda", "origin_polar_bear", "origin_wolf");

    /** Код origin по id носителя. */
    public static int originFor(String carrierId) {
        return switch (carrierId) {
            case "origin_zombie" -> MobOrigins.ZOMBIE;
            case "origin_skeleton" -> MobOrigins.SKELETON;
            case "origin_creeper" -> MobOrigins.CREEPER;
            case "origin_spider" -> MobOrigins.SPIDER;
            case "origin_enderman" -> MobOrigins.ENDERMAN;
            case "origin_witch" -> MobOrigins.WITCH;
            case "origin_drowned" -> MobOrigins.DROWNED;
            case "origin_husk" -> MobOrigins.HUSK;
            case "origin_stray" -> MobOrigins.STRAY;
            case "origin_cave_spider" -> MobOrigins.CAVE_SPIDER;
            case "origin_cow" -> MobOrigins.COW;
            case "origin_pig" -> MobOrigins.PIG;
            case "origin_sheep" -> MobOrigins.SHEEP;
            case "origin_chicken" -> MobOrigins.CHICKEN;
            case "origin_horse" -> MobOrigins.HORSE;
            case "origin_rabbit" -> MobOrigins.RABBIT;
            case "origin_bee" -> MobOrigins.BEE;
            case "origin_dolphin" -> MobOrigins.DOLPHIN;
            case "origin_fox" -> MobOrigins.FOX;
            case "origin_goat" -> MobOrigins.GOAT;
            case "origin_llama" -> MobOrigins.LLAMA;
            case "origin_panda" -> MobOrigins.PANDA;
            case "origin_polar_bear" -> MobOrigins.POLAR_BEAR;
            case "origin_wolf" -> MobOrigins.WOLF;
            default -> 0;
        };
    }

    /**
     * Расставляет галерею перед игроком. Возвращает число поставленных зомби.
     *
     * @param spacing расстояние между зомби по ряду (конфиг {@code gallery.spacing})
     */
    public static int spawn(ServerLevel level, net.minecraft.world.entity.player.Player player, Group group, double spacing) {
        clear(level);
        List<String> ids = ids(group);
        int perRow = 7;
        double yaw = player.getYRot();
        double forwardX = -Math.sin(Math.toRadians(yaw));
        double forwardZ = Math.cos(Math.toRadians(yaw));
        // Галерея перед игроком: 6 блоков вперёд, ряды идут назад.
        double baseX = player.getX() + forwardX * 6.0;
        double baseZ = player.getZ() + forwardZ * 6.0;
        int placed = 0;
        for (int i = 0; i < ids.size(); i++) {
            int row = i / perRow;
            int col = i % perRow;
            double offsetAcross = (col - (perRow - 1) / 2.0) * spacing;
            double offsetBack = row * spacing;
            // Поперёк направления взгляда: (−forwardZ, forwardX).
            double x = baseX - forwardZ * offsetAcross + forwardX * offsetBack;
            double z = baseZ + forwardX * offsetAcross + forwardZ * offsetBack;

            InfectedZombie zombie = new InfectedZombie(level);
            zombie.moveTo(x, player.getY(), z, (float) yaw + 180.0F, 0.0F);
            Wire(zombie, ids.get(i));
            level.addFreshEntity(zombie);
            placeLabel(level, zombie, ids.get(i));
            placed++;
        }
        return placed;
    }

    private static void Wire(InfectedZombie zombie, String id) {
        zombie.addTag(TAG);
        zombie.setNoAi(true);
        zombie.setInvulnerable(true);
        zombie.setPersistenceRequired();
        zombie.setSilent(true);
        if (id.startsWith("origin_")) {
            zombie.setOrigin(originFor(id));
        } else if (!"zombie_villager".equals(id)) {
            zombie.setVariantId(id);
            var variant = ZombieVariants.byId(id);
            if (variant != null) {
                zombie.applyVariant(variant);
            }
        }
        // Галерея не должна драться и гореть на солнце.
        var health = zombie.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            zombie.setHealth((float) health.getValue());
        }
        zombie.setRemainingFireTicks(0);
    }

    private static void placeLabel(ServerLevel level, InfectedZombie zombie, String id) {
        zombie.setCustomName(Component.literal(id));
        zombie.setCustomNameVisible(true);
    }

    /**
     * Убирает всех зомби галереи в измерении. Возвращает число удалённых.
     */
    public static int clear(ServerLevel level) {
        // Перебор всех сущностей измерения: галерея может быть далеко от нуля,
        // а getEntitiesOfClass ограничен коробкой.
        List<InfectedZombie> found = new ArrayList<>();
        for (var entity : level.getEntities().getAll()) {
            if (entity instanceof InfectedZombie zombie && zombie.getTags().contains(TAG)) {
                found.add(zombie);
            }
        }
        for (InfectedZombie z : found) {
            z.discard();
        }
        return found.size();
    }

    /** Все галерейные зомби измерения (для уборки и тестов). */
    public static List<InfectedZombie> all(ServerLevel level) {
        List<InfectedZombie> found = new ArrayList<>();
        for (var entity : level.getEntities().getAll()) {
            if (entity instanceof InfectedZombie zombie && zombie.getTags().contains(TAG)) {
                found.add(zombie);
            }
        }
        return found;
    }

    /** Тег ли галерейный зомби (для лимитов и тестов). */
    public static boolean isGallery(net.minecraft.world.entity.Entity entity) {
        return entity.getTags().contains(TAG);
    }
}
