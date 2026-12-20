package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/**
 * Индекс хранилищ по чанкам (S7.7, PLAN.md раздел 10).
 *
 * <p>Хранилище — блок с инвентарём из списка в конфиге (сундуки,
 * сундуки-ловушки, бочки, шалкеры; записи вида {@code #minecraft:tag}
 * считываются как теги блоков). Индекс заполняется лениво: при первом
 * запросе радиуса сканируются block-entities чанков, попадающих в радиус
 * (дёшево: сущностей-контейнеров в чанке единицы), результат кэшируется
 * по чанку. Обновляется при установке и поломке блока (события NeoForge);
 * протухшие позиции проверяются при использовании. Поиск ограничен
 * радиусом (правило 6).
 */
public final class StorageIndex {

    private StorageIndex() {
    }

    /** dimension -> (ключ чанка -> позиции хранилищ). */
    private static final Map<ResourceKey<Level>, Map<Long, Set<BlockPos>>> INDEX =
            new ConcurrentHashMap<>();

    /** dimension -> чанки, просканированные хотя бы раз. */
    private static final Map<ResourceKey<Level>, Set<Long>> SCANNED =
            new ConcurrentHashMap<>();

    /**
     * Хранилище ли этот блок (по списку конфига + наличие инвентаря).
     */
    public static boolean isStorage(BlockState state, ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof net.minecraft.world.Container
                && isStorageId(state);
    }

    /**
     * Совпадает ли блок со списком конфига (id или "#тег").
     */
    private static boolean isStorageId(BlockState state) {
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getKey(state.getBlock());
        for (String entry : Config.STORAGE_BLOCKS.get()) {
            if (entry.startsWith("#")) {
                ResourceLocation tagId = ResourceLocation.tryParse(entry.substring(1));
                if (tagId != null) {
                    TagKey<net.minecraft.world.level.block.Block> tag = TagKey.create(Registries.BLOCK, tagId);
                    if (state.is(tag)) {
                        return true;
                    }
                }
            } else if (entry.equals(id.toString())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Добавить позицию в индекс (при установке хранилища).
     */
    public static void index(ServerLevel level, BlockPos pos) {
        INDEX.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>())
                .computeIfAbsent(ChunkPos.asLong(pos), k -> ConcurrentHashMap.newKeySet())
                .add(pos.immutable());
    }

    /**
     * Убрать позицию из индекса (при поломке хранилища).
     */
    public static void unindex(ServerLevel level, BlockPos pos) {
        var chunkMap = INDEX.get(level.dimension());
        if (chunkMap != null) {
            var set = chunkMap.get(ChunkPos.asLong(pos));
            if (set != null) {
                set.remove(pos.immutable());
            }
        }
    }

    /**
     * Хранилища в радиусе от точки. Чанки, попадающие в радиус, лениво
     * сканируются (один раз за жизнь индекса; далее — только события
     * установки/поломки). Позиции проверяются: протухшие (блок сменился)
     * выкидываются из индекса.
     */
    public static List<BlockPos> near(ServerLevel level, BlockPos center, double radius) {
        ensureScanned(level, center, radius);
        List<BlockPos> result = new ArrayList<>();
        var chunkMap = INDEX.get(level.dimension());
        if (chunkMap == null) {
            return result;
        }
        double r2 = radius * radius;
        Set<Long> chunkKeys = chunkKeysInRadius(center, radius);
        for (Long key : chunkKeys) {
            Set<BlockPos> positions = chunkMap.get(key);
            if (positions == null) {
                continue;
            }
            for (var it = positions.iterator(); it.hasNext();) {
                BlockPos pos = it.next();
                BlockState state = level.getBlockState(pos);
                if (!(level.getBlockEntity(pos) instanceof net.minecraft.world.Container)
                        || !isStorageId(state)) {
                    it.remove(); // протухло
                    continue;
                }
                if (pos.distSqr(center) <= r2) {
                    result.add(pos);
                }
            }
        }
        return result;
    }

    /**
     * Ключи чанков, попадающих в радиус.
     */
    private static Set<Long> chunkKeysInRadius(BlockPos center, double radius) {
        Set<Long> keys = new java.util.HashSet<>();
        int minX = (int) Math.floor((center.getX() - radius) / 16.0);
        int maxX = (int) Math.floor((center.getX() + radius) / 16.0);
        int minZ = (int) Math.floor((center.getZ() - radius) / 16.0);
        int maxZ = (int) Math.floor((center.getZ() + radius) / 16.0);
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                keys.add(ChunkPos.asLong(cx, cz));
            }
        }
        return keys;
    }

    /**
     * Ленивое сканирование чанков радиуса: block-entities чанка проверяются
     * на контейнеры из конфига (сущностей-контейнеров в чанке единицы).
     */
    private static void ensureScanned(ServerLevel level, BlockPos center, double radius) {
        var scanned = SCANNED.computeIfAbsent(level.dimension(), k -> ConcurrentHashMap.newKeySet());
        for (Long key : chunkKeysInRadius(center, radius)) {
            if (!scanned.add(key)) {
                continue;
            }
            ChunkPos chunkPos = new ChunkPos(key);
            LevelChunk chunk = level.getChunk(chunkPos.x, chunkPos.z);
            for (var entry : chunk.getBlockEntities().entrySet()) {
                if (entry.getValue() instanceof net.minecraft.world.Container) {
                    BlockState state = level.getBlockState(entry.getKey());
                    if (isStorageId(state)) {
                        index(level, entry.getKey());
                    }
                }
            }
        }
    }

    /**
     * Сброс индекса (для тестов).
     */
    public static void clear() {
        INDEX.clear();
        SCANNED.clear();
    }
}
