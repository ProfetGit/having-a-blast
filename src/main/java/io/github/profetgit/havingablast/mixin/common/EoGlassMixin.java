package io.github.profetgit.havingablast.mixin.common;

import io.github.profetgit.havingablast.repair.Repair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Explosion Overhaul shatters glass far around a blast, a few ticks later: it comes back with that blast. */
@Pseudo
@Mixin(targets = "com.vinlanx.explosionoverhaul.GlassBreakingEffects$DelayedGlassEffect", remap = false)
public abstract class EoGlassMixin {
    @Unique
    private Object havingablast$later;
    @Unique
    private Object havingablast$open;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0, remap = false)
    private void havingablast$asked(CallbackInfo ci) {
        havingablast$later = Repair.later();
    }

    @Inject(method = "tick", at = @At("HEAD"), require = 0, remap = false)
    private void havingablast$tick(CallbackInfoReturnable<Boolean> cir) {
        havingablast$open = Repair.beginLater(havingablast$later);
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0, remap = false)
    private void havingablast$tickEnd(CallbackInfoReturnable<Boolean> cir) {
        Repair.endAftershock(havingablast$open);
        havingablast$open = null;
    }
}
