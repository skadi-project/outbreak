package com.skadiproject.outbreak;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

/**
 * S23.3: цвета яиц призыва (PLAN 1.2, раздел 5). Общая часть — работает
 * и на сервере (тесты), обработчик тонирования на клиенте вызывает отсюда.
 *
 * <p>Виды и боссы: запасное значение из идентификатора (данные вида
 * {@code egg_primary}/{@code egg_secondary} сейчас не заданы ни в одном
 * JSON и недоступны клиенту при построении вкладки — решение 19; если
 * цвета появятся в данных, их передачу клиенту добавят вместе с ней).
 * Носители: смесь цветов ванильного яйца оригинала
 * ({@link SpawnEggItem#byId}) и зелёного оттенка заражения; запасной
 * цвет — из идентификатора, если у оригинала нет яйца.
 */
public final class EggColors {

    /** Зелёный оттенок заражения для смеси с цветом ванильного яйца. */
    public static final int INFECTION_GREEN = 0x4F9E4A;

    /** Базовый зомби (без вида и носителя). */
    public static final int BASE_PRIMARY = 0x4A8F43;
    public static final int BASE_SECONDARY = 0x2F5E2B;

    private EggColors() {
    }

    /** Основной цвет яйца по стеку (тонируемый слой 0). */
    public static int primary(ItemStack stack) {
        return color(stack, false);
    }

    /** Цвет пятен яйца по стеку (тонируемый слой 1). */
    public static int secondary(ItemStack stack) {
        return color(stack, true);
    }

    private static int color(ItemStack stack, boolean secondary) {
        try {
            int rgb;
            ZombieSpawn spawn = stack.get(Outbreak.ZOMBIE_SPAWN.get());
            if (spawn != null && spawn.origin().isPresent()) {
                rgb = carrier(spawn.origin().get(), secondary);
            } else if (spawn != null && spawn.variant().isPresent()) {
                rgb = fromId(spawn.variant().get(), secondary);
            } else {
                rgb = secondary ? BASE_SECONDARY : BASE_PRIMARY;
            }
            // ВАЖНО: ItemRenderer (1.21.1) берёт альфу квадрата из альфы тона
            // (renderQuadList: FastColor.ARGB32.alpha(tint)); цвет без альфы
            // рендерится полностью прозрачным — «невидимое яйцо». Ваниль
            // оборачивает цвета яиц в FastColor.ARGB32.opaque.
            return 0xFF000000 | rgb;
        } catch (RuntimeException e) {
            // S24.4: ошибка создания иконки — запасной цвет (базовое яйцо),
            // рендер не падает; одно предупреждение на тип ошибки
            if (WarnOnce.first("egg-color-unexpected:" + e.getClass().getSimpleName())) {
                Outbreak.LOGGER.warn("[Outbreak] Ошибка цвета яйца — запасной цвет базового яйца: {}", e.toString());
            }
            return 0xFF000000 | (secondary ? BASE_SECONDARY : BASE_PRIMARY);
        }
    }

    /**
     * Цвет яйца носителя: смесь цвета ванильного яйца оригинала с зелёным
     * оттенком заражения (50/50); при отсутствии ванильного яйца — цвет
     * из идентификатора. Некорректный путь (S24.4, например
     * {@code minecraft:cow} ронял {@code ResourceLocation}) — цвет
     * из идентификатора и одно предупреждение.
     */
    private static int carrier(String originId, boolean secondary) {
        if (!ResourceLocation.isValidPath(originId)) {
            if (WarnOnce.first("egg-color-bad-carrier:" + originId)) {
                Outbreak.LOGGER.warn(
                        "[Outbreak] Яйцо носителя с некорректным идентификатором \"{}\" — цвет из идентификатора", originId);
            }
            return fromId(originId, secondary);
        }
        var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.withDefaultNamespace(originId));
        SpawnEggItem egg = type == null ? null : SpawnEggItem.byId(type);
        if (egg == null) {
            return fromId(originId, secondary);
        }
        int vanilla = egg.getColor(secondary ? 1 : 0);
        return blend(vanilla, secondary ? darkerGreen() : INFECTION_GREEN, 0.5F);
    }

    private static int darkerGreen() {
        // Тот же зелёный в 60% яркости для слоя пятен
        return blend(INFECTION_GREEN, 0x000000, 0.6F);
    }

    /**
     * Запасной цвет из идентификатора: детерминированный (String.hashCode
     * стабилен), оттенок из хэша; вторичный цвет темнее и бледнее.
     * Возвращает 0xRRGGBB без альфы — альфу добавляет {@link #color}.
     */
    public static int fromId(String id, boolean secondary) {
        int hash = id.hashCode();
        float hue = Math.floorMod(hash, 360) / 360.0F;
        float saturation = secondary ? 0.38F : 0.55F;
        float brightness = secondary ? 0.34F : 0.56F;
        return java.awt.Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
    }

    /** Смесь двух цветов: t = доля второго. */
    public static int blend(int colorA, int colorB, float t) {
        int aR = (colorA >> 16) & 0xFF, aG = (colorA >> 8) & 0xFF, aB = colorA & 0xFF;
        int bR = (colorB >> 16) & 0xFF, bG = (colorB >> 8) & 0xFF, bB = colorB & 0xFF;
        int r = Math.round(aR + (bR - aR) * t);
        int g = Math.round(aG + (bG - aG) * t);
        int b = Math.round(aB + (bB - aB) * t);
        return (r << 16) | (g << 8) | b;
    }
}
