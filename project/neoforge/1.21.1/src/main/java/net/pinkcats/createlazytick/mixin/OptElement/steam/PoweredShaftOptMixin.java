package net.pinkcats.createlazytick.mixin.OptElement.steam;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.bridge.Create.ICltParkable;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates per-tick BlockPos.subtract() allocations in PoweredShaftBlockEntity.isPoweredBy()
 * and steady-state update() calls, and wakes parked shafts on update()/remove().
 */
@Mixin(value = PoweredShaftBlockEntity.class, remap = false)
public abstract class PoweredShaftOptMixin extends GeneratingKineticBlockEntity {

    @Shadow(remap = false)
    public BlockPos enginePos;

    @Shadow(remap = false)
    public float engineEfficiency;

    @Shadow(remap = false)
    public int movementDirection;

    @Shadow(remap = false)
    public abstract boolean isPoweredBy(BlockPos pos);

    protected PoweredShaftOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "isPoweredBy", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$isPoweredByNoAlloc(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!AblationFlags.ENABLE_P3_FAST_PATHS || !ServerConfig.getEnableLazyTick()) {
            return;
        }
        BlockPos ep = this.enginePos;
        if (ep == null) {
            cir.setReturnValue(false);
            return;
        }
        BlockPos wp = this.worldPosition;
        cir.setReturnValue(
                (wp.getX() - pos.getX()) == ep.getX()
                        && (wp.getY() - pos.getY()) == ep.getY()
                        && (wp.getZ() - pos.getZ()) == ep.getZ());
    }

    @Inject(method = "update", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$updateSteadyFastPath(BlockPos source, int direction, float efficiency, CallbackInfo ci) {
        if (this instanceof ICltParkable parkable && parkable.clt$isParked()) {
            parkable.clt$wakeTicker();
        }
        if (AblationFlags.ENABLE_P3_FAST_PATHS
                && ServerConfig.getEnableLazyTick()
                && this.enginePos != null
                && this.isPoweredBy(source)
                && Mth.equal(efficiency, this.engineEfficiency)
                && this.movementDirection == direction) {
            ci.cancel();
        }
    }

    @Inject(method = "remove", at = @At("HEAD"), remap = false)
    private void clt$wakeOnRemove(BlockPos source, CallbackInfo ci) {
        if (this instanceof ICltParkable parkable && parkable.clt$isParked()) {
            parkable.clt$wakeTicker();
        }
    }
}
