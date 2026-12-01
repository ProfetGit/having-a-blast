package io.github.profetgit.havingablast.mixin.common;

import io.github.profetgit.havingablast.repair.Repair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Explosion Overhaul adds nearby TNT to a blast's power and deletes it: used up, so the repair doesn't hand it back. */
@Pseudo
@Mixin(targets = "com.vinlanx.explosionoverhaul.ExplosionClusterHandler", remap = false)
public abstract class EoClusterMixin {
    @Inject(method = "calculateClusteredPower", at = @At("HEAD"), require = 0, remap = false)
    private static void havingablast$cluster(CallbackInfoReturnable<Float> cir) {
        Repair.consuming(true);
    }

    @Inject(method = "calculateClusteredPower", at = @At("RETURN"), require = 0, remap = false)
    private static void havingablast$clusterEnd(CallbackInfoReturnable<Float> cir) {
        Repair.consuming(false);
    }
}
