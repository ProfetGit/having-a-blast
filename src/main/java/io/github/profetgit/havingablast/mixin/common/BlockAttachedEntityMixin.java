package io.github.profetgit.havingablast.mixin.common;

//? if >=1.21.2 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.havingablast.repair.Decor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Marks the periodic "lost its wall" drop, so a frame whose wall an aftershock took joins that repair.
// Optional and above default priority: Sodium Dynamic Lights 1.20.1 replaces HangingEntity.tick outright, and a
// required wrap (or one at equal priority) on a method another mixin replaced crashed the game at startup.
@Mixin(value = BlockAttachedEntity.class, priority = 1100)
public abstract class BlockAttachedEntityMixin {
    @WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/BlockAttachedEntity;dropItem(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;)V"))
    private void havingablast$lostWall(BlockAttachedEntity self, ServerLevel level, Entity breaker, Operation<Void> original) {
        int[] depth = Decor.TICK.get();
        depth[0]++;
        try {
            original.call(self, level, breaker);
        } finally {
            depth[0]--;
        }
    }
}
//?} else if >=1.21 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.havingablast.repair.Decor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Marks the periodic "lost its wall" drop, so a frame whose wall an aftershock took joins that repair.
// Optional and above default priority: Sodium Dynamic Lights 1.20.1 replaces HangingEntity.tick outright, and a
// required wrap (or one at equal priority) on a method another mixin replaced crashed the game at startup.
@Mixin(value = BlockAttachedEntity.class, priority = 1100)
public abstract class BlockAttachedEntityMixin {
    @WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/BlockAttachedEntity;dropItem(Lnet/minecraft/world/entity/Entity;)V"))
    private void havingablast$lostWall(BlockAttachedEntity self, Entity breaker, Operation<Void> original) {
        int[] depth = Decor.TICK.get();
        depth[0]++;
        try {
            original.call(self, breaker);
        } finally {
            depth[0]--;
        }
    }
}
*///?} else {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.profetgit.havingablast.repair.Decor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.HangingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Marks the periodic "lost its wall" drop, so a frame whose wall an aftershock took joins that repair.
// Optional and above default priority: Sodium Dynamic Lights 1.20.1 replaces HangingEntity.tick outright, and a
// required wrap (or one at equal priority) on a method another mixin replaced crashed the game at startup.
@Mixin(value = HangingEntity.class, priority = 1100)
public abstract class BlockAttachedEntityMixin {
    @WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/decoration/HangingEntity;dropItem(Lnet/minecraft/world/entity/Entity;)V"))
    private void havingablast$lostWall(HangingEntity self, Entity breaker, Operation<Void> original) {
        int[] depth = Decor.TICK.get();
        depth[0]++;
        try {
            original.call(self, breaker);
        } finally {
            depth[0]--;
        }
    }
}
*///?}
