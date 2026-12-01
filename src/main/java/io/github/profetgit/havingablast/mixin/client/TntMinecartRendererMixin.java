package io.github.profetgit.havingablast.mixin.client;

import io.github.profetgit.havingablast.client.Anticipation;
import net.minecraft.client.renderer.entity.TntMinecartRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The white overlay shared by TNT and TNT minecarts: a posed TNT's glow swells smoothly instead of blinking. */
@Mixin(TntMinecartRenderer.class)
public abstract class TntMinecartRendererMixin {
    //? if >=1.21.9 {
    @ModifyArg(method = "submitWhiteSolidBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/OverlayTexture;u(F)I"))
    //?} else {
    /*@ModifyArg(method = "renderWhiteSolidBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/OverlayTexture;u(F)I"))
    *///?}
    private static float havingablast$glow(float white) {
        return Anticipation.whiteness(white);
    }
}
