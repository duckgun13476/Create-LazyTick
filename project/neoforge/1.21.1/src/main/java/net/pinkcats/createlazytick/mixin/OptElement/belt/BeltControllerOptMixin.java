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
import net.pinkcats.createlazytick.bridge.Create.CltHooks;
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

@Mixin(value = BeltBlockEntity.class, remap = false)
public abstract class BeltControllerOptMixin extends KineticBlockEntity implements CltHooks.BeltFast {

    @Shadow(remap = false) protected BlockPos controller;
    @Shadow(remap = false) protected BeltInventory inventory;
    @Shadow(remap = false) protected IItemHandler itemHandler;
    @Shadow(remap = false) public int beltLength;
    @Shadow(remap = false) public Map<Entity, ?> passengers;
    @Shadow(remap = false) public abstract boolean isController();
    @Shadow(remap = false) public abstract float getDirectionAwareBeltMovementSpeed();

    @Unique private WeakReference<BeltBlockEntity> clt$cachedController;
    @Unique private byte clt$beltRole; // 0=unknown, 1=controller, 2=slave
    @Unique private BlockState clt$validBeltState;

    protected BeltControllerOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public byte clt$getBeltRole() {
        byte role = this.clt$beltRole;
        if (role != 0) return role;
        if (this.controller == null || this.beltLength <= 0) return 0;
        role = this.isController() ? (byte) 1 : (byte) 2;
        this.clt$beltRole = role;
        return role;
    }

    @Override
    public boolean clt$isControllerIdleFastSkipReady() {
        if (this.beltLength <= 0 || this.itemHandler == null || this.inventory == null) return false;
        float spd = this.getSpeed();
        if (spd != 0.0f ? (this.passengers == null || !this.passengers.isEmpty())
                : (this.passengers != null && !this.passengers.isEmpty())) {
            return false;
        }
        BlockState state = this.getBlockState();
        if (state != this.clt$validBeltState) {
            if (!AllBlocks.BELT.has(state)) return false;
            this.clt$validBeltState = state;
        }
        BeltInventoryAccessor inv = (BeltInventoryAccessor) this.inventory;
        if (!inv.getItems().isEmpty() || !inv.getToInsert().isEmpty()
                || !inv.getToRemove().isEmpty() || inv.clt$getLazyClientItem() != null) {
            return false;
        }
        return spd == 0.0f || inv.getBeltMovementPositive() == (this.getDirectionAwareBeltMovementSpeed() > 0.0f);
    }

    @Inject(method = "getControllerBE", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$getCachedControllerHead(CallbackInfoReturnable<BeltBlockEntity> cir) {
        if (!ServerConfig.getEnableLazyTick() || this.level == null || this.level.isClientSide) return;
        BlockPos ctrlPos = this.controller;
        if (ctrlPos == null) {
            this.clt$cachedController = null;
            cir.setReturnValue(null);
            return;
        }
        WeakReference<BeltBlockEntity> ref = this.clt$cachedController;
        if (ref != null) {
            BeltBlockEntity cached = ref.get();
            if (cached != null && !cached.isRemoved() && !cached.isChunkUnloaded()
                    && cached.getLevel() == this.level && ctrlPos.equals(cached.getBlockPos())) {
                cir.setReturnValue(cached);
                return;
            }
            this.clt$cachedController = null;
        }
    }

    @Inject(method = "getControllerBE", at = @At("RETURN"), remap = false)
    private void clt$cacheControllerReturn(CallbackInfoReturnable<BeltBlockEntity> cir) {
        if (!ServerConfig.getEnableLazyTick() || this.level == null || this.level.isClientSide) return;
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
        if (ServerConfig.getEnableLazyTick() && this.passengers != null && this.passengers.isEmpty()) {
            ci.cancel();
        }
    }

    @Inject(method = {"setController", "invalidate", "clearKineticInformation"}, at = @At("HEAD"), remap = false)
    private void clt$invalidateControllerCache(CallbackInfo ci) {
        this.clt$cachedController = null;
        this.clt$beltRole = 0;
    }

    @Inject(method = "read", at = @At("HEAD"), remap = false)
    private void clt$onRead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.clt$cachedController = null;
        this.clt$beltRole = 0;
    }
}
