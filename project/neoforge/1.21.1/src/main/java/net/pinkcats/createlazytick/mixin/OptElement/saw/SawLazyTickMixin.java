package net.pinkcats.createlazytick.mixin.OptElement.saw;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.saw.SawBlock;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.pinkcats.createlazytick.adaptive.saw.SawFrequencyFunction;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.diag.DiagnosticLog;
import net.pinkcats.createlazytick.bridge.Create.ICltFastEmpty;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.NetworkSyncHelper;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SawBlockEntity.class, remap = false)
public abstract class SawLazyTickMixin extends KineticBlockEntity implements ISmartBlockEntityControl {

    @Unique
    private static final Vec3 CLT$VEC_POS_X = new Vec3(1, 0, 0);
    @Unique
    private static final Vec3 CLT$VEC_NEG_X = new Vec3(-1, 0, 0);
    @Unique
    private static final Vec3 CLT$VEC_POS_Z = new Vec3(0, 0, 1);
    @Unique
    private static final Vec3 CLT$VEC_NEG_Z = new Vec3(0, 0, -1);

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_MOVEMENT_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("getItemMovementVec").getDeclaringClass() == SawBlockEntity.class;
            } catch (NoSuchMethodException e) {
                return Boolean.FALSE;
            }
        }
    };

    @Shadow(remap = false)
    public ProcessingInventory inventory;

    @Unique
    private int createLazyTick$sawTick = 0;

    @Unique
    private boolean createLazyTick$inventoryChanged = false;

    @Unique
    private boolean createLazyTick$outputAttempted = false;

    @Unique
    private boolean createLazyTick$allowNextOutputAttempt = true;

    @Unique
    private SawFrequencyFunction.State createLazyTick$adaptiveSchedule = SawFrequencyFunction.State.initial();

    @Unique
    private int createLazyTick$idleInputTick = 0;

    @Unique
    private SawFrequencyFunction.State createLazyTick$inputSchedule = SawFrequencyFunction.State.initial();

    @Unique
    private boolean clt$isInventoryEmpty() {
        return this.inventory instanceof ICltFastEmpty fast
                ? fast.clt$isEmptyFast()
                : this.inventory.isEmpty();
    }

    @Unique
    private void createLazyTick$resetDelayTick() {
        createLazyTick$sawTick = 0;
        LazyTickLogic.setIntervalSafe(this, 1);
    }

    @Unique
    private void createLazyTick$applyBackoff() {
        createLazyTick$sawTick = 0;
        int maxInterval = ServerConfig.getSawDelayMax();
        createLazyTick$adaptiveSchedule = SawFrequencyFunction.onRetryFailure(createLazyTick$adaptiveSchedule, maxInterval);
        int nextInterval = SawFrequencyFunction.nextProbeInterval(
                createLazyTick$adaptiveSchedule, level.getGameTime(), maxInterval, 2);
        LazyTickLogic.setIntervalSafe(this, nextInterval);
        if (ServerConfig.getEnableDebugLog()) {
            DiagnosticLog.saw(DiagnosticLog.Event.SAW_OUTPUT_BACKOFF, "pos=" + worldPosition.toShortString() + " interval=" + nextInterval);
        }
    }

    @Unique
    private void createLazyTick$wakeForInput() {
        createLazyTick$idleInputTick = 0;
        int currentInterval = this.createLazyTick$getCurrentSuperTick();
        createLazyTick$inputSchedule = SawFrequencyFunction.onInputArrival(
                createLazyTick$inputSchedule, level.getGameTime(), ServerConfig.getSawDelayMax(), currentInterval);
        createLazyTick$sawTick = 0;
        LazyTickLogic.setIntervalSafe(this, SawFrequencyFunction.reduceAfterInput(currentInterval));
        if (ServerConfig.getEnableDebugLog()) {
            DiagnosticLog.saw(DiagnosticLog.Event.SAW_INPUT_WAKE,
                    "pos=" + worldPosition.toShortString() + " from=" + currentInterval + " to=" + this.createLazyTick$getCurrentSuperTick());
        }
    }

    public SawLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    public void tick_Head(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazySaw()) return;
        if (level == null || level.isClientSide) return;

        NetworkSyncHelper.createLazyTick$syncPacketData(this,
                this.level, this.worldPosition, this.createLazyTick$getCurrentSuperTick(), ServerConfig.getSawDelayMax());

        createLazyTick$inventoryChanged = false;
        createLazyTick$outputAttempted = false;
        if (clt$isInventoryEmpty()) {
            int emptyResetTicks = (int) Math.min(Integer.MAX_VALUE, (long) ServerConfig.getSawDelayMax() * 2L);
            createLazyTick$adaptiveSchedule = SawFrequencyFunction.expireAfterEmptyIdle(
                    createLazyTick$adaptiveSchedule, level.getGameTime(), emptyResetTicks);
        }
    }

    /**
     * The saw's own processing countdown must stay per-tick, but a top-facing saw with no input
     * has no work to perform after its base tick.  {@code start(ItemStack)} below is the wake-up
     * edge for belt, capability, and entity input.
     */
    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/saw/SawBlockEntity;canProcess()Z"
            ),
            remap = false
    )
    private boolean createLazyTick$gateEmptyInputIdle(SawBlockEntity self, Operation<Boolean> original) {
        boolean can = original.call(self);
        if (!can || !ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazySaw()) {
            return can;
        }
        if (level == null || level.isClientSide) {
            return true;
        }
        if (!clt$isInventoryEmpty()) {
            createLazyTick$idleInputTick = 0;
            return true;
        }
        createLazyTick$idleInputTick++;
        if (createLazyTick$idleInputTick < this.createLazyTick$getCurrentSuperTick()) {
            return false;
        }
        createLazyTick$idleInputTick = 0;
        int maxInterval = ServerConfig.getSawDelayMax();
        createLazyTick$inputSchedule = SawFrequencyFunction.onIdleProbe(createLazyTick$inputSchedule, maxInterval);
        int nextInterval = SawFrequencyFunction.nextInputProbeInterval(
                createLazyTick$inputSchedule, level.getGameTime(), maxInterval, 2);
        LazyTickLogic.setIntervalSafe(this, nextInterval);
        if (ServerConfig.getEnableDebugLog()) {
            DiagnosticLog.saw(DiagnosticLog.Event.SAW_IDLE_PROBE, "pos=" + worldPosition.toShortString() + " interval=" + nextInterval);
        }
        return true;
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/saw/SawBlockEntity;getItemMovementVec()Lnet/minecraft/world/phys/Vec3;"
            ),
            remap = false
    )
    private Vec3 clt$cachedItemMovementVec(SawBlockEntity self, Operation<Vec3> original) {
        if (ServerConfig.getEnableLazyTick() && CLT$SAME_MOVEMENT_CLASS.get(self.getClass())) {
            BlockState state = this.getBlockState();
            if (state.hasProperty(SawBlock.AXIS_ALONG_FIRST_COORDINATE)) {
                boolean alongX = !state.getValue(SawBlock.AXIS_ALONG_FIRST_COORDINATE);
                boolean neg = this.getSpeed() < 0;
                if (alongX) {
                    return neg ? CLT$VEC_NEG_X : CLT$VEC_POS_X;
                }
                return neg ? CLT$VEC_POS_Z : CLT$VEC_NEG_Z;
            }
        }
        return original.call(self);
    }

    @Inject(method = "start", remap = false, at = @At("HEAD"))
    public void createLazyTick$wakeOnInput(ItemStack inserted, CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazySaw()) return;
        if (level == null || level.isClientSide) return;
        createLazyTick$wakeForInput();
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "FIELD",
                    target = "Lcom/simibubi/create/content/processing/recipe/ProcessingInventory;remainingTime:F",
                    opcode = Opcodes.GETFIELD,
                    ordinal = 4
            ),
            remap = false
    )
    private float createLazyTick$gateBlockedOutputRetry(ProcessingInventory inv, Operation<Float> original) {
        float rem = original.call(inv);
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazySaw()) {
            return rem;
        }
        if (level == null || level.isClientSide) {
            return rem;
        }
        if (rem > 0) {
            createLazyTick$sawTick = 0;
            createLazyTick$allowNextOutputAttempt = true;
            return rem;
        }
        if (clt$isInventoryEmpty()) {
            createLazyTick$sawTick = 0;
            return rem;
        }
        if (createLazyTick$allowNextOutputAttempt) {
            createLazyTick$allowNextOutputAttempt = false;
            createLazyTick$sawTick = 0;
            createLazyTick$outputAttempted = true;
            if (ServerConfig.getEnableDebugLog()) {
                DiagnosticLog.saw(DiagnosticLog.Event.SAW_OUTPUT_ATTEMPT, "pos=" + worldPosition.toShortString() + " kind=initial");
            }
            return rem;
        }
        createLazyTick$sawTick++;
        int retryInterval = this.createLazyTick$getCurrentSuperTick();
        if (!this.createLazyTick$isDelayForced()) {
            int minimum = ServerConfig.getSawBlockedOutputRetryMin();
            if (minimum > retryInterval) {
                int dynamicPercent = this.createLazyTick$getDynamicValue();
                if (dynamicPercent <= 0) dynamicPercent = 100;
                int dynamicMax = Math.max(1, (int) (ServerConfig.getSawDelayMax() * (dynamicPercent / 100.0f)));
                retryInterval = Math.max(retryInterval, Math.min(minimum, dynamicMax));
            }
        }
        if (createLazyTick$sawTick < retryInterval) {
            // Create has already decremented the timer. Keep the completed output pending,
            // rather than leaving -1 (Create's unstarted sentinel) on a slow saw.
            inv.remainingTime = 0;
            return 1.0f;
        }
        createLazyTick$sawTick = 0;
        createLazyTick$outputAttempted = true;
        if (ServerConfig.getEnableDebugLog()) {
            DiagnosticLog.saw(DiagnosticLog.Event.SAW_OUTPUT_ATTEMPT, "pos=" + worldPosition.toShortString() + " kind=retry");
        }
        return rem;
    }

    @Inject(method = "tick", remap = false, at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/processing/recipe/ProcessingInventory;setStackInSlot(ILnet/minecraft/world/item/ItemStack;)V"))
    public void createLazyTick$onInventoryChange(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazySaw()) return;
        if (level == null || level.isClientSide) return;

        createLazyTick$inventoryChanged = true;
        if (createLazyTick$outputAttempted) {
            createLazyTick$adaptiveSchedule = SawFrequencyFunction.onOutputSuccess(
                    createLazyTick$adaptiveSchedule, level.getGameTime(), ServerConfig.getSawDelayMax());
            if (ServerConfig.getEnableDebugLog()) {
                DiagnosticLog.saw(DiagnosticLog.Event.SAW_OUTPUT_SUCCESS,
                        "pos=" + worldPosition.toShortString() + " interval=" + this.createLazyTick$getCurrentSuperTick());
            }
        }
        createLazyTick$sawTick = 0;
    }

    @Inject(method = "tick", at = @At("RETURN"), remap = false)
    public void createLazyTick$onOutputFail(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazySaw()) return;
        if (level == null || level.isClientSide) return;

        if (createLazyTick$outputAttempted && inventory.remainingTime == 0 && !clt$isInventoryEmpty()
                && !createLazyTick$inventoryChanged)
            createLazyTick$applyBackoff();
    }

}
