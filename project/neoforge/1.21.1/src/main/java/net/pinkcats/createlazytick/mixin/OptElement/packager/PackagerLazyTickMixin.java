package net.pinkcats.createlazytick.mixin.OptElement.packager;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.crate.BottomlessItemHandler;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagerItemHandler;
import com.simibubi.create.content.logistics.packagerLink.GlobalLogisticsManager;
import com.simibubi.create.content.logistics.packagerLink.RequestPromiseQueue;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryTrackerBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryWrapper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.pinkcats.createlazytick.bridge.Create.ICltLinksWakeable;
import net.pinkcats.createlazytick.bridge.Create.ICltPromiseQueue;
import net.pinkcats.createlazytick.bridge.Create.ICltSleepable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartInitialized;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Mixin(value = PackagerBlockEntity.class, remap = false)
public abstract class PackagerLazyTickMixin extends SmartBlockEntity implements ICltLinksWakeable, ICltSleepable {

    @Unique private static final int CLT$MAX_SNAPSHOT_SLOTS = 512;

    @Shadow(remap = false) public int buttonCooldown;
    @Shadow(remap = false) public int animationTicks;
    @Shadow(remap = false) public boolean redstonePowered;
    @Shadow(remap = false) public ItemStack heldBox;
    @Shadow(remap = false) public List<BigItemStack> queuedExitingPackages;

    @Unique private boolean clt$linksDirty = true;
    @Unique private int clt$linkReconcileTicks = 0;

    @Unique private ItemStack[] clt$snapStacks;
    @Unique private int clt$snapSlotCount;
    @Shadow(remap = false) private InventorySummary availableItems;
    @Unique private InventorySummary clt$snapshotOwner;
    @Unique private boolean clt$snapValid;
    @Unique private boolean clt$snapPending;
    @Unique private int clt$scanEpoch;
    @Unique private IItemHandler clt$scanInv;
    @Unique private int clt$scanExpectedSlots;
    @Unique private int clt$scanSeen;
    @Unique private boolean clt$inMatch;
    @Unique private BlockPos[] clt$neighborPos;

    protected PackagerLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void clt$markLinksDirty() {
        this.clt$linksDirty = true;
    }

    @Override
    public boolean clt$trySkipServerTick(Level level, BlockPos pos, BlockState state) {
        if (!((ICltSmartInitialized) this).clt$isInitialized()) {
            return false;
        }
        // Only skip when completely idle (no animation, no queued packages, no button cooldown, no redstone)
        // AND not on a lazyTick() tick (so lazyTick() still runs on exact vanilla schedule).
        if (this.animationTicks == 0
                && this.buttonCooldown <= 0
                && !this.redstonePowered
                && this.heldBox.isEmpty()
                && this.queuedExitingPackages.isEmpty()
                && !this.clt$linksDirty
                && this.lazyTickCounter > 1) {
            this.lazyTickCounter--;
            return true;
        }
        return false;
    }

