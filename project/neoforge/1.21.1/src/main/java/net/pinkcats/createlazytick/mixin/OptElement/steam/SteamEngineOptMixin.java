package net.pinkcats.createlazytick.mixin.OptElement.steam;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.bridge.Create.ICltFluidTankFastState;
import net.pinkcats.createlazytick.bridge.Create.ICltParkable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartDispatch;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartInitialized;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.ref.WeakReference;

/**
 * Optimizes SteamEngineBlockEntity by:
 * 1) Caching the adjacent Fluid Tank BlockPos for isValid() and getTank() keyed by exact BlockState identity.
 * 2) Skipping redundant steady-state server ticks from SmartBlockEntityTicker via ICltParkable
 *    (avoiding HEAD CallbackInfo allocation on 20/21 ticks) with live tank/shaft/boiler-efficiency verification.
 */
@Mixin(value = SteamEngineBlockEntity.class, remap = false)
public abstract class SteamEngineOptMixin extends SmartBlockEntity implements ICltParkable {

    @Shadow(remap = false)
    public WeakReference<PoweredShaftBlockEntity> target;

    @Shadow(remap = false)
    public WeakReference<FluidTankBlockEntity> source;

    @Shadow(remap = false)
    protected ScrollOptionBehaviour<?> movementDirection;

    @Unique
    private BlockState clt$cachedState;

    @Unique
    private BlockPos clt$cachedTankPos;

    @Unique
    private BlockState clt$lastEngineState;

    @Unique
    private BlockState clt$lastShaftState;

    @Unique
    private WeakReference<FluidTankBlockEntity> clt$lastSourceTank;

    @Unique
    private WeakReference<FluidTankBlockEntity> clt$lastControllerTank;

    @Unique
    private WeakReference<PoweredShaftBlockEntity> clt$lastShaft;

    @Unique
    private int clt$lastDirValue;

    @Unique
    private float clt$lastEfficiency;

    @Unique
    private int clt$reconcileCountdown;

    @Unique
    private boolean clt$steadyArmed;

