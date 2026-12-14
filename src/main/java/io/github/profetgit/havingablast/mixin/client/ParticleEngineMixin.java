package io.github.profetgit.havingablast.mixin.client;

import io.github.profetgit.havingablast.client.Anticipation;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Unique
    private boolean havingablast$moved;

    @Shadow
    public abstract Particle createParticle(ParticleOptions options, double x, double y, double z, double xd, double yd, double zd);

    /** A particle aimed at a lit TNT block goes to the same spot on the swollen block as drawn (Anticipation.onDrawn). */
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void havingablast$onDrawnTnt(ParticleOptions options, double x, double y, double z, double xd, double yd, double zd, CallbackInfoReturnable<Particle> cir) {
        if (havingablast$moved) return;
        double[] p = Anticipation.onDrawn(x, y, z);
        if (p == null) return;
        havingablast$moved = true;
        try {
            cir.setReturnValue(createParticle(options, p[0], p[1], p[2], xd, yd, zd));
        } finally {
            havingablast$moved = false;
        }
    }

    @Inject(method = "createParticle", at = @At("RETURN"))
    private void havingablast$trace(ParticleOptions options, double x, double y, double z, double xd, double yd, double zd, CallbackInfoReturnable<Particle> cir) {
        Anticipation.traced = cir.getReturnValue();
    }
}