    @WrapOperation(
            method = "lazyTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;recheckIfLinksPresent()V"
            ),
            remap = false
    )
    private void clt$eventDrivenRecheckLinks(PackagerBlockEntity self, Operation<Void> original) {
        if (!AblationFlags.ENABLE_L2 || !ServerConfig.getEnableLazyTick()) {
            original.call(self);
            return;
        }
        if (this.clt$linksDirty || ++this.clt$linkReconcileTicks >= 10) {
            this.clt$linksDirty = false;
            this.clt$linkReconcileTicks = 0;
            original.call(self);
        }
    }

    @WrapOperation(
            method = "getAvailableItems",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/inventory/VersionedInventoryTrackerBehaviour;stillWaiting(Lnet/neoforged/neoforge/items/IItemHandler;)Z"
            ),
            remap = false
    )
    private boolean clt$stillWaitingWithSnapshot(
            VersionedInventoryTrackerBehaviour tracker, IItemHandler inv, Operation<Boolean> original) {
        if (original.call(tracker, inv)) {
            return true;
        }
        if (!AblationFlags.ENABLE_L2 || !ServerConfig.getEnableLazyTick()
                || inv == null
                || inv instanceof VersionedInventoryWrapper
                || inv instanceof PackagerItemHandler
                || inv instanceof BottomlessItemHandler) {
            clt$clearInventorySnapshot();
            return false;
        }
        return clt$matchesInventorySnapshot(inv);
    }

    @WrapOperation(
            method = "getAvailableItems",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/items/IItemHandler;getStackInSlot(I)Lnet/minecraft/world/item/ItemStack;"
            ),
            remap = false
    )
    private ItemStack clt$captureSlotDuringScan(IItemHandler inv, int slot, Operation<ItemStack> original) {
        if (slot == 0) {
            this.clt$scanEpoch++;
            this.clt$snapValid = false;
            this.clt$snapshotOwner = null;
            this.clt$snapPending = false;
            this.clt$scanInv = null;
            this.clt$scanExpectedSlots = 0;
            this.clt$scanSeen = 0;
            if (!this.clt$inMatch
                    && AblationFlags.ENABLE_L2
                    && ServerConfig.getEnableLazyTick()
                    && inv != null
                    && !(inv instanceof VersionedInventoryWrapper)
                    && !(inv instanceof PackagerItemHandler)
                    && !(inv instanceof BottomlessItemHandler)) {
                int slot0Epoch = this.clt$scanEpoch;
                int slots;
                try {
                    slots = inv.getSlots();
                } catch (Throwable t) {
                    clt$clearInventorySnapshot();
                    throw t;
                }
                if (this.clt$scanEpoch != slot0Epoch || this.clt$inMatch) {
                    clt$clearInventorySnapshot();
                } else if (slots >= 1 && slots <= CLT$MAX_SNAPSHOT_SLOTS) {
                    ItemStack[] arr = this.clt$snapStacks;
                    if (arr == null || arr.length < slots) {
                        arr = new ItemStack[slots];
                        this.clt$snapStacks = arr;
                    } else if (slots < this.clt$snapSlotCount) {
                        for (int i = slots; i < this.clt$snapSlotCount; i++) {
                            arr[i] = null;
                        }
                    }
                    this.clt$scanInv = inv;
                    this.clt$snapSlotCount = slots;
                    this.clt$scanExpectedSlots = slots;
                } else {
                    clt$clearInventorySnapshot();
                }
            }
        }
        int epochBefore = this.clt$scanEpoch;
        ItemStack live;
        try {
            live = original.call(inv, slot);
        } catch (Throwable t) {
            clt$clearInventorySnapshot();
            throw t;
        }
        if (this.clt$scanEpoch == epochBefore
                && !this.clt$inMatch
                && this.clt$scanInv == inv
                && slot == this.clt$scanSeen
                && slot < this.clt$scanExpectedSlots) {
            ItemStack[] arr = this.clt$snapStacks;
            if (live == null || live.isEmpty()) {
                arr[slot] = ItemStack.EMPTY;
            } else {
                ItemStack prev = arr[slot];
                if (prev == null || prev.isEmpty()
                        || live.getCount() != prev.getCount()
                        || !ItemStack.isSameItemSameComponents(live, prev)) {
                    arr[slot] = live.copy();
                }
            }
            this.clt$scanSeen = slot + 1;
        } else {
            this.clt$scanInv = null;
            this.clt$snapValid = false;
            this.clt$snapshotOwner = null;
            this.clt$snapPending = false;
        }
        return live;
    }

    @WrapOperation(
            method = "getAvailableItems",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/inventory/VersionedInventoryTrackerBehaviour;awaitNewVersion(Lnet/neoforged/neoforge/items/IItemHandler;)V"
            ),
            remap = false
    )
    private void clt$awaitNewVersionWithSnapshot(
            VersionedInventoryTrackerBehaviour tracker, IItemHandler inv, Operation<Void> original) {
        int scanEpoch = this.clt$scanEpoch;
        original.call(tracker, inv);
        if (!AblationFlags.ENABLE_L2 || !ServerConfig.getEnableLazyTick()
                || inv == null
                || inv != this.clt$scanInv
                || this.clt$inMatch
                || inv instanceof VersionedInventoryWrapper
                || inv instanceof PackagerItemHandler
                || inv instanceof BottomlessItemHandler
                || this.clt$scanExpectedSlots < 1
                || this.clt$scanSeen != this.clt$scanExpectedSlots
                || inv.getSlots() != this.clt$scanSeen
                || this.clt$scanEpoch != scanEpoch
                || this.clt$scanInv != inv) {
            clt$clearInventorySnapshot();
            return;
        }
        this.clt$snapPending = true;
    }

    @WrapOperation(
            method = "getAvailableItems",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/logistics/packager/PackagerBlockEntity;submitNewArrivals(Lcom/simibubi/create/content/logistics/packager/InventorySummary;Lcom/simibubi/create/content/logistics/packager/InventorySummary;)V"
            ),
            remap = false
    )
    private void clt$commitSnapshotAfterSubmitNewArrivals(
            PackagerBlockEntity self, InventorySummary before, InventorySummary after, Operation<Void> original) {
        int epochBefore = this.clt$scanEpoch;
        boolean pending = this.clt$snapPending;
        this.clt$snapPending = false;
        this.clt$scanInv = null;
        try {
            original.call(self, before, after);
            if (pending
                    && this.clt$scanEpoch == epochBefore
                    && !this.clt$inMatch
                    && after != null) {
                this.clt$snapshotOwner = after;
                this.clt$snapValid = true;
            } else {
                clt$clearInventorySnapshot();
            }
        } catch (Throwable t) {
            clt$clearInventorySnapshot();
            throw t;
        }
    }

    @Inject(method = "read", at = @At("RETURN"), remap = false)
    private void clt$clearSnapshotOnRead(
            CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        clt$clearInventorySnapshot();
    }

    @Inject(method = "invalidate", at = @At("HEAD"), remap = false)
    private void clt$clearSnapshotOnInvalidate(CallbackInfo ci) {
        clt$clearInventorySnapshot();
    }

    @WrapOperation(
            method = "submitNewArrivals",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos clt$cachedRelativeInSubmitNewArrivals(
            BlockPos pos, Direction dir, Operation<BlockPos> original) {
        if (!AblationFlags.ENABLE_L2 || !ServerConfig.getEnableLazyTick() || pos != this.worldPosition) {
            return original.call(pos, dir);
        }
        BlockPos[] cache = this.clt$neighborPos;
        if (cache == null) {
            cache = new BlockPos[6];
            this.clt$neighborPos = cache;
        }
        int idx = dir.ordinal();
        BlockPos cached = cache[idx];
        if (cached == null) {
            cached = original.call(pos, dir);
            cache[idx] = cached;
        }
        return cached;
    }

    @WrapOperation(
            method = "submitNewArrivals",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/logistics/packagerLink/GlobalLogisticsManager;hasQueuedPromises(Ljava/util/UUID;)Z"
            ),
            remap = false
    )
    private boolean clt$fastHasItemPromisesInSubmitNewArrivals(
            GlobalLogisticsManager manager, UUID freqId, Operation<Boolean> original) {
        if (!AblationFlags.ENABLE_L2 || !ServerConfig.getEnableLazyTick()) {
            return original.call(manager, freqId);
        }
        RequestPromiseQueue queue = manager.getQueuedPromises(freqId);
        return queue != null && !((ICltPromiseQueue) queue).clt$isItemPromisesEmpty();
    }

    @WrapOperation(
            method = "submitNewArrivals",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/Set;add(Ljava/lang/Object;)Z"
            ),
            remap = false
    )
    private boolean clt$skipEmptyPromiseQueueInSubmitNewArrivals(
            Set<Object> set, Object element, Operation<Boolean> original) {
        if (AblationFlags.ENABLE_L2 && ServerConfig.getEnableLazyTick()
                && element instanceof ICltPromiseQueue queue
                && queue.clt$isItemPromisesEmpty()) {
            return false;
        }
        return original.call(set, element);
    }

    @Unique
    private boolean clt$matchesInventorySnapshot(IItemHandler inv) {
        if (this.clt$snapValid
                && (this.clt$snapshotOwner == null || this.clt$snapshotOwner != this.availableItems)) {
            clt$clearInventorySnapshot();
        }
        if (!this.clt$snapValid) {
            return false;
        }
        if (this.clt$inMatch) {
            clt$clearInventorySnapshot();
            return false;
        }
        int epoch = this.clt$scanEpoch;
        InventorySummary owner = this.clt$snapshotOwner;
        this.clt$inMatch = true;
        try {
            int slots = inv.getSlots();
            if (this.clt$scanEpoch != epoch || !this.clt$snapValid || this.availableItems != owner) {
                clt$clearInventorySnapshot();
                return false;
            }
            ItemStack[] arr = this.clt$snapStacks;
            if (slots != this.clt$snapSlotCount || slots < 1 || slots > CLT$MAX_SNAPSHOT_SLOTS
                    || arr == null || arr.length < slots) {
                this.clt$snapValid = false;
                this.clt$snapshotOwner = null;
                return false;
            }
            for (int i = 0; i < slots; i++) {
                ItemStack live = inv.getStackInSlot(i);
                if (this.clt$scanEpoch != epoch || !this.clt$snapValid || this.availableItems != owner) {
                    clt$clearInventorySnapshot();
                    return false;
                }
                ItemStack snap = arr[i];
                if (live == null || live.isEmpty()) {
                    if (snap != null && !snap.isEmpty()) {
                        this.clt$snapValid = false;
                        this.clt$snapshotOwner = null;
                        return false;
                    }
                } else {
                    if (snap == null || snap.isEmpty()
                            || live.getCount() != snap.getCount()
                            || !ItemStack.isSameItemSameComponents(live, snap)) {
                        this.clt$snapValid = false;
                        this.clt$snapshotOwner = null;
                        return false;
                    }
                }
            }
            return owner == this.availableItems;
        } catch (Throwable t) {
            clt$clearInventorySnapshot();
            throw t;
        } finally {
            this.clt$inMatch = false;
        }
    }

    @Unique
    private void clt$clearInventorySnapshot() {
        this.clt$scanEpoch++;
        this.clt$scanInv = null;
        this.clt$scanExpectedSlots = 0;
        this.clt$scanSeen = 0;
        this.clt$snapValid = false;
        this.clt$snapPending = false;
        this.clt$snapSlotCount = 0;
        this.clt$snapStacks = null;
        this.clt$snapshotOwner = null;
    }
}
