package io.github.profetgit.havingablast.mixin.client;

import io.github.profetgit.havingablast.client.BlastClient;
import io.github.profetgit.havingablast.client.TntMotion;
import net.minecraft.world.entity.item.PrimedTnt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The client counts the fuse down itself and removed the TNT up to two ticks before the server's explosion arrived,
 * leaving dead frames before the bang. With the visuals on, the client keeps it (fully swollen) until the server
 * removes it, with a timeout in case it never does. It also remembers its last moves and landing for the cartoon fuse.
 */
@Mixin(PrimedTnt.class)
public abstract class PrimedTntMixin implements TntMotion {
    @Unique
    private float havingablast$vy, havingablast$dyPrev, havingablast$dyNow, havingablast$impact;
    @Unique
    private int havingablast$landTick = Integer.MIN_VALUE / 2;
    @Unique
    private float havingablast$bang = Float.NaN, havingablast$bangPrev = Float.NaN, havingablast$seen = Float.NaN, havingablast$blockedAt = -100;
    @Unique
    private boolean havingablast$wasGround;

    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/PrimedTnt;discard()V"))
    private void havingablast$holdUntilServer(PrimedTnt tnt) {
        if (tnt.level().isClientSide() && BlastClient.visuals() && tnt.getFuse() > -20) return;
        tnt.discard();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void havingablast$beforeTick(CallbackInfo ci) {
        PrimedTnt tnt = (PrimedTnt) (Object) this;
        havingablast$wasGround = tnt.onGround();
        havingablast$vy = (float) tnt.getDeltaMovement().y;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void havingablast$afterTick(CallbackInfo ci) {
        PrimedTnt tnt = (PrimedTnt) (Object) this;
        if (!tnt.level().isClientSide()) return;
        havingablast$dyPrev = havingablast$dyNow;
        havingablast$dyNow = (float) (tnt.getY() - tnt.yo);
        // only a real landing: vanilla's tiny bounce right after it would restart the wobble
        float impact = Math.max(0, 0.04f - havingablast$vy);
        if (tnt.onGround() && !havingablast$wasGround && impact > 0.1f) {
            havingablast$landTick = tnt.tickCount;
            havingablast$impact = impact;
        }
        float bang = tnt.tickCount + tnt.getFuse();
        if (Float.isNaN(havingablast$bang) || Math.abs(bang - havingablast$bang) > 5) {
            havingablast$bang = havingablast$bangPrev = bang;
        } else {
            havingablast$bangPrev = havingablast$bang;
            float err = bang - havingablast$bang;
            havingablast$bang += err * (0.12f + 0.2f * Math.min(1, Math.abs(err) / 2));
        }
    }

    @Override
    public float havingablast$blockedAt(boolean blocked, float age) {
        if (blocked) havingablast$blockedAt = age;
        return havingablast$blockedAt;
    }

    @Override
    public float havingablast$seen(float age) {
        if (Float.isNaN(havingablast$seen)) havingablast$seen = age < 4 ? age : 0;
        return havingablast$seen;
    }

    @Override
    public float havingablast$bang(float partial) {
        return havingablast$bangPrev + (havingablast$bang - havingablast$bangPrev) * partial;
    }

    @Override
    public float havingablast$dyPrev() {
        return havingablast$dyPrev;
    }

    @Override
    public int havingablast$landTick() {
        return havingablast$landTick;
    }

    @Override
    public float havingablast$impact() {
        return havingablast$impact;
    }
}
