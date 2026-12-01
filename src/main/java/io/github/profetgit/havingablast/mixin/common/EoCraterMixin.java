package io.github.profetgit.havingablast.mixin.common;

import io.github.profetgit.havingablast.repair.Repair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Explosion Overhaul (com.vinlanx) empties the blast's block list and breaks its own crater over the following ticks,
 * partly straight into chunk sections. Each batch is recorded for the blast that asked for it. Nothing happens
 * without that mod; a version of it without these methods just goes unrepaired.
 */
@Pseudo
@Mixin(targets = "com.vinlanx.explosionoverhaul.AsyncCraterManager$Job", remap = false)
public abstract class EoCraterMixin {
    @Unique
    private Object havingablast$later;
    @Unique
    private Object havingablast$open;

    @Inject(method = "<init>", at = @At("RETURN"), require = 0, remap = false)
    private void havingablast$asked(CallbackInfo ci) {
        havingablast$later = Repair.later();
    }

    @Inject(method = "applyBatch", at = @At("HEAD"), require = 0, remap = false)
    private void havingablast$batch(CallbackInfo ci) {
        havingablast$open = Repair.beginLater(havingablast$later);
    }

    @Inject(method = "applyBatch", at = @At("RETURN"), require = 0, remap = false)
    private void havingablast$batchEnd(CallbackInfo ci) {
        Repair.endAftershock(havingablast$open);
        havingablast$open = null;
    }
}
