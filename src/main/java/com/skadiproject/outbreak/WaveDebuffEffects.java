package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.skadiproject.outbreak.mixin.MobEffectInstanceAccessor;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.EffectCure;

/** Keeps wave debuffs and other sources in separate chains within the same vanilla effect. */
public final class WaveDebuffEffects {
    // NeoForge serializes this marker per instance, including hidden effects.
    private static final EffectCure WAVE = EffectCure.get("outbreak:wave_debuff");
    private static final Comparator<MobEffectInstance> PRIORITY = Comparator
            .comparingInt(MobEffectInstance::getAmplifier)
            .thenComparingInt(effect -> effect.isInfiniteDuration() ? Integer.MAX_VALUE : effect.getDuration())
            .reversed();

    private WaveDebuffEffects() {
    }

    static void mark(MobEffectInstance effect) {
        effect.getCures().add(WAVE);
    }

    private static boolean isWave(MobEffectInstance effect) {
        return effect.getCures().contains(WAVE);
    }

    /** Merge each source by vanilla rules, then order the combined chain by display priority. */
    public static boolean mergeSources(MobEffectInstance active, MobEffectInstance incoming) {
        boolean wave = isWave(incoming);
        if (hasOnlySource(active, wave) && hasOnlySource(incoming, wave)) {
            return false;
        }
        List<MobEffectInstance> combined = new ArrayList<>();
        for (boolean source : new boolean[] { false, true }) {
            MobEffectInstance existing = copySource(active, source);
            MobEffectInstance added = copySource(incoming, source);
            if (existing == null) {
                existing = added;
            } else if (added != null) {
                existing.update(added);
            }
            for (var effect = existing; effect != null; effect = hidden(effect)) {
                combined.add(effect);
            }
        }
        if (combined.isEmpty()) {
            return false;
        }
        combined.sort(PRIORITY);
        var access = (MobEffectInstanceAccessor) active;
        access.outbreak$copyDetails(combined.getFirst());
        access.outbreak$setHiddenEffect(link(combined.subList(1, combined.size())));
        return true;
    }

    private static boolean hasOnlySource(MobEffectInstance effect, boolean wave) {
        for (var node = effect; node != null; node = hidden(node)) {
            if (isWave(node) != wave) {
                return false;
            }
        }
        return true;
    }

    private static MobEffectInstance copySource(MobEffectInstance effect, boolean wave) {
        List<MobEffectInstance> copies = new ArrayList<>();
        for (var node = effect; node != null; node = hidden(node)) {
            if (isWave(node) == wave && !node.endsWithin(0)) {
                copies.add(new MobEffectInstance(node));
            }
        }
        return link(copies);
    }

    private static MobEffectInstance link(List<MobEffectInstance> nodes) {
        MobEffectInstance next = null;
        for (var node : nodes.reversed()) {
            ((MobEffectInstanceAccessor) node).outbreak$setHiddenEffect(next);
            next = node;
        }
        return next;
    }

    private static MobEffectInstance hidden(MobEffectInstance effect) {
        return ((MobEffectInstanceAccessor) effect).outbreak$getHiddenEffect();
    }

    public static MobEffectInstance firstUnexpired(MobEffectInstance effect) {
        while (effect != null && effect.endsWithin(0)) {
            effect = hidden(effect);
        }
        return effect;
    }

    static void remove(LivingEntity entity, MobEffectInstance active, InfectionData.DebuffEntry entry) {
        boolean legacy = !entry.sourceTagged() && hasOnlySource(active, false);
        var remaining = new ArrayList<MobEffectInstance>();
        boolean changed = false;
        for (var node = active; node != null; node = hidden(node)) {
            if (isWave(node) || (legacy && matchesLegacy(node, entry))) {
                changed = true;
            } else if (!node.endsWithin(0)) {
                remaining.add(new MobEffectInstance(node));
            }
        }
        if (changed) {
            if (remaining.isEmpty()) {
                entity.removeEffect(active.getEffect());
            } else {
                entity.forceAddEffect(link(remaining), null);
            }
        }
    }

    static void tagLegacy(MobEffectInstance active, InfectionData.DebuffEntry entry) {
        if (!entry.sourceTagged()) {
            for (var node = active; node != null; node = hidden(node)) {
                if (matchesLegacy(node, entry)) {
                    mark(node);
                }
            }
        }
    }

    private static boolean matchesLegacy(MobEffectInstance effect, InfectionData.DebuffEntry entry) {
        return effect.getAmplifier() == entry.amplifier() && (entry.isPermanent()
                ? effect.isInfiniteDuration()
                : !effect.isInfiniteDuration() && effect.getDuration() <= entry.durationTicks());
    }
}
