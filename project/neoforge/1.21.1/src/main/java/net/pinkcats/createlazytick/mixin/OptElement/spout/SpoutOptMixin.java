package net.pinkcats.createlazytick.mixin.OptElement.spout;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.api.behaviour.spouting.BlockSpoutingBehaviour;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.CreateLazyTick;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Optimizes SpoutBlockEntity.tick():
 * 1. Caches worldPosition.below(2) to eliminate per-tick BlockPos allocation.
 * 2. Caches the last confirmed non-spoutable BlockState (exact reference equality) for
 *    stateless blocks, belts, and depots to skip repeated BlockSpoutingBehaviour registry lookups.
 */
@Mixin(value = SpoutBlockEntity.class, remap = false)
public abstract class SpoutOptMixin extends SmartBlockEntity {

    @Unique
    private BlockPos clt$belowTwoPos;

    @Unique
    private BlockState clt$lastNoSpoutState;

    protected SpoutOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos;below(I)Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos clt$cacheBelowTwo(BlockPos pos, int distance, Operation<BlockPos> original) {
        if (ServerConfig.getEnableLazyTick() && distance == 2 && pos == this.worldPosition) {
            BlockPos cached = this.clt$belowTwoPos;
            if (cached == null) {
                cached = original.call(pos, 2);
                this.clt$belowTwoPos = cached;
            }
            return cached;
        }
        return original.call(pos, distance);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/api/behaviour/spouting/BlockSpoutingBehaviour;get(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lcom/simibubi/create/api/behaviour/spouting/BlockSpoutingBehaviour;"
            ),
            remap = false
    )
    private BlockSpoutingBehaviour clt$cacheNoSpoutState(
            Level level,
            BlockPos pos,
            Operation<BlockSpoutingBehaviour> original
    ) {
        if (ServerConfig.getEnableLazyTick() && !CreateLazyTick.IsServerReload) {
            BlockState state = level.getBlockState(pos);
            if (state == this.clt$lastNoSpoutState) {
                return null;
            }
            BlockSpoutingBehaviour result = original.call(level, pos);
            if (result == null && !state.hasBlockEntity()) {
                this.clt$lastNoSpoutState = state;
            } else {
                this.clt$lastNoSpoutState = null;
            }
            return result;
        }
        this.clt$lastNoSpoutState = null;
        return original.call(level, pos);
    }
}