    protected SteamEngineOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(
            method = {"isValid", "getTank"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos clt$cacheTankPos(BlockPos pos, Direction dir, Operation<BlockPos> original) {
        if (ServerConfig.getEnableLazyTick() && pos.equals(this.worldPosition)) {
            BlockState state = this.getBlockState();
            if (state == this.clt$cachedState && this.clt$cachedTankPos != null) {
                return this.clt$cachedTankPos;
            }
            BlockPos rel = original.call(pos, dir);
            this.clt$cachedState = state;
            this.clt$cachedTankPos = rel;
            return rel;
        }
        return original.call(pos, dir);
    }

    @Override
    public boolean clt$isParked() {
        return false;
    }

    @Override
    public void clt$wakeTicker() {
        this.clt$steadyArmed = false;
    }

    @Override
    public void clt$clearParked() {
        this.clt$steadyArmed = false;
        this.clt$lastSourceTank = null;
        this.clt$lastControllerTank = null;
        this.clt$lastShaft = null;
    }

    @Override
    public boolean clt$tryOuterSkipOrPark() {
        if (!AblationFlags.ENABLE_P3_FAST_PATHS || !this.clt$steadyArmed) {
            return false;
        }
        if (this.clt$reconcileCountdown > 0
                && this.level != null
                && !this.level.isClientSide
                && !this.isRemoved()
                && !this.isVirtual()
                && ((ICltSmartInitialized) this).clt$isInitialized()
                && ((ICltSmartDispatch) this).clt$hasEmptyTickableBehaviours()
                && this.getBlockState() == this.clt$lastEngineState
                && this.movementDirection != null
                && this.movementDirection.getValue() == this.clt$lastDirValue) {
            FluidTankBlockEntity src = this.clt$lastSourceTank != null ? this.clt$lastSourceTank.get() : null;
            FluidTankBlockEntity ctrl = this.clt$lastControllerTank != null ? this.clt$lastControllerTank.get() : null;
            PoweredShaftBlockEntity shaft = this.clt$lastShaft != null ? this.clt$lastShaft.get() : null;
            if (src != null && !src.isRemoved() && !src.isChunkUnloaded() && src.getLevel() == this.level
                    && ctrl != null && !ctrl.isRemoved() && !ctrl.isChunkUnloaded() && ctrl.getLevel() == this.level
                    && ((ICltFluidTankFastState) src).clt$matchesCachedController(ctrl)
                    && shaft != null && !shaft.isRemoved() && !shaft.isChunkUnloaded() && shaft.getLevel() == this.level
                    && shaft.getBlockState() == this.clt$lastShaftState
                    && shaft.isPoweredBy(this.worldPosition)) {
                float theo = shaft.getTheoreticalSpeed();
                boolean signMismatch = shaft.hasSource()
                        && theo != 0.0f
                        && shaft.movementDirection != 0
                        && ((theo > 0.0f) != (shaft.movementDirection > 0));
                if (!signMismatch) {
                    float eff = Mth.clamp(ctrl.boiler.getEngineEfficiency(ctrl.getTotalTankSize()), 0.0f, 1.0f);
                    if (Mth.equal(eff, this.clt$lastEfficiency) && Mth.equal(eff, shaft.engineEfficiency)) {
                        this.clt$reconcileCountdown--;
                        return true;
                    }
                }
            }
        }
        this.clt$steadyArmed = false;
        return false;
    }

    @Inject(method = "tick", at = @At("RETURN"), remap = false)
    private void clt$armSteadyState(CallbackInfo ci) {
        this.clt$steadyArmed = false;
        if (!AblationFlags.ENABLE_P3_FAST_PATHS
                || !ServerConfig.getEnableLazyTick()
                || this.level == null
                || this.level.isClientSide
                || this.isVirtual()
                || !((ICltSmartInitialized) this).clt$isInitialized()
                || !((ICltSmartDispatch) this).clt$hasEmptyTickableBehaviours()
                || this.movementDirection == null) {
            return;
        }
        FluidTankBlockEntity src = this.source != null ? this.source.get() : null;
        PoweredShaftBlockEntity shaft = this.target != null ? this.target.get() : null;
        if (src == null || src.isRemoved() || src.isChunkUnloaded() || src.getLevel() != this.level
                || shaft == null || shaft.isRemoved() || shaft.isChunkUnloaded() || shaft.getLevel() != this.level
                || !shaft.isPoweredBy(this.worldPosition)) {
            return;
        }
        FluidTankBlockEntity ctrl = ((ICltFluidTankFastState) src).clt$getCachedControllerDirect();
        if (ctrl == null || ctrl.isRemoved() || ctrl.isChunkUnloaded() || ctrl.getLevel() != this.level) {
            return;
        }
        float eff = Mth.clamp(ctrl.boiler.getEngineEfficiency(ctrl.getTotalTankSize()), 0.0f, 1.0f);
        if (!Mth.equal(eff, shaft.engineEfficiency)) {
            return;
        }
        this.clt$lastEngineState = this.getBlockState();
        this.clt$lastShaftState = shaft.getBlockState();
        if (this.clt$lastSourceTank == null || this.clt$lastSourceTank.get() != src) {
            this.clt$lastSourceTank = new WeakReference<>(src);
        }
        if (this.clt$lastControllerTank == null || this.clt$lastControllerTank.get() != ctrl) {
            this.clt$lastControllerTank = new WeakReference<>(ctrl);
        }
        if (this.clt$lastShaft == null || this.clt$lastShaft.get() != shaft) {
            this.clt$lastShaft = new WeakReference<>(shaft);
        }
        this.clt$lastDirValue = this.movementDirection.getValue();
        this.clt$lastEfficiency = eff;
        this.clt$reconcileCountdown = 20;
        this.clt$steadyArmed = true;
    }
}
