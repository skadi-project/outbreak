package com.skadiproject.outbreak;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * S11.1: звуковые события мода (PLAN.md раздел 12: «отдельные звуковые
 * события для сирены волны, сердцебиения, видов зомби и боссов»).
 *
 * <p>Первая версия — ванильные звуки с изменённым тоном (sounds.json
 * ссылается на ванильные .ogg с модификаторами pitch/volume); замена
 * собственными .ogg — позже (файлы — внешний ресурс). Все вызовы звука
 * мода идут через {@link #play} — путь и настройки централизованы,
 * ссылка на событие в sounds.json настраивается без правки кода.
 */
public final class OutbreakSounds {

    private OutbreakSounds() {
    }

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, Outbreak.MODID);

    // ------------------------------------------------------------------
    // События (id = outbreak:<name>, звучание задаёт sounds.json)
    // ------------------------------------------------------------------

    /** Сирена начала волны (крупная надпись + звук). */
    public static final DeferredHolder<SoundEvent, SoundEvent> WAVE_SIREN =
            register("wave_siren");
    /** Сердцебиение заражения (громче и чаще с каждой стадией). */
    public static final DeferredHolder<SoundEvent, SoundEvent> HEARTBEAT =
            register("heartbeat");
    /** Крик Криуна: зовёт зомби в радиусе 40 (S6.3). */
    public static final DeferredHolder<SoundEvent, SoundEvent> SCREAMER_SHOUT =
            register("screamer_shout");
    /** Общий голос заражённого зомби (агрессия, выход толпы). */
    public static final DeferredHolder<SoundEvent, SoundEvent> INFECTED_GROWL =
            register("infected_growl");
    /** Появление босса (в дополнение к боссбару). */
    public static final DeferredHolder<SoundEvent, SoundEvent> BOSS_APPEAR =
            register("boss_appear");
    /** Кровавая луна: тревожный звон ночи. */
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOOD_MOON_BELL =
            register("blood_moon_bell");
    /** Голубая луна: спокойный колокольчик. */
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUE_MOON_CHIME =
            register("blue_moon_chime");
    /** Орда: рог сбора. */
    public static final DeferredHolder<SoundEvent, SoundEvent> HORDE_HORN =
            register("horde_horn");
    /** Рейд на деревню. */
    public static final DeferredHolder<SoundEvent, SoundEvent> VILLAGE_RAID =
            register("village_raid");
    /** Отказ (мёртвый портал Энда и т. п.). */
    public static final DeferredHolder<SoundEvent, SoundEvent> DENIED =
            register("denied");
    /** Открытие ящика с припасами: зомби почуют добычу. */
    public static final DeferredHolder<SoundEvent, SoundEvent> CRATE_ALERT =
            register("crate_alert");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name,
                () -> SoundEvent.createVariableRangeEvent(
                        ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, name)));
    }

    // ------------------------------------------------------------------
    // Единая точка проигрывания (сервер -> клиенты)
    // ------------------------------------------------------------------

    /**
     * Ванильное событие-источник для прямого пакета: модовые SoundEvent
     * в Holder.direct до клиента доходят, но клиентский SoundManager
     * резолвит их только если запись sounds.json успела прогрузиться;
     * прямой Holder.Reference ванильного события работает всегда
     * (проверено: WaveStartAnnouncer звучит, модовые direct — нет).
     * Когда появятся собственные .ogg — события из sounds.json станут
     * основными, vanilla-пары останутся фолбэком.
     */
    public static Holder<SoundEvent> vanillaFor(
            DeferredHolder<SoundEvent, SoundEvent> modEvent) {
        String id = modEvent.getId().getPath();
        Holder.Reference<SoundEvent> ref = switch (id) {
            case "wave_siren" -> SoundEvents.RAID_HORN;
            case "heartbeat" -> null;
            case "screamer_shout" -> SoundEvents.NOTE_BLOCK_IMITATE_ZOMBIE;
            case "infected_growl" -> null;
            case "boss_appear" -> SoundEvents.RAID_HORN;
            case "blood_moon_bell" -> null;
            case "blue_moon_chime" -> SoundEvents.NOTE_BLOCK_BELL;
            case "horde_horn" -> SoundEvents.RAID_HORN;
            case "village_raid" -> SoundEvents.RAID_HORN;
            case "denied" -> null;
            case "crate_alert" -> null;
            default -> null;
        };
        // События без Holder.Reference (SoundEvent без Holder) оборачиваем
        // в Holder.direct — на проводе это то же значение
        SoundEvent plain = switch (id) {
            case "heartbeat" -> SoundEvents.WARDEN_HEARTBEAT;
            case "screamer_shout" -> SoundEvents.WITCH_THROW;
            case "infected_growl" -> SoundEvents.ZOMBIE_AMBIENT;
            case "blood_moon_bell" -> SoundEvents.BELL_BLOCK;
            case "denied" -> SoundEvents.VILLAGER_NO;
            case "crate_alert" -> SoundEvents.BELL_BLOCK;
            default -> SoundEvents.BELL_BLOCK;
        };
        Holder<SoundEvent> result = ref != null ? ref : Holder.direct(plain);
        return result;
    }

    /**
     * Проиграть событие мода для всех игроков в радиусе слышимости.
     * Громкость 64 — как у ванильного рога рейда (слышно издалека).
     */
    public static void play(DeferredHolder<SoundEvent, SoundEvent> sound, Level level,
            Entity source, SoundSource category, float volume, float pitch) {
        if (level.isClientSide()) return;
        level.playSound(null, source.blockPosition(), sound.value(), category, volume, pitch);
    }

    /**
     * Проиграть событие мода в точке.
     */
    public static void play(DeferredHolder<SoundEvent, SoundEvent> sound, Level level,
            net.minecraft.core.BlockPos pos, SoundSource category, float volume, float pitch) {
        if (level.isClientSide()) return;
        level.playSound(null, pos, sound.value(), category, volume, pitch);
    }

    /**
     * Проиграть событие мода игроку напрямую (громко, вне зависимости от
     * дистанции): прямой пакет с ванильным Holder.Reference — надёжный
     * путь, проверенный WaveStartAnnouncer.
     */
    public static void playForPlayer(DeferredHolder<SoundEvent, SoundEvent> sound,
            net.minecraft.server.level.ServerPlayer player, SoundSource category,
            float volume, float pitch) {
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                vanillaFor(sound), category,
                player.getX(), player.getY(), player.getZ(),
                volume, pitch, player.serverLevel().random.nextLong()));
    }
}
