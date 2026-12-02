package com.skadiproject.outbreak;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.ResourceLocation;

/**
 * Описание вида зомби (S6.1): волна появления, атрибуты, вес спавна,
 * опциональная текстура. Виды загружаются из JSON
 * (data/outbreak/zombie_variants/*.json) reload-листенером — новый вид
 * добавляется описанием без изменения ядра.
 *
 * @param id            идентификатор (совпадает с именем файла, синхронизируется)
 * @param wave          волна, с которой вид попадает в пул спавна
 * @param maxHealth     здоровье (полусердца)
 * @param speed         скорость движения
 * @param attackDamage  урон (полусердца); 0 — оставить ванильный урон зомби
 * @param weight        вес в пуле спавна
 * @param texture       путь текстуры без assets/outbreak/ и без .png;
 *                      пусто — стандартная текстура заражённого зомби
 */
public record ZombieVariant(
        String id,
        int wave,
        double maxHealth,
        double speed,
        double attackDamage,
        int weight,
        String texture) {

    /**
     * Идентификатор как ResourceLocation (для синхронизации и текстур).
     */
    public ResourceLocation location() {
        return ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, id);
    }

    /**
     * Путь текстуры: assets/outbreak/<texture>.png; пусто — null.
     */
    public ResourceLocation textureLocation() {
        return texture == null || texture.isEmpty() ? null
                : ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, texture + ".png");
    }

    /**
     * Кодек JSON-описания. Поля атрибутов опциональны: незаданное
     * наследует ванильного зомби (20 HP, скорость 0.23, ванильный урон,
     * вес 10). Волна обязательна.
     */
    public static final Codec<ZombieVariant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, 999).fieldOf("wave").forGetter(ZombieVariant::wave),
            Codec.doubleRange(1.0, 1024.0).optionalFieldOf("maxHealth", 20.0).forGetter(ZombieVariant::maxHealth),
            Codec.doubleRange(0.05, 2.0).optionalFieldOf("speed", 0.23).forGetter(ZombieVariant::speed),
            Codec.doubleRange(0.0, 100.0).optionalFieldOf("attackDamage", 0.0).forGetter(ZombieVariant::attackDamage),
            Codec.intRange(1, 1000).optionalFieldOf("weight", 10).forGetter(ZombieVariant::weight),
            Codec.STRING.optionalFieldOf("texture", "").forGetter(ZombieVariant::texture))
            .apply(instance, (wave, maxHealth, speed, attackDamage, weight, texture) ->
                    new ZombieVariant(null, wave, maxHealth, speed, attackDamage, weight, texture)));
}
