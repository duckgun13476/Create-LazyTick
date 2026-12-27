package net.pinkcats.createlazytick.mixin.compat.createconnected;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.bridge.Create.ICltParkable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartDispatch;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartInitialized;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.helper.util.CltTickerParking;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Optional compat mixin for Create: Connected ItemSiloBlockEntity.
 * Mirrors ItemVaultParkMixin: parks settled Item Silos out of Level.blockEntityTickers
 * once connectivity updates have settled, keeping capabilities attached to the chunk BE.
 */
@Pseudo
@Mixin(targets = "com.hlysine.create_connected.content.itemsilo.ItemSiloBlockEntity", remap = false)
public abstract class ItemSiloParkMixin extends SmartBlockEntity implements ICltParkable {

    @Unique
    private static final String CLT$TARGET_CLASS =
            "com.hlysine.create_connected.content.itemsilo.ItemSiloBlockEntity";

    @Shadow(remap = false)
    protected BlockPos lastKnownPos;

    @Shadow(remap = false)
    protected boolean updateConnectivity;

    @Unique
    private boolean clt$parked;

    @Unique
    private int clt$dormantTicks;

    protected ItemSiloParkMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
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
        this.clt$dormantTicks = 0;
        if (this.clt$parked) {
            this.clt$parked = false;
            CltTickerParking.untrack(this);
        }
    }

    @Override
    public boolean clt$tryOuterSkipOrPark() {
        if (!AblationFlags.ENABLE_TICKER_PARKING || !AblationFlags.ENABLE_ADDON_COMPAT) {
            return false;
        }
        if (this.clt$parked) {
            return true;
        }
        if (!CLT$TARGET_CLASS.equals(((Object) this).getClass().getName())
                || this.level == null
                || this.level.getClass() != ServerLevel.class
                || this.isVirtual()
                || this.isRemoved()
                || !((ICltSmartInitialized) this).clt$isInitialized()
                || this.lastKnownPos == null
                || !this.lastKnownPos.equals(this.worldPosition)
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
        this.clt$wakeTicker();
    }

    @Inject(method = "setController", at = @At("HEAD"), remap = false)
    private void clt$wakeOnSetController(BlockPos controller, CallbackInfo ci) {
        this.clt$wakeTicker();
    }

    @Inject(method = "notifyMultiUpdated", at = @At("HEAD"), remap = false)
    private void clt$wakeOnNotifyMultiUpdated(CallbackInfo ci) {
        this.clt$wakeTicker();
    }

    @Inject(method = "read", at = @At("HEAD"), remap = false)
    private void clt$wakeOnRead(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.clt$wakeTicker();
    }
}
