package net.pinkcats.createlazytick.mixin.OptElement.belt;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.pinkcats.createlazytick.bridge.Create.ICltBeltFastState;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.ref.WeakReference;
import java.util.Map;

/**
 * Optimizes BeltBlockEntity by:
 * 1) Weakly caching getControllerBE() on the server side to eliminate repeated isLoaded()+getBlockEntity() lookups.
 * 2) Caching controller/slave role and exact valid Belt BlockState identity for zero-overhead kinetic fast-skip gating.
 * 3) Skipping empty passengers ArrayList/lambda allocations during tick().
 */
@Mixin(value = BeltBlockEntity.class, remap = false)
public abstract class BeltControllerOptMixin extends KineticBlockEntity implements ICltBeltFastState {

    @Shadow(remap = false)
    protected BlockPos controller;

    @Shadow(remap = false)
    protected BeltInventory inventory;

    @Shadow(remap = false)
    protected IItemHandler itemHandler;

    @Shadow(remap = false)
    public int beltLength;

    @Shadow(remap = false)
    public Map<Entity, ?> passengers;

    @Shadow(remap = false)
    public abstract boolean isController();

    @Shadow(remap = false)
    public abstract float getDirectionAwareBeltMovementSpeed();

    @Unique
    private WeakReference<BeltBlockEntity> clt$cachedController;

    @Unique
    private byte clt$beltRole; // 0=unknown, 1=controller, 2=slave

    @Unique
    private BlockState clt$validBeltState;

    protected BeltControllerOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Unique
    private void clt$invalidateControllerCache() {
        this.clt$cachedController = null;
        this.clt$beltRole = 0;
    }

    @Override
    public byte clt$getBeltRole() {
        byte role = this.clt$beltRole;
        if (role != 0) {
            return role;
        }
        if (this.controller == null || this.beltLength <= 0) {
            return 0;
        }
        role = this.isController() ? (byte) 1 : (byte) 2;
        this.clt$beltRole = role;
        return role;
    }

    @Override
    public boolean clt$isControllerIdleFastSkipReady() {
        if (this.beltLength <= 0
                || this.itemHandler == null
                || this.inventory == null) {
            return false;
        }
        float spd = this.getSpeed();
        if (spd != 0.0f) {
            if (this.passengers == null || !this.passengers.isEmpty()) {
                return false;
            }
        } else if (this.passengers != null && !this.passengers.isEmpty()) {
            return false;
        }
        BlockState state = this.getBlockState();
        if (state != this.clt$validBeltState) {
            if (!AllBlocks.BELT.has(state)) {
                return false;
            }
            this.clt$validBeltState = state;
        }
        BeltInventoryAccessor inv = (BeltInventoryAccessor) this.inventory;
        if (!inv.getItems().isEmpty()
                || !inv.getToInsert().isEmpty()
                || !inv.getToRemove().isEmpty()
                || inv.clt$getLazyClientItem() != null) {
            return false;
        }
        return spd == 0.0f
                || inv.getBeltMovementPositive() == (this.getDirectionAwareBeltMovementSpeed() > 0.0f);
    }

    @Inject(method = "getControllerBE", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$getCachedControllerHead(CallbackInfoReturnable<BeltBlockEntity> cir) {
        if (!AblationFlags.ENABLE_P3_FAST_PATHS
                || !ServerConfig.getEnableLazyTick()
                || this.level == null
                || this.level.isClientSide) {
            return;
        }
        BlockPos ctrlPos = this.controller;
        if (ctrlPos == null) {
            this.clt$cachedController = null;
            cir.setReturnValue(null);
            return;
        }
        WeakReference<BeltBlockEntity> ref = this.clt$cachedController;
        if (ref != null) {
            BeltBlockEntity cached = ref.get();
            if (cached != null
                    && !cached.isRemoved()
                    && !cached.isChunkUnloaded()
                    && cached.getLevel() == this.level
                    && ctrlPos.equals(cached.getBlockPos())) {
                cir.setReturnValue(cached);
                return;
            }
            this.clt$cachedController = null;
        }
    }

    @Inject(method = "getControllerBE", at = @At("RETURN"), remap = false)
    private void clt$cacheControllerReturn(CallbackInfoReturnable<BeltBlockEntity> cir) {
        if (!AblationFlags.ENABLE_P3_FAST_PATHS
                || !ServerConfig.getEnableLazyTick()
                || this.level == null
                || this.level.isClientSide) {
            return;
        }
        BeltBlockEntity ret = cir.getReturnValue();
        if (ret != null && !ret.isRemoved() && !ret.isChunkUnloaded()) {
            this.clt$cachedController = new WeakReference<>(ret);
        }
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "FIELD",
                    target = "Lcom/simibubi/create/content/kinetics/belt/BeltBlockEntity;passengers:Ljava/util/Map;",
                    opcode = Opcodes.GETFIELD,
                    ordinal = 0
            ),
            cancellable = true,
            remap = false
    )
    private void clt$skipEmptyPassengersTick(CallbackInfo ci) {
        if (AblationFlags.ENABLE_P3_FAST_PATHS
                && ServerConfig.getEnableLazyTick()
                && this.passengers != null
                && this.passengers.isEmpty()) {
            ci.cancel();
        }
    }

    @Inject(method = "setController", at = @At("HEAD"), remap = false)
    private void clt$onSetController(BlockPos controller, CallbackInfo ci) {
        this.clt$invalidateControllerCache();
    }

    @Inject(method = "read", at = @At("HEAD"), remap = false)
    private void clt$onRead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.clt$invalidateControllerCache();
    }

    @Inject(method = "invalidate", at = @At("HEAD"), remap = false)
    private void clt$onInvalidate(CallbackInfo ci) {
        this.clt$invalidateControllerCache();
    }

    @Inject(method = "clearKineticInformation", at = @At("HEAD"), remap = false)
    private void clt$onClearKineticInformation(CallbackInfo ci) {
        this.clt$invalidateControllerCache();
    }
}
