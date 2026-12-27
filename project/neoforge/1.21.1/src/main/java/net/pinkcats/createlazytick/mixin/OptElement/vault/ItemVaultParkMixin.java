package net.pinkcats.createlazytick.mixin.OptElement.vault;

import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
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
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Parks settled ItemVaultBlockEntity instances out of Level.blockEntityTickers
 * once connectivity updates have completed. Capabilities remain attached to the chunk
 * block entity and continue serving hoppers/packagers/pipes normally.
 */
@Mixin(value = ItemVaultBlockEntity.class, remap = false)
public abstract class ItemVaultParkMixin extends SmartBlockEntity implements ICltParkable {

    @Shadow(remap = false)
    protected BlockPos lastKnownPos;

    @Shadow(remap = false)
    protected boolean updateConnectivity;

    @Unique
    private boolean clt$parked;

    @Unique
    private int clt$dormantTicks;

    protected ItemVaultParkMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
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
        if (!AblationFlags.ENABLE_TICKER_PARKING) {
            return false;
        }
        if (this.clt$parked) {
            return true;
        }
        if (((Object) this).getClass() != ItemVaultBlockEntity.class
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
