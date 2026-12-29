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
import net.pinkcats.createlazytick.bridge.Create.CltHooks;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.ref.WeakReference;

@Mixin(value = FluidTankBlockEntity.class, remap = false)
public abstract class FluidTankOptMixin extends SmartBlockEntity implements CltHooks.OuterSkip {

    @Shadow(remap = false) protected BlockPos controller;
    @Shadow(remap = false) protected BlockPos lastKnownPos;
    @Shadow(remap = false) protected boolean updateConnectivity;
    @Shadow(remap = false) protected boolean updateCapability;
    @Shadow(remap = false) protected int syncCooldown;
    @Shadow(remap = false) protected boolean queuedSync;

    @Unique private WeakReference<FluidTankBlockEntity> clt$cachedController;
    @Unique private BlockPos clt$lastRoleCtrl;
    @Unique private boolean clt$cachedIsCtrl;

    protected FluidTankOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/createmod/catnip/animation/LerpedFloat;tickChaser()V"), remap = false)
    private boolean clt$skipServerChaser(LerpedFloat chaser) {
        return !(ServerConfig.getEnableLazyTick() && this.level != null && !this.level.isClientSide && !this.isVirtual());
    }

    @WrapOperation(
            method = "getControllerBE()Lcom/simibubi/create/content/fluids/tank/FluidTankBlockEntity;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"),
            remap = false
    )
    private BlockEntity clt$cacheControllerLookup(Level level, BlockPos pos, Operation<BlockEntity> original) {
        if (!ServerConfig.getEnableLazyTick() || level == null || level.isClientSide) {
            return original.call(level, pos);
        }
        WeakReference<FluidTankBlockEntity> ref = this.clt$cachedController;
        if (ref != null) {
            FluidTankBlockEntity cached = ref.get();
            if (cached != null && !cached.isRemoved() && !cached.isChunkUnloaded() && cached.getLevel() == level
                    && cached.isController() && pos.equals(cached.getBlockPos())) {
                return cached;
            }
            this.clt$cachedController = null;
        }
        BlockEntity resolved = original.call(level, pos);
        if (resolved instanceof FluidTankBlockEntity ft && !ft.isRemoved() && !ft.isChunkUnloaded() && ft.isController()) {
            this.clt$cachedController = new WeakReference<>(ft);
        }
        return resolved;
    }

    @Unique
    private boolean clt$isControllerFast() {
        BlockPos c = this.controller;
        if (c == null) return true;
        if (c == this.clt$lastRoleCtrl) return this.clt$cachedIsCtrl;
        boolean res = this.worldPosition.equals(c);
        this.clt$lastRoleCtrl = c;
        return this.clt$cachedIsCtrl = res;
    }

    @Override
    public boolean clt$tryOuterSkip() {
        return ((Object) this).getClass() == FluidTankBlockEntity.class
                && this.level != null && this.level.getClass() == ServerLevel.class
                && !this.isVirtual() && !this.isRemoved()
                && ((CltHooks.Smart) this).clt$isInitialized() && !this.clt$isControllerFast()
                && this.syncCooldown <= 0 && !this.queuedSync
                && this.lastKnownPos != null && this.lastKnownPos.equals(this.worldPosition)
                && !this.updateCapability && !this.updateConnectivity
                && ((CltHooks.Smart) this).clt$hasEmptyTickableBehaviours();
    }

    @Inject(method = {"removeController", "setController", "notifyMultiUpdated"}, at = @At("HEAD"), remap = false)
    private void clt$clearCache(CallbackInfo ci) {
        this.clt$cachedController = null; this.clt$lastRoleCtrl = null;
    }

    @Inject(method = "read", at = @At("HEAD"), remap = false)
    private void clt$clearCacheOnRead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.clt$cachedController = null; this.clt$lastRoleCtrl = null;
    }
}
