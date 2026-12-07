package com.skadiproject.outbreak;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

/**
 * S23.1: содержимое яйца призыва — компонент данных {@code zombie_spawn}.
 *
 * <p>Хранит либо вид зомби (идентификатор из {@code data/outbreak/zombie_variants/},
 * {@link ZombieVariants#BASE_ID} означает базового зомби — оба поля пусты),
 * либо носителя (значение {@code origin} из {@link MobOrigins}, ванильный
 * идентификатор). Поля взаимоисключающие; оба пусты — базовый зомби.
 *
 * <p>Кодек и сетевой кодек обязательны: компонент сохраняется на стеке
 * и передаётся клиенту (название яйца строится на клиенте).
 */
public record ZombieSpawn(Optional<String> variant, Optional<String> origin) {

    public static final ZombieSpawn BASE = new ZombieSpawn(Optional.empty(), Optional.empty());

    public static final Codec<ZombieSpawn> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("variant").forGetter(ZombieSpawn::variant),
            Codec.STRING.optionalFieldOf("origin").forGetter(ZombieSpawn::origin)
    ).apply(instance, ZombieSpawn::new));

    public static final StreamCodec<ByteBuf, ZombieSpawn> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), ZombieSpawn::variant,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), ZombieSpawn::origin,
            ZombieSpawn::new);

    /** Яйцо вида (обычного или босса). */
    public static ZombieSpawn forVariant(String variantId) {
        return new ZombieSpawn(Optional.of(variantId), Optional.empty());
    }

    /** Яйцо носителя (ванильный идентификатор оригинала). */
    public static ZombieSpawn forOrigin(String originId) {
        return new ZombieSpawn(Optional.empty(), Optional.of(originId));
    }
}
