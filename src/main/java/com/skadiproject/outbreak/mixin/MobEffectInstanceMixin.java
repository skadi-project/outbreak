package com.skadiproject.outbreak.mixin;

import com.skadiproject.outbreak.WaveDebuffEffects;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MobEffectInstance.class)
abstract class MobEffectInstanceMixin {
    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void outbreak$keepIndependentSources(MobEffectInstance incoming, CallbackInfoReturnable<Boolean> callback) {
        var active = (MobEffectInstance) (Object) this;
        if (active.getEffect().equals(incoming.getEffect()) && WaveDebuffEffects.mergeSources(active, incoming)) {
            callback.setReturnValue(true);
        }
    }

    @Inject(method = "tickDownDuration", at = @At("RETURN"))
    private void outbreak$skipExpiredFallbacks(CallbackInfoReturnable<Integer> callback) {
        if (callback.getReturnValueI() == 0) {
            // An independent effect can outlast entries hidden behind the wave effect.
            var access = (MobEffectInstanceAccessor) this;
            var next = access.outbreak$getHiddenEffect();
            if (next != null && next.endsWithin(0)) {
                access.outbreak$setHiddenEffect(WaveDebuffEffects.firstUnexpired(next));
            }
        }
    }
}
