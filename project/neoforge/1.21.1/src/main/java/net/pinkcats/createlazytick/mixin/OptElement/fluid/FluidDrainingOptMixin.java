package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.transfer.FluidDrainingBehaviour;
import com.simibubi.create.content.fluids.transfer.FluidManipulationBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.helper.DequeBackedList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Optimizes FluidDrainingBehaviour (used by Hose Pulleys in water/lava pools):
 * 1. Replaces validationFrontier ArrayList with DequeBackedList (O(1) remove(0)).
 * 2. Throttles redundant per-tick checkValid() scans when the pool is already confirmed
 *    infinite and valid (10x reduction), resetting immediately on pullNext/rebuildContext/reset.
 * 3. Stretches long revalidation interval on confirmed infinite pools so oceans/lava lakes
 *    do not repeatedly execute full BFS scans every ~8 seconds.
 */
@Mixin(value = FluidDrainingBehaviour.class, remap = false)
public abstract class FluidDrainingOptMixin extends FluidManipulationBehaviour {

    @Shadow(remap = false)
    List<FluidManipulationBehaviour.BlockPosEntry> validationFrontier;

    @Shadow(remap = false)
    boolean isValid;

    @Unique
    private int clt$validCheckTick = 10;

    @Unique
    private static final int CLT$INFINITE_VALID_CHECK_INTERVAL = 10;

    @Unique
    private static final int CLT$INFINITE_REVALIDATE_MIN_TICKS = 600;

    protected FluidDrainingOptMixin(SmartBlockEntity be) {
        super(be);
    }

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void clt$useDequeValidationFrontier(SmartBlockEntity be, CallbackInfo ci) {
        this.validationFrontier = new DequeBackedList<>();
    }

    @Inject(method = "reset", at = @At("HEAD"), remap = false)
    private void clt$resetValidCheckOnReset(CallbackInfo ci) {
        this.clt$validCheckTick = CLT$INFINITE_VALID_CHECK_INTERVAL;
    }

    @Inject(method = "rebuildContext", at = @At("HEAD"), remap = false)
    private void clt$resetValidCheckOnRebuild(BlockPos root, CallbackInfo ci) {
        this.clt$validCheckTick = CLT$INFINITE_VALID_CHECK_INTERVAL;
    }

    @Inject(method = "pullNext", at = @At("HEAD"), remap = false)
    private void clt$resetValidCheckOnPull(BlockPos root, boolean simulate, CallbackInfoReturnable<Boolean> cir) {
        if (!simulate) {
            this.clt$validCheckTick = CLT$INFINITE_VALID_CHECK_INTERVAL;
        }
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/fluids/transfer/FluidDrainingBehaviour;checkValid(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"
            ),
            remap = false
    )
    private boolean clt$throttleInfiniteCheckValid(
            FluidDrainingBehaviour self,
            Level world,
            BlockPos root,
            Operation<Boolean> original
    ) {
        if (ServerConfig.getEnableLazyTick()
                && ServerConfig.getEnableLazyFluid()
                && this.isInfinite()
                && this.isValid
                && (this.validationFrontier == null || this.validationFrontier.isEmpty())) {
            if (++this.clt$validCheckTick < CLT$INFINITE_VALID_CHECK_INTERVAL) {
                return true;
            }
            this.clt$validCheckTick = 0;
        }
        return original.call(self, world, root);
    }

    @WrapOperation(
            method = "continueValidation",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/fluids/transfer/FluidDrainingBehaviour;setLongValidationTimer()I"
            ),
            remap = false
    )
    private int clt$stretchInfiniteRevalidation(FluidDrainingBehaviour self, Operation<Integer> original) {
        int ticks = original.call(self);
        if (ServerConfig.getEnableLazyTick() && ServerConfig.getEnableLazyFluid() && this.isInfinite()) {
            if (ticks < CLT$INFINITE_REVALIDATE_MIN_TICKS) {
                ((FluidManipulationAccessor) (Object) this).clt$setRevalidateIn(CLT$INFINITE_REVALIDATE_MIN_TICKS);
                return CLT$INFINITE_REVALIDATE_MIN_TICKS;
            }
        }
        return ticks;
    }
}
