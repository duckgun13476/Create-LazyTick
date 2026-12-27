package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.bridge.Create.ICltFluidTankFastState;
import net.pinkcats.createlazytick.bridge.Create.ICltParkable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartDispatch;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartInitialized;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.helper.util.CltTickerParking;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.ref.WeakReference;

/**
 * Optimizes FluidTankBlockEntity by:
 * 1) Skipping client-only fluidLevel LerpedFloat.tickChaser() on dedicated server ticks (zero-alloc WrapWithCondition).
 * 2) Caching controller lookup weakly in getControllerBE() for SteamEngine/slave hot paths.
 * 3) Parking settled passive slave tanks (!isController()) out of Level.blockEntityTickers (controllers never park).
 */
@Mixin(value = FluidTankBlockEntity.class, remap = false)
public abstract class FluidTankOptMixin extends SmartBlockEntity implements ICltParkable, ICltFluidTankFastState {

    @Shadow(remap = false)
    protected BlockPos controller;

    @Shadow(remap = false)
    protected BlockPos lastKnownPos;

    @Shadow(remap = false)
    protected boolean updateConnectivity;

    @Shadow(remap = false)
    protected boolean updateCapability;

    @Shadow(remap = false)
    protected int syncCooldown;

    @Shadow(remap = false)
    protected boolean queuedSync;

    @Shadow(remap = false)
    public abstract boolean isController();

    @Unique
    private WeakReference<FluidTankBlockEntity> clt$cachedController;

    @Unique
    private byte clt$controllerRole; // 0=unknown, 1=controller, 2=slave

    @Unique
    private boolean clt$parked;

    @Unique
    private int clt$dormantTicks;

