package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.resource.ContextAwareReloadListener;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

/**
 * Реестр видов зомби (S6.1). Data-driven: описания в
 * data/outbreak/zombie_variants/*.json, загружаются при перезагрузке
 * ресурсов (в том числе /reload). Новый вид добавляется JSON-файлом
 * без изменения ядра.
 *
 * <p>Волна вида — минимальная волна, с которой он попадает в пул спавна
 * ({@link #availableAt}, {@link #pick}); в Безумии видны все виды.
 */
public final class ZombieVariants {

    private static final Gson GSON = new Gson();
    private static final String FOLDER = "zombie_variants";

    /** Идентификатор базового вида (variant 0, без особых свойств). */
    public static final String BASE_ID = "base";

    private static volatile Map<String, ZombieVariant> byId = Map.of();
    private static volatile List<ZombieVariant> sorted = List.of();
    /** Кумулятивные веса по волнам: волна → сумма весов видов с волной ≤ неё. */
    private static volatile Map<Integer, Long> cumulativeWeights = Map.of();

    private ZombieVariants() {
    }

    /**
     * Вид по идентификатору; null — не найден (или базовый вид).
     */
    public static ZombieVariant byId(String id) {
        if (id == null || BASE_ID.equals(id)) {
            return null;
        }
        return byId.get(id);
    }

    /**
     * Все загруженные виды (без базового), отсортированы по волне и id.
     */
    public static List<ZombieVariant> all() {
        return sorted;
    }

    /**
     * Виды, доступные с данной волны (включительно). Виды с весом 0
     * (боссы, S8.3) в натуральный выбор не попадают.
     */
    public static List<ZombieVariant> availableAt(int wave) {
        List<ZombieVariant> result = new ArrayList<>();
        for (ZombieVariant variant : sorted) {
            if (variant.wave() <= wave && variant.weight() > 0) {
                result.add(variant);
            }
        }
        return result;
    }

    /**
     * Взвешенный случайный выбор вида, доступного с данной волны.
     * null — на этой волне специальных видов нет.
     */
    public static ZombieVariant pick(int wave, RandomSource random) {
        List<ZombieVariant> pool = availableAt(wave);
        double scale = Config.VARIANT_WEIGHT_SCALE.get();
        if (scale <= 0.0) {
            return null;
        }
        double total = 0.0;
        for (ZombieVariant variant : pool) {
            total += variant.weight() * scale;
        }
        if (total <= 0.0) {
            return null;
        }
        double roll = random.nextDouble() * total;
        for (ZombieVariant variant : pool) {
            roll -= variant.weight() * scale;
            if (roll < 0.0) {
                return variant;
            }
        }
        return null;
    }

    /**
     * Подписка на перезагрузку ресурсов. Вызывается из Outbreak.
     */
    public static void register(AddReloadListenerEvent event) {
        event.addListener(new Listener());
    }

    private static class Listener extends SimpleJsonResourceReloadListener {
        Listener() {
            super(GSON, FOLDER);
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
            var ops = makeConditionalOps();
            Map<String, ZombieVariant> loaded = new LinkedHashMap<>();
            for (Map.Entry<ResourceLocation, JsonElement> entry : files.entrySet()) {
                String id = entry.getKey().getPath();
                if (ZombieVariants.BASE_ID.equals(id)) {
                    continue;
                }
                try {
                    var parsed = ZombieVariant.CODEC.parse(ops, entry.getValue());
                    var result = parsed.resultOrPartial(
                            error -> Outbreak.LOGGER.warn("[Outbreak] Could not decode zombie variant {} - {}", entry.getKey(), error));
                    if (result.isPresent()) {
                        ZombieVariant variant = result.get();
                        loaded.put(id, new ZombieVariant(id, variant.wave(), variant.maxHealth(),
                                variant.speed(), variant.attackDamage(), variant.weight(), variant.texture()));
                    }
                } catch (JsonParseException e) {
                    Outbreak.LOGGER.warn("[Outbreak] Failed to read zombie variant {}: {}", entry.getKey(), e.toString());
                }
            }
            publish(loaded);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Loaded {} zombie variants: {}", loaded.size(), loaded.keySet());
            }
        }
    }

    /**
     * Атомарная публикация загруженного набора.
     */
    private static synchronized void publish(Map<String, ZombieVariant> loaded) {
        byId = Collections.unmodifiableMap(loaded);
        List<ZombieVariant> list = new ArrayList<>(loaded.values());
        list.sort((a, b) -> {
            int byWave = Integer.compare(a.wave(), b.wave());
            return byWave != 0 ? byWave : a.id().compareTo(b.id());
        });
        sorted = Collections.unmodifiableList(list);
    }
}
