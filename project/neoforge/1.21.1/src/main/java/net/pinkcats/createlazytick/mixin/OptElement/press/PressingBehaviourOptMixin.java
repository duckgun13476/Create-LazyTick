package net.pinkcats.createlazytick.mixin.OptElement.press;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour;
import com.simibubi.create.content.kinetics.press.PressingBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Caches pos.below() and pos.below(2) inside PressingBehaviour.tick() to eliminate
 * repeated BlockPos allocations during periodic world-item scans and activations.
 */
@Mixin(value = PressingBehaviour.class, remap = false)
public abstract class PressingBehaviourOptMixin extends BeltProcessingBehaviour {

    @Unique
    private BlockPos clt$cachedOrigin;

    @Unique
    private BlockPos clt$cachedBelowOne;

    @Unique
    private BlockPos clt$cachedBelowTwo;

    protected PressingBehaviourOptMixin(SmartBlockEntity be) {
        super(be);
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
        if (ServerConfig.getEnableLazyTick() && distance == 2 && pos == this.getPos()) {
            if (this.clt$cachedOrigin != pos) {
                this.clt$cachedOrigin = pos;
                this.clt$cachedBelowOne = null;
                this.clt$cachedBelowTwo = null;
            }
            BlockPos cached = this.clt$cachedBelowTwo;
            if (cached == null) {
                cached = original.call(pos, 2);
                this.clt$cachedBelowTwo = cached;
            }
            return cached;
        }
        return original.call(pos, distance);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos;below()Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos clt$cacheBelowOne(BlockPos pos, Operation<BlockPos> original) {
        if (ServerConfig.getEnableLazyTick() && pos == this.getPos()) {
            if (this.clt$cachedOrigin != pos) {
                this.clt$cachedOrigin = pos;
                this.clt$cachedBelowOne = null;
                this.clt$cachedBelowTwo = null;
            }
            BlockPos cached = this.clt$cachedBelowOne;
            if (cached == null) {
                cached = original.call(pos);
                this.clt$cachedBelowOne = cached;
            }
            return cached;
        }
        return original.call(pos);
    }
}
