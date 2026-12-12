package com.skadiproject.outbreak.mixin.client;

import com.skadiproject.outbreak.EventClientState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
abstract class BloodMoonSkyMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void outbreak$tintSkyAfterWeather(Vec3 position, float partialTick,
            CallbackInfoReturnable<Vec3> callback) {
        var level = (ClientLevel) (Object) this;
        if (!EventClientState.bloodMoon || level.dimension() != Level.OVERWORLD) return;

        callback.setReturnValue(EventClientState.tintBloodMoonSky(callback.getReturnValue(), level.getDayTime()));
    }
}