    protected FluidTankOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/createmod/catnip/animation/LerpedFloat;tickChaser()V"
            ),
            remap = false
    )
    private boolean clt$skipServerFluidLevelChaser(LerpedFloat chaser) {
        return !(ServerConfig.getEnableLazyTick() && this.level != null && !this.level.isClientSide && !this.isVirtual());
    }

    @Override
    public boolean clt$isCachedControllerSelf() {
        byte role = this.clt$controllerRole;
        if (role == 0) {
            role = this.isController() ? (byte) 1 : (byte) 2;
            this.clt$controllerRole = role;
        }
        return role == 1;
    }

    @Override
    public FluidTankBlockEntity clt$getCachedControllerDirect() {
        if (this.clt$isCachedControllerSelf()) {
            return (FluidTankBlockEntity) (Object) this;
        }
        BlockPos ctrlPos = this.controller;
        if (ctrlPos == null || this.level == null) {
            this.clt$cachedController = null;
            return null;
        }
        WeakReference<FluidTankBlockEntity> ref = this.clt$cachedController;
        if (ref != null) {
            FluidTankBlockEntity cached = ref.get();
            if (cached != null
                    && !cached.isRemoved()
                    && !cached.isChunkUnloaded()
                    && cached.getLevel() == this.level
                    && ((ICltFluidTankFastState) cached).clt$isCachedControllerSelf()
                    && ctrlPos.equals(cached.getBlockPos())) {
                return cached;
            }
            this.clt$cachedController = null;
        }
        return null;
    }

    @Override
    public boolean clt$matchesCachedController(FluidTankBlockEntity expected) {
        if (expected == null) {
            return false;
        }
        byte role = this.clt$controllerRole;
        if (role == 1) {
            return (Object) this == expected;
        }
        if (role == 2) {
            WeakReference<FluidTankBlockEntity> ref = this.clt$cachedController;
            if (ref != null && ref.get() == expected) {
                return ((ICltFluidTankFastState) expected).clt$isCachedControllerSelf();
            }
            return false;
        }
        return this.clt$getCachedControllerDirect() == expected;
    }

    @WrapOperation(
            method = "getControllerBE()Lcom/simibubi/create/content/fluids/tank/FluidTankBlockEntity;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"
            ),
            remap = false
    )
    private BlockEntity clt$cacheControllerLookup(Level level, BlockPos pos, Operation<BlockEntity> original) {
        if (ServerConfig.getEnableLazyTick() && level != null && !level.isClientSide) {
            WeakReference<FluidTankBlockEntity> ref = this.clt$cachedController;
            if (ref != null) {
                FluidTankBlockEntity cached = ref.get();
                if (cached != null
                        && !cached.isRemoved()
                        && !cached.isChunkUnloaded()
                        && cached.getLevel() == level
                        && ((ICltFluidTankFastState) cached).clt$isCachedControllerSelf()
                        && pos.equals(cached.getBlockPos())) {
                    return cached;
                }
                this.clt$cachedController = null;
            }
            BlockEntity resolved = original.call(level, pos);
            if (resolved instanceof FluidTankBlockEntity ft
                    && !ft.isRemoved()
                    && !ft.isChunkUnloaded()
                    && ((ICltFluidTankFastState) ft).clt$isCachedControllerSelf()) {
                this.clt$cachedController = new WeakReference<>(ft);
            }
            return resolved;
        }
        return original.call(level, pos);
    }

    @Override
    public boolean clt$isParked() {
        return this.clt$parked;
    }

    @Override
    public void clt$wakeTicker() {
        this.clt$dormantTicks = 0;
        if (this.clt$parked) {
            this.clt$parked = false;
            CltTickerParking.wake(this);
        }
    }

    @Override
    public void clt$clearParked() {
        this.clt$cachedController = null;
        this.clt$controllerRole = 0;
        this.clt$dormantTicks = 0;
        if (this.clt$parked) {
            this.clt$parked = false;
            CltTickerParking.untrack(this);
        }
    }

    @Override
    public boolean clt$tryOuterSkipOrPark() {
        if (!AblationFlags.ENABLE_TICKER_PARKING) {
            return false;
        }
        if (this.clt$parked) {
            return true;
        }
        if (((Object) this).getClass() != FluidTankBlockEntity.class
                || this.level == null
                || this.level.getClass() != ServerLevel.class
                || this.isVirtual()
                || this.isRemoved()
                || !((ICltSmartInitialized) this).clt$isInitialized()
                || this.isController()
                || this.syncCooldown > 0
                || this.queuedSync
                || this.lastKnownPos == null
                || !this.lastKnownPos.equals(this.worldPosition)
                || this.updateCapability
                || this.updateConnectivity
                || !((ICltSmartDispatch) this).clt$hasEmptyTickableBehaviours()) {
            this.clt$dormantTicks = 0;
            return false;
        }
        if (++this.clt$dormantTicks >= CltTickerParking.staggerThreshold(this.worldPosition)) {
            if (CltTickerParking.park(this)) {
                this.clt$parked = true;
                return true;
            }
        }
        return false;
    }

    @Inject(method = "removeController", at = @At("HEAD"), remap = false)
    private void clt$wakeOnRemoveController(boolean keepContents, CallbackInfo ci) {
        this.clt$cachedController = null;
        this.clt$controllerRole = 0;
        this.clt$wakeTicker();
    }

    @Inject(method = "setController", at = @At("HEAD"), remap = false)
    private void clt$wakeOnSetController(BlockPos controller, CallbackInfo ci) {
        this.clt$cachedController = null;
        this.clt$controllerRole = 0;
        this.clt$wakeTicker();
    }

    @Inject(method = "notifyMultiUpdated", at = @At("HEAD"), remap = false)
    private void clt$wakeOnNotifyMultiUpdated(CallbackInfo ci) {
        this.clt$cachedController = null;
        this.clt$controllerRole = 0;
        this.clt$wakeTicker();
    }

    @Inject(method = "sendData", at = @At("HEAD"), remap = false)
    private void clt$wakeOnSendData(CallbackInfo ci) {
        this.clt$cachedController = null;
        this.clt$wakeTicker();
    }

    @Inject(method = "sendDataImmediately", at = @At("HEAD"), remap = false)
    private void clt$wakeOnSendDataImmediately(CallbackInfo ci) {
        this.clt$cachedController = null;
        this.clt$wakeTicker();
    }

    @Inject(method = "refreshCapability", at = @At("HEAD"), remap = false)
    private void clt$wakeOnRefreshCapability(CallbackInfo ci) {
        this.clt$cachedController = null;
        this.clt$wakeTicker();
    }

    @Inject(method = "read", at = @At("HEAD"), remap = false)
    private void clt$wakeOnRead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.clt$cachedController = null;
        this.clt$controllerRole = 0;
        this.clt$wakeTicker();
    }
}
