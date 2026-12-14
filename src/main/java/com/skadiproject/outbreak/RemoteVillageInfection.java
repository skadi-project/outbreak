package com.skadiproject.outbreak;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * Деревни без игроков (S10.2, PLAN.md раздел 9, допущение: «деревни без
 * игроков заражаются при первой загрузке их чанков после начала волны»):
 * при загрузке чанка с POI деревни — если волна >= 1 и в деревне нет
 * игрока, её жители заражаются (превращаются в зомби-жителей через
 * {@link MobReplacementHandler#queueVillageInfection}). Деревня помечается
 * заражённой (ключ координат центральной POI-точки) — пометка переживает
 * перезапуск ({@code SavedData}), чтобы жители не заражались повторно
 * при перезагрузке тех же чанков.
 *
 * <p>Ограничение по частоте (правило 6): раз в секунду один «пост-
 * обработчик» очереди чанков, а не тяжёлая работа на ChunkEvent.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class RemoteVillageInfection {

    private RemoteVillageInfection() {
    }

    /** Очередь загруженных чанков Верхнего мира (обрабатывается раз в секунду). */
    private static final java.util.Queue<LevelChunk> PENDING_CHUNKS = new java.util.concurrent.ConcurrentLinkedQueue<>();

    /** Последняя обработка (тип тика). */
    private static long lastProcessGameTime = -1;

    // ------------------------------------------------------------------
    // Помеченные деревни (SavedData)
    // ------------------------------------------------------------------

    /** Ключ дерева: "x,z" по позиции POI. */
    static String villageKey(BlockPos pos) {
        return pos.getX() + "," + pos.getZ();
    }

    /** SavedData: набор ключей уже заражённых деревень. */
    public static class InfectedVillages extends SavedData {
        private final Set<String> villages = new HashSet<>();

        public static InfectedVillages get(ServerLevel overworld) {
            return overworld.getServer().overworld().getDataStorage()
                    .computeIfAbsent(new SavedData.Factory<>(InfectedVillages::new, InfectedVillages::load), DATA_NAME);
        }

        public boolean isInfected(BlockPos poiPos) {
            return villages.contains(villageKey(poiPos));
        }

        public void markInfected(BlockPos poiPos) {
            villages.add(villageKey(poiPos));
            setDirty();
        }

        public int size() {
            return villages.size();
        }

        public static InfectedVillages load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
            InfectedVillages state = new InfectedVillages();
            ListTag list = tag.getList("villages", Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                state.villages.add(list.getString(i));
            }
            return state;
        }

        @Override
        public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider provider) {
            ListTag list = new ListTag();
            for (String key : villages) {
                list.add(StringTag.valueOf(key));
            }
            tag.put("villages", list);
            return tag;
        }
    }

    public static final String DATA_NAME = "outbreak_infected_villages";

    // ------------------------------------------------------------------
    // Загрузка чанков
    // ------------------------------------------------------------------

    /**
     * Загрузка чанка Верхнего мира: ставим в очередь на отложенную
     * проверку (ChunkEvent может быть частым — правило 6).
     */
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD) return;
        if (!(event.getChunk() instanceof LevelChunk chunk)) return;
        PENDING_CHUNKS.add(chunk);
    }

    /**
     * Тик сервера: раз в секунду обрабатывать очередь чанков.
     */
    @SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        ServerLevel overworld = event.getServer().overworld();
        if (PENDING_CHUNKS.isEmpty()) return;
        long now = overworld.getGameTime();
        if (lastProcessGameTime > 0 && now - lastProcessGameTime < 20L) return;
        lastProcessGameTime = now;

        int wave = WaveState.get(overworld).getWave();
        InfectedVillages infected = InfectedVillages.get(overworld);

        LevelChunk chunk;
        while ((chunk = PENDING_CHUNKS.poll()) != null) {
            if (wave < 1) continue;
            processChunk(overworld, chunk, wave, infected);
        }
    }

    /**
     * Проверка чанка: POI деревни внутри? Деревня уже помечена? Игрок в
     * деревне? — если нет игрока и не помечена: пометить и заразить
     * жителей в радиусе деревни.
     */
    static void processChunk(ServerLevel overworld, LevelChunk chunk, int wave, InfectedVillages infected) {
        var poiManager = overworld.getPoiManager();
        BlockPos chunkCenter = chunk.getPos().getWorldPosition().offset(8, 0, 8);
        // POI деревни в радиусе чанка (чанк 16 блоков; POI может быть у края)
        BlockPos villagePoi = poiManager.getInSquare(
                        holder -> holder.is(PoiTypeTags.VILLAGE), chunkCenter, 16,
                        PoiManager.Occupancy.ANY)
                .map(r -> new BlockPos(r.getPos()))
                .min((a, b) -> {
                    double da = a.distSqr(chunkCenter);
                    double db = b.distSqr(chunkCenter);
                    return Double.compare(da, db);
                })
                .orElse(null);
        if (villagePoi == null) return;
        if (infected.isInfected(villagePoi)) return;
        if (VillageRaidHandler.playerNearVillage(overworld, villagePoi,
                VillageRaidHandler.playerVillageRadius())) {
            return; // в деревне игрок — там работает рейд (S10.1), не удалённое заражение
        }

        if (infectVillagersAround(overworld, villagePoi) > 0) {
            infected.markInfected(villagePoi);
            Outbreak.LOGGER.info("[Outbreak] Remote village infection queued at {} (wave {}, no nearby players)",
                    villagePoi.toShortString(), wave);
        }
    }

    /**
     * Заразить всех жителей в радиусе деревни.
     *
     * @return число жителей в очереди на заражение
     */
    static int infectVillagersAround(ServerLevel overworld, BlockPos villagePoi) {
        int radius = VillageRaidHandler.playerVillageRadius();
        var villagers = overworld.getEntitiesOfClass(Villager.class,
                AABB.ofSize(new net.minecraft.world.phys.Vec3(
                                villagePoi.getX(), villagePoi.getY(), villagePoi.getZ()),
                        radius * 2.0, 64.0, radius * 2.0));
        int count = 0;
        for (Villager v : villagers) {
            if (MobReplacementHandler.queueVillageInfection(v, overworld)) {
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------
    // Тесты
    // ------------------------------------------------------------------

    /** Сброс (GameTest). */
    public static void resetForTests() {
        PENDING_CHUNKS.clear();
        lastProcessGameTime = -1;
    }

    /** Число помеченных деревень (GameTest). */
    public static int infectedCountForTests(ServerLevel overworld) {
        return InfectedVillages.get(overworld).size();
    }
}
