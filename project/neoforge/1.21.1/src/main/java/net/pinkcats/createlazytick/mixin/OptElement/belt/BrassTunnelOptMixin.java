package net.pinkcats.createlazytick.mixin.OptElement.belt;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.logistics.tunnel.BeltTunnelBlockEntity;
import com.simibubi.create.content.logistics.tunnel.BrassTunnelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Optimizes BrassTunnelBlockEntity.tick():
 * 1. Caches worldPosition.below() to avoid per-tick BlockPos allocations.
 * 2. When the tunnel is completely idle (no distribution in progress, no item waiting,
 *    no synced output active), skips the BeltHelper.getSegmentBE() chunk+BE lookup
 *    by returning null into Create's existing early-return branch.
 */
@Mixin(value = BrassTunnelBlockEntity.class, remap = false)
public abstract class BrassTunnelOptMixin extends BeltTunnelBlockEntity {

    @Shadow(remap = false)
    ItemStack stackToDistribute;

    @Shadow(remap = false)
    float distributionProgress;

    @Shadow(remap = false)
    private boolean syncedOutputActive;

    @Unique
    private BlockPos clt$belowPos;

    protected BrassTunnelOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos clt$cachedBelow(BlockPos pos, Operation<BlockPos> original) {
        if (ServerConfig.getEnableLazyTick() && pos == this.worldPosition) {
            BlockPos cached = this.clt$belowPos;
            if (cached == null) {
                cached = original.call(pos);
                this.clt$belowPos = cached;
            }
            return cached;
        }
        return original.call(pos);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/belt/BeltHelper;getSegmentBE(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Lcom/simibubi/create/content/kinetics/belt/BeltBlockEntity;"
            ),
            remap = false
    )
    private BeltBlockEntity clt$skipIdleBeltLookup(
            LevelAccessor world,
            BlockPos pos,
            Operation<BeltBlockEntity> original
    ) {
        if (ServerConfig.getEnableLazyTick()
                && this.distributionProgress <= 0f
                && this.stackToDistribute.isEmpty()
                && !this.syncedOutputActive) {
            return null;
        }
        return original.call(world, pos);
    }
}
