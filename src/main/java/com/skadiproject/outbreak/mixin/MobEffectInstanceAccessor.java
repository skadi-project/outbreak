package com.skadiproject.outbreak.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MobEffectInstance.class)
public interface MobEffectInstanceAccessor {
    @Accessor("hiddenEffect")
    MobEffectInstance outbreak$getHiddenEffect();

    @Accessor("hiddenEffect")
    void outbreak$setHiddenEffect(MobEffectInstance hidden);

    @Invoker("setDetailsFrom")
    void outbreak$copyDetails(MobEffectInstance source);
}
