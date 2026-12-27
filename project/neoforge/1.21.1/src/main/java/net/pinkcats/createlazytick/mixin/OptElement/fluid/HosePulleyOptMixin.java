package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.hosePulley.HosePulleyBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Caches BlockPos.below(int) lookups across HosePulleyBlockEntity.tick() and lazyTick(),
 * and skips client-only invalidateRenderBoundingBox() calls on dedicated servers.
 */
@Mixin(value = HosePulleyBlockEntity.class, remap = false)
public abstract class HosePulleyOptMixin extends KineticBlockEntity {

    @Unique
    private int clt$cachedBelowDist = Integer.MIN_VALUE;

    @Unique
    private BlockPos clt$cachedBelowPos;

    protected HosePulleyOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(
            method = {"tick", "lazyTick"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos;below(I)Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos clt$cachedBelowPos(BlockPos pos, int dist, Operation<BlockPos> original) {
        if (ServerConfig.getEnableLazyTick() && pos == this.worldPosition) {
            if (dist == this.clt$cachedBelowDist && this.clt$cachedBelowPos != null) {
                return this.clt$cachedBelowPos;
            }
            BlockPos fresh = original.call(pos, dist);
            this.clt$cachedBelowDist = dist;
            this.clt$cachedBelowPos = fresh;
            return fresh;
        }
        return original.call(pos, dist);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/fluids/hosePulley/HosePulleyBlockEntity;invalidateRenderBoundingBox()V"
            ),
            remap = false
    )
    private void clt$skipServerInvalidateRenderBB(HosePulleyBlockEntity self, Operation<Void> original) {
        if (ServerConfig.getEnableLazyTick() && this.level != null && !this.level.isClientSide && !this.isVirtual()) {
            return;
        }
        original.call(self);
    }
}
