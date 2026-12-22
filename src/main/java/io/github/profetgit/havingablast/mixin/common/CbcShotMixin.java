package io.github.profetgit.havingablast.mixin.common;

import io.github.profetgit.havingablast.repair.Repair;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create Big Cannons: a shot punches blocks out of a wall by itself before (or without) exploding. Its explosions go
 * through vanilla's Explosion and are recorded there; this records the holes and cracks of the hit itself.
 */
@Pseudo
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile", remap = false)
public abstract class CbcShotMixin {
    @Unique
    private Object havingablast$shot;

    @Inject(method = "calculateBlockPenetration", at = @At("HEAD"), require = 0, remap = false)
    private void havingablast$hit(CallbackInfoReturnable<Object> cir) {
        havingablast$shot = Repair.beginShot((Entity) (Object) this);
    }

    @Inject(method = "calculateBlockPenetration", at = @At("RETURN"), require = 0, remap = false)
    private void havingablast$hitEnd(CallbackInfoReturnable<Object> cir) {
        Repair.endAftershock(havingablast$shot);
        havingablast$shot = null;
    }
}
