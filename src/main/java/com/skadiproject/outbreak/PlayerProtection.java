package com.skadiproject.outbreak;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * S27.2: единая проверка «может ли мод повредить этому игроку» и собственные
 * типы урона мода.
 *
 * <p>Игрок в Творческом режиме и Наблюдателе неуязвим для урона мода:
 * заражения, боссов, событий и умений ({@code PLAN.md} 1.2.1, раздел 2).
 * Команда {@code /kill} и пустота по-прежнему убивают — это ванильное
 * поведение, его не трогаем.
 *
 * <p>Заражение наносит урон собственным типом {@code outbreak:infection}
 * вместо {@code minecraft:generic_kill}: он обходит броню (тег
 * {@code bypasses_armor}), но не обходит неуязвимость (не входит в
 * {@code bypasses_invulnerability}). Имена типов заданы данными:
 * {@code data/outbreak/damage_type/*.json}.
 */
public final class PlayerProtection {

    /** Тип урона заражения (PLAN.md 2.2). */
    public static final ResourceKey<DamageType> INFECTION_DAMAGE = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "infection"));

    private PlayerProtection() {
    }

    /**
     * Может ли мод нанести этому игроку смертельный урон или смертельный
     * дебафф. Творческий и Наблюдатель — нет; Выживание и Приключение — да
     * ({@code PLAN.md} 2.1, 2.5).
     */
    public static boolean canModHurt(Player player) {
        return player != null && !player.isCreative() && !player.isSpectator();
    }

    /**
     * Источник урона заражения для уровня игрока. Отдельный метод — чтобы
     * тесты могли проверить тип без нанесения урона.
     */
    public static DamageSource infectionSource(Level level) {
        return level.damageSources().source(INFECTION_DAMAGE);
    }

    /**
     * Является ли источник урона уроном заражения мода (для выбора
     * зомби-двойника при смерти, {@code PlayerInfectionHandler.onLivingDeath}).
     */
    public static boolean isInfectionDamage(DamageSource source) {
        return source.is(INFECTION_DAMAGE);
    }

    /**
     * Сообщение игроку, которому мод не смог нанести смертельный урон:
     * выводится один раз на завершение заражения, без спама.
     */
    public static void sendProtectedMessage(ServerPlayer player) {
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "§7[Outbreak]§r Заражение дошло до последней стадии, но режим игры защищает вас"
                        + " (Творческий/Наблюдатель). Смерть возможна только в Выживании."));
    }
}
