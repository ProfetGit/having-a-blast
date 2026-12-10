package io.github.profetgit.havingablast.mixin.common;

import com.mojang.brigadier.CommandDispatcher;
import io.github.profetgit.havingablast.repair.RepairCommand;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Registers /havingablast without a loader API (the same on every loader). */
@Mixin(Commands.class)
public abstract class CommandsMixin {
    //? if >=26.4 {
    /*// 26.4: Commands keeps no dispatcher; the vanilla commands are registered into the one being built
    @Inject(method = "registerVanillaCommands", at = @At("TAIL"))
    private static void havingablast$register(CommandDispatcher<CommandSourceStack> dispatcher, Commands.CommandSelection selection,
            CommandBuildContext context, CallbackInfo ci) {
        RepairCommand.register(dispatcher);
    }
    *///?} else {
    @Shadow
    @Final
    private CommandDispatcher<CommandSourceStack> dispatcher;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void havingablast$register(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
        RepairCommand.register(dispatcher);
    }
    //?}
}
