package net.pinkcats.createlazytick.mixin.OptElement.factorygauge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelPosition;
import com.simibubi.create.content.logistics.packagerLink.RequestPromiseQueue;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.pinkcats.createlazytick.bridge.Create.CltHooks;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(value = FactoryPanelBehaviour.class, remap = false)
public abstract class FactoryGaugeLazyTickMixin implements CltHooks.CustomBehaviourTick {

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try { return type.getMethod("tick").getDeclaringClass() == FactoryPanelBehaviour.class; }
            catch (NoSuchMethodException e) { return Boolean.FALSE; }
        }
    };

    @Shadow(remap = false) public int timer;
    @Shadow(remap = false) public RequestPromiseQueue restockerPromises;
    @Shadow(remap = false) private int getConfigRequestIntervalInTicks() { throw new AssertionError(); }
    @Unique private boolean clt$targetedByDirty = true;
    @Unique private int clt$lastTargetedBySize = -1;

    @Inject(method = "read(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;Z)V", at = @At("HEAD"), remap = false)
    private void clt$markDirtyOnRead(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.clt$targetedByDirty = true;
    }

    @Inject(method = "addConnection(Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelPosition;)V", at = @At("RETURN"), remap = false)
    private void clt$markDirtyOnAdd(FactoryPanelPosition fromPos, CallbackInfo ci) {
        this.clt$targetedByDirty = true;
    }

    @Override
    public boolean clt$tryCustomBehaviourTick() {
        if (!this.active && ServerConfig.getEnableLazyTick() && ServerConfig.getEnableLazyFactoryGauge()
                && CLT$SAME_TICK_CLASS.get(this.getClass())) {
            SmartBlockEntity be = panelBE();
            Level level = be != null ? be.getLevel() : null;
            return level != null && !level.isClientSide && !be.isVirtual();
        }
        return false;
    }

    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBehaviour;tickRequests()V"),
            remap = false
    )
    private void clt$gateTickRequests(FactoryPanelBehaviour self, Operation<Void> original) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyFactoryGauge()) {
            original.call(self);
            return;
        }
        FactoryPanelBlockEntity be = panelBE();
        if (be == null) { original.call(self); return; }
        boolean restocker = be.restocker;
        int targetedSize = this.targetedBy.size();
        if (targetedSize == 0) {
            this.clt$targetedByDirty = false;
            this.clt$lastTargetedBySize = 0;
            if (!restocker) return;
        } else if (this.clt$targetedByDirty || targetedSize != this.clt$lastTargetedBySize) {
            this.clt$targetedByDirty = false;
            this.clt$lastTargetedBySize = targetedSize;
            original.call(self);
            return;
        }
        if (this.satisfied || this.promisedSatisfied || this.waitingForNetwork || this.redstonePowered) {
            if (restocker && this.restockerPromises != null) this.restockerPromises.tick();
            return;
        }
        if (this.timer > 0) {
            if (restocker && this.restockerPromises != null) this.restockerPromises.tick();
            int interval = getConfigRequestIntervalInTicks();
            if (this.timer > interval) this.timer = interval;
            this.timer--;
            return;
        }
        original.call(self);
    }

    @WrapOperation(
            method = "lazyTick",
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/logistics/factoryBoard/FactoryPanelBehaviour;checkForRedstoneInput()V"),
            remap = false
    )
    private void clt$gateCheckForRedstoneInput(FactoryPanelBehaviour self, Operation<Void> original) {
        if (ServerConfig.getEnableLazyTick() && ServerConfig.getEnableLazyFactoryGauge()
                && (!this.active || (this.targetedByLinks.isEmpty() && !this.redstonePowered))) {
            return;
        }
        original.call(self);
    }

    @Shadow(remap = false) public boolean satisfied;
    @Shadow(remap = false) public boolean promisedSatisfied;
    @Shadow(remap = false) public boolean waitingForNetwork;
    @Shadow(remap = false) public boolean forceClearPromises;
    @Shadow(remap = false) public boolean redstonePowered;
    @Shadow(remap = false) public boolean active;
    @Shadow(remap = false) private int lastReportedUnloadedLinks;
    @Shadow(remap = false) public abstract FactoryPanelBlockEntity panelBE();
    @Shadow(remap = false) public Map<?, ?> targetedBy;
    @Shadow(remap = false) public Map<?, ?> targetedByLinks;

    @Unique private int createLazyTick$stableInterval = 1;
    @Unique private int createLazyTick$skippedChecks;

    @Inject(method = "tickStorageMonitor", at = @At("HEAD"), cancellable = true, remap = false)
    private void createLazyTick$skipRepeatedStableMonitor(CallbackInfo ci) {
        if (!createLazyTick$canDelayMonitor()) {
            createLazyTick$resetMonitorDelay();
            return;
        }

        if (createLazyTick$skippedChecks > 0) {
            createLazyTick$skippedChecks--;
            ci.cancel();
        }
    }

    @Inject(method = "tickStorageMonitor", at = @At("RETURN"), remap = false)
    private void createLazyTick$backOffAfterStableMonitor(CallbackInfo ci) {
        if (!createLazyTick$canDelayMonitor()) {
            createLazyTick$resetMonitorDelay();
            return;
        }

        int maxInterval = ServerConfig.getFactoryGaugeStableDelayMax();
        createLazyTick$stableInterval = createLazyTick$stableInterval >= maxInterval - createLazyTick$stableInterval
            ? maxInterval
            : createLazyTick$stableInterval * 2;
        createLazyTick$skippedChecks = createLazyTick$stableInterval - 1;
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
    }
}
