package com.skadiproject.outbreak;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

/**
 * S27.2: какие дебаффы мода могут добить игрока до смерти.
 *
 * <p>Яд ({@code POISON}) не тикает при здоровье ≤ 1.0 и убить не может
 * ({@code net/minecraft/world/effect/PoisonMobEffect.java}). «Кровотечение»
 * ({@code WITHER}) такого порога не имеет
 * ({@code net/minecraft/world/effect/WitherMobEffect.java}) — единственный
 * дебафф мода, который способен снять последний HP.
 */
public final class HealthHazard {

    private HealthHazard() {
    }

    /** Может ли эффект сам довести игрока до смерти. */
    public static boolean isFatalDebuff(MobEffect effect) {
        return effect == MobEffects.WITHER.value();
    }
}
