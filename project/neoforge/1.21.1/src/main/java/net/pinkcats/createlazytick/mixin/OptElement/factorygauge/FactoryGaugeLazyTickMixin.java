package net.pinkcats.createlazytick.mixin.OptElement.factorygauge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.Create;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelPosition;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.packagerLink.RequestPromiseQueue;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomBehaviourTick;
import net.pinkcats.createlazytick.bridge.Create.ICltPromiseQueue;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.UUID;

@Mixin(value = FactoryPanelBehaviour.class, remap = false)
public abstract class FactoryGaugeLazyTickMixin implements ICltCustomBehaviourTick {

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("tick").getDeclaringClass() == FactoryPanelBehaviour.class;
            } catch (NoSuchMethodException e) {
                return Boolean.FALSE;
            }
        }
    };

    @Shadow(remap = false) public boolean satisfied;
    @Shadow(remap = false) public boolean promisedSatisfied;
    @Shadow(remap = false) public boolean waitingForNetwork;
    @Shadow(remap = false) public boolean forceClearPromises;
    @Shadow(remap = false) public boolean redstonePowered;
    @Shadow(remap = false) public boolean active;
    @Shadow(remap = false) public UUID network;
    @Shadow(remap = false) public int timer;
    @Shadow(remap = false) private int lastReportedUnloadedLinks;
    @Shadow(remap = false) private int lastReportedPromises;
    @Shadow(remap = false) public abstract FactoryPanelBlockEntity panelBE();
    @Shadow(remap = false) public Map<?, ?> targetedBy;
    @Shadow(remap = false) public Map<?, ?> targetedByLinks;
    @Shadow(remap = false) public RequestPromiseQueue restockerPromises;
    @Shadow(remap = false)
    private int getConfigRequestIntervalInTicks() {
        throw new AssertionError();
    }

    // Standalone display-gauge backoff (existing CLT behavior)
    @Unique private int createLazyTick$stableInterval = 1;
    @Unique private int createLazyTick$skippedChecks;
    @Unique private UUID clt$delayNetwork;
    @Unique private ItemStack clt$delayFilterRef;
    @Unique private boolean clt$delayUpTo;
    @Unique private int clt$delayTargetAmount;

    // Zero-latency InventorySummary identity memoization (applies to ALL active non-restocker gauges
    // with no active promises, matching full ItemStack components).
    @Unique private InventorySummary clt$lastSummary;
    @Unique private UUID clt$lastNetwork;
    @Unique private ItemStack clt$lastFilterStack = ItemStack.EMPTY;
    @Unique private boolean clt$lastUpTo;
    @Unique private int clt$lastTargetAmount;
    @Unique private int clt$unloadedCheckCooldown;
    @Unique private boolean clt$targetedByDirty = true;
    @Unique private int clt$lastTargetedBySize = -1;

    @Inject(
            method = "read(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;Z)V",
            at = @At("HEAD"),
            remap = false
    )
    private void clt$invalidateOnRead(
            CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        clt$resetCachedState();
    }

    @Inject(method = "disable()V", at = @At("HEAD"), remap = false)
    private void clt$invalidateOnDisable(CallbackInfo ci) {
        clt$resetCachedState();
    }

    @Inject(
            method = "addConnection(Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelPosition;)V",
            at = @At("RETURN"),
            remap = false
    )
    private void clt$markTargetedByDirtyOnAdd(FactoryPanelPosition fromPos, CallbackInfo ci) {
        this.clt$targetedByDirty = true;
    }

    @Inject(
            method = "setFilter(Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("RETURN"),
            remap = false
    )
    private void clt$invalidateOnSetFilter(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            clt$resetCachedState();
        }
    }

    @Inject(
            method = "setValueSettings(Lnet/minecraft/world/entity/player/Player;Lcom/simibubi/create/foundation/blockEntity/behaviour/ValueSettingsBehaviour$ValueSettings;Z)V",
            at = @At("TAIL"),
            remap = false
    )
    private void clt$invalidateOnSetValueSettings(
            Player player, ValueSettingsBehaviour.ValueSettings settings, boolean ctrlDown, CallbackInfo ci) {
        clt$resetCachedState();
    }

    @Inject(method = "setNetwork(Ljava/util/UUID;)V", at = @At("TAIL"), remap = false)
    private void clt$invalidateOnSetNetwork(UUID network, CallbackInfo ci) {
        clt$resetCachedState();
    }

    @Inject(method = "enable()V", at = @At("HEAD"), remap = false)
    private void clt$invalidateOnEnable(CallbackInfo ci) {
        clt$resetCachedState();
    }

    @Inject(
            method = "moveTo(Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelPosition;Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At("TAIL"),
            remap = false
    )
    private void clt$invalidateOnMoveTo(FactoryPanelPosition newPos, ServerPlayer player, CallbackInfo ci) {
        clt$resetCachedState();
    }

    @Unique
    private void clt$resetCachedState() {
        this.clt$lastSummary = null;
        this.clt$lastNetwork = null;
        this.clt$lastFilterStack = ItemStack.EMPTY;
        this.clt$unloadedCheckCooldown = 0;
        this.clt$targetedByDirty = true;
        this.clt$lastTargetedBySize = -1;
        createLazyTick$resetMonitorDelay();
    }

    @Override
    public boolean clt$tryCustomBehaviourTick() {
        if (AblationFlags.ENABLE_L2
                && !this.active
                && ServerConfig.getEnableLazyTick()
                && ServerConfig.getEnableLazyFactoryGauge()
                && CLT$SAME_TICK_CLASS.get(this.getClass())) {
            SmartBlockEntity be = panelBE();
            Level level = be != null ? be.getLevel() : null;
            if (level != null && !level.isClientSide && !be.isVirtual()) {
                return true;
            }
        }
        return false;
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBehaviour;tickStorageMonitor()V"
            ),
            remap = false
    )
    private void clt$gateTickStorageMonitor(FactoryPanelBehaviour self, Operation<Void> original) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyFactoryGauge()) {
            original.call(self);
            return;
        }
        FactoryPanelBlockEntity be = panelBE();
        Level level = be != null ? be.getLevel() : null;
        if (level == null || level.isClientSide || be.isVirtual()) {
            original.call(self);
            return;
        }

        // Fast path 1: standalone display-gauge exponential backoff (existing CLT contract)
        if (createLazyTick$canDelayMonitor()) {
            if (createLazyTick$skippedChecks > 0) {
                FilteringBehaviour current = (FilteringBehaviour) (Object) this;
                if (this.network == this.clt$delayNetwork
                        && current.getFilter() == this.clt$delayFilterRef
                        && current.upTo == this.clt$delayUpTo
                        && current.getAmount() == this.clt$delayTargetAmount) {
                    createLazyTick$skippedChecks--;
                    return;
                }
                clt$resetCachedState();
            }
        } else {
            createLazyTick$resetMonitorDelay();
        }

        // Fast path 2: Zero-latency InventorySummary identity memoization for non-restocker gauges.
        // LogisticsManager.SUMMARIES is a 20-tick TickBasedCache; when it returns the exact same
        // InventorySummary instance and no promises/filter/config changed, storage level is identical.
        if (AblationFlags.ENABLE_L2
                && !be.restocker
                && !this.forceClearPromises
                && this.lastReportedUnloadedLinks == 0
                && this.lastReportedPromises == 0
                && this.network != null
                && this.network.equals(this.clt$lastNetwork)
                && this.clt$unloadedCheckCooldown > 0) {
            FilteringBehaviour filtering = (FilteringBehaviour) (Object) this;
            ItemStack filter = filtering.getFilter();
            if (filter.getCount() == this.clt$lastFilterStack.getCount()
                    && ItemStack.isSameItemSameComponents(filter, this.clt$lastFilterStack)
                    && filtering.upTo == this.clt$lastUpTo
                    && filtering.getAmount() == this.clt$lastTargetAmount) {
                RequestPromiseQueue promises = Create.LOGISTICS.getQueuedPromises(this.network);
                if (promises == null || ((ICltPromiseQueue) promises).clt$isItemPromisesEmpty()) {
                    InventorySummary cached = LogisticsManager.SUMMARIES.getIfPresent(this.network);
                    if (cached != null && cached == this.clt$lastSummary && self.getUnloadedLinks() == 0) {
                        this.clt$unloadedCheckCooldown--;
                        return;
                    }
                }
            }
        }

        original.call(self);

        // Record post-monitor snapshot for next tick's zero-latency check
        if (!be.restocker && this.network != null && this.lastReportedUnloadedLinks == 0) {
            InventorySummary after = LogisticsManager.SUMMARIES.getIfPresent(this.network);
            if (after != null) {
                FilteringBehaviour filtering = (FilteringBehaviour) (Object) this;
                ItemStack filter = filtering.getFilter();
                this.clt$lastSummary = after;
                this.clt$lastNetwork = this.network;
                if (filter.getCount() != this.clt$lastFilterStack.getCount()
                        || !ItemStack.isSameItemSameComponents(filter, this.clt$lastFilterStack)) {
                    this.clt$lastFilterStack = filter.copy();
                }
                this.clt$lastUpTo = filtering.upTo;
                this.clt$lastTargetAmount = filtering.getAmount();
                this.clt$unloadedCheckCooldown = 20;
            } else {
                this.clt$lastSummary = null;
            }
        } else {
            this.clt$lastSummary = null;
        }

        if (createLazyTick$canDelayMonitor()) {
            FilteringBehaviour current = (FilteringBehaviour) (Object) this;
            this.clt$delayNetwork = this.network;
            this.clt$delayFilterRef = current.getFilter();
            this.clt$delayUpTo = current.upTo;
            this.clt$delayTargetAmount = current.getAmount();
            int maxInterval = ServerConfig.getFactoryGaugeStableDelayMax();
            createLazyTick$stableInterval = createLazyTick$stableInterval >= maxInterval - createLazyTick$stableInterval
                    ? maxInterval
                    : createLazyTick$stableInterval * 2;
            createLazyTick$skippedChecks = createLazyTick$stableInterval - 1;
        } else {
            createLazyTick$resetMonitorDelay();
        }
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBehaviour;tickRequests()V"
            ),
            remap = false
    )
    private void clt$gateTickRequests(FactoryPanelBehaviour self, Operation<Void> original) {
        if (!AblationFlags.ENABLE_L2
                || !ServerConfig.getEnableLazyTick()
                || !ServerConfig.getEnableLazyFactoryGauge()) {
            original.call(self);
            return;
        }
        FactoryPanelBlockEntity be = panelBE();
        if (be == null) {
            original.call(self);
            return;
        }
        boolean restocker = be.restocker;
        int targetedSize = this.targetedBy.size();
        if (targetedSize == 0) {
            this.clt$targetedByDirty = false;
            this.clt$lastTargetedBySize = 0;
            if (!restocker) {
                return;
            }
        } else if (this.clt$targetedByDirty || targetedSize != this.clt$lastTargetedBySize) {
            // One-tick pass lets Deployer resolve and persist link modes (e.g. STOCK_CONNECTION)
            // after load or connection changes while keeping steady-state ticks zero-alloc.
            this.clt$targetedByDirty = false;
            this.clt$lastTargetedBySize = targetedSize;
            original.call(self);
            return;
        }
        if (this.satisfied || this.promisedSatisfied || this.waitingForNetwork || this.redstonePowered) {
            if (restocker && this.restockerPromises != null) {
                this.restockerPromises.tick();
            }
            return;
        }
        if (this.timer > 0) {
            if (restocker && this.restockerPromises != null) {
                this.restockerPromises.tick();
            }
            int interval = getConfigRequestIntervalInTicks();
            if (this.timer > interval) {
                this.timer = interval;
            }
            this.timer--;
            return;
        }
        original.call(self);
    }

    @WrapOperation(
            method = "lazyTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBehaviour;checkForRedstoneInput()V"
            ),
            remap = false
    )
    private void clt$gateCheckForRedstoneInput(FactoryPanelBehaviour self, Operation<Void> original) {
        if (AblationFlags.ENABLE_L2
                && ServerConfig.getEnableLazyTick() && ServerConfig.getEnableLazyFactoryGauge()) {
            if (!this.active) {
                return;
            }
            if (this.targetedByLinks.isEmpty() && !this.redstonePowered) {
                return;
            }
        }
        original.call(self);
    }

    @Unique
    private boolean createLazyTick$canDelayMonitor() {
        return ServerConfig.getEnableLazyTick()
                && ServerConfig.getEnableLazyFactoryGauge()
                && active
                && !panelBE().restocker
                && !forceClearPromises
                && !redstonePowered
                && !waitingForNetwork
                && lastReportedUnloadedLinks == 0
                && satisfied
                && promisedSatisfied
                && targetedBy.isEmpty()
                && targetedByLinks.isEmpty()
                && !((FilteringBehaviour) (Object) this).getFilter().isEmpty();
    }

    @Unique
    private void createLazyTick$resetMonitorDelay() {
        createLazyTick$stableInterval = 1;
        createLazyTick$skippedChecks = 0;
        this.clt$delayNetwork = null;
        this.clt$delayFilterRef = null;
    }
}
