package net.pinkcats.createlazytick.mixin.OptElement.funnel;

import net.pinkcats.createlazytick.Gui.mes;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomTick;
import net.pinkcats.createlazytick.bridge.Create.ICltSleepable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartInitialized;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.bridge.Funnel;
import net.pinkcats.createlazytick.helper.NetworkSyncHelper;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.deployer.DeployerItemHandler;
import com.simibubi.create.content.logistics.funnel.*;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryTrackerBehaviour;
import com.simibubi.create.foundation.item.ItemHelper;
import net.createmod.catnip.animation.LerpedFloat;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.util.SmartLazyTickStateHelper;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.lang.ref.WeakReference;


@Mixin(value = FunnelBlockEntity.class, remap = false)
public abstract class FunnelLazyTickMixin extends SmartBlockEntity implements IHaveHoveringInformation, ICltSleepable, ICltCustomTick {

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("tick").getDeclaringClass() == FunnelBlockEntity.class;
            } catch (NoSuchMethodException e) {
                return Boolean.FALSE;
            }
        }
    };

    @Unique
    private int clt$sleepTicksRemaining = 0;

    @Unique
    private boolean clt$sleepCountsDelay = false;

    @Unique
    private BlockState clt$sleepBlockState = null;

    @Override
    public boolean clt$trySkipServerTick(Level level, BlockPos pos, BlockState state) {
        if (!ServerConfig.getEnableLazyFunnel() || !((ICltSmartInitialized) this).clt$isInitialized()) {
            this.clt$sleepTicksRemaining = 0;
            return false;
        }
        if (this.clt$sleepTicksRemaining > 0 && state == this.clt$sleepBlockState) {
            this.clt$sleepTicksRemaining--;
            if (this.clt$sleepCountsDelay) {
                this.CLT$FunnelDelayTick++;
            }
            return true;
        }
        this.clt$sleepTicksRemaining = 0;
        return false;
    }

    @Shadow
    LerpedFloat flap;

    @Shadow
    private InvManipulationBehaviour invManipulation;

    @Shadow
    private VersionedInventoryTrackerBehaviour invVersionTracker;


    public FunnelLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Shadow
    public abstract void flap(boolean inward);

    @Shadow
    protected abstract void activateExtractor();


    @Shadow
    public abstract int getAmountToExtract();

    @Shadow
    public abstract ItemHelper.ExtractionCountMode getModeToExtract();

    @Shadow
    public abstract void onTransfer(ItemStack stack);

    @Unique
    private static boolean createLazyTick$hasWarned = false;

    @Unique
    private String createLazyTick$buildIncompatibleSkipMessage() {
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(this.getBlockState().getBlock());
        String dimension = this.level != null ? this.level.dimension().location().toString() : "unknown";
        return "[FunnelLazyTickMixin] Incompatible block entity detected; CLT will skip lazy tick handling and fall back to vanilla logic. "
                + "class=" + this.getClass().getName()
                + ", blockId=" + (blockId != null ? blockId : "unknown")
                + ", pos=" + this.worldPosition
                + ", dimension=" + dimension;
    }

    @Unique
    private BlockPos createLazyTick$belowPos;

    @Unique
    private WeakReference<BeltBlockEntity> clt$cachedBelowBelt;

    @Unique
    private BeltBlockEntity clt$getBelowBelt() {
        BlockPos below = createLazyTick$getBelowPos();
        if (AblationFlags.ENABLE_P3_FAST_PATHS && this.level != null && !this.level.isClientSide) {
            WeakReference<BeltBlockEntity> ref = this.clt$cachedBelowBelt;
            if (ref != null) {
                BeltBlockEntity cached = ref.get();
                if (cached != null
                        && !cached.isRemoved()
                        && !cached.isChunkUnloaded()
                        && cached.getLevel() == this.level
                        && below.equals(cached.getBlockPos())) {
                    return cached;
                }
                this.clt$cachedBelowBelt = null;
            }
            BeltBlockEntity resolved = BeltHelper.getSegmentBE(this.level, below);
            if (resolved != null && !resolved.isRemoved() && !resolved.isChunkUnloaded()) {
                this.clt$cachedBelowBelt = new WeakReference<>(resolved);
            }
            return resolved;
        }
        return BeltHelper.getSegmentBE(this.level, below);
    }

    @Unique
    private BlockPos createLazyTick$getBelowPos() {
        BlockPos p = this.createLazyTick$belowPos;
        if (p == null) {
            p = this.worldPosition.below();
            this.createLazyTick$belowPos = p;
        }
        return p;
    }

    @Unique
    public Funnel.Mode determineCurrentMode() {
        BlockState state = getBlockState();
        if (!FunnelBlock.isFunnel(state))
            return Funnel.Mode.INVALID;
        if (state.hasProperty(BlockStateProperties.POWERED) && state.getValue(BlockStateProperties.POWERED))
            return Funnel.Mode.PAUSED;
        if (state.getBlock() instanceof BeltFunnelBlock) {
            BeltFunnelBlock.Shape shape = state.getValue(BeltFunnelBlock.SHAPE);
            if (shape == BeltFunnelBlock.Shape.PULLING)
                return Funnel.Mode.TAKING_FROM_BELT;
            if (shape == BeltFunnelBlock.Shape.PUSHING)
                return Funnel.Mode.PUSHING_TO_BELT;

            BeltBlockEntity belt = clt$getBelowBelt();
            if (belt != null)
                return belt.getMovementFacing() == state.getValue(BeltFunnelBlock.HORIZONTAL_FACING)
                        ? Funnel.Mode.PUSHING_TO_BELT
                        : Funnel.Mode.TAKING_FROM_BELT;
            return Funnel.Mode.INVALID;
        }
        if (state.getBlock() instanceof FunnelBlock)
            return state.getValue(FunnelBlock.EXTRACTING) ? Funnel.Mode.EXTRACT : Funnel.Mode.COLLECT;

        return Funnel.Mode.INVALID;
    }


    @Unique
    private void createLazyTick$applyBackoff(ISmartBlockEntityControl control) {
        int currentLazyTickInterval = control.createLazyTick$getCurrentSuperTick();
        int newLazyTickInterval = LazyTickLogic.computeNextInterval(
                control, currentLazyTickInterval, ServerConfig.getFunnelDelayMax()
        );
        // mes.error(newLazyTickInterval);
        if (newLazyTickInterval != currentLazyTickInterval) {
            LazyTickLogic.setIntervalSafe(control, newLazyTickInterval);
        }
    }

    @Unique
    private void createLazyTick$FunnelBackOff(ISmartBlockEntityControl control){
        createLazyTick$applyBackoff(control);
        createLazyTick$applyBackoff(control);
    }

    @Unique
    private void createLazyTick$resetDelayTick(ISmartBlockEntityControl control) {
        int defaultTick = AllConfigs.server().logistics.defaultExtractionTimer.get();
        CLT$FunnelDelayTick = 0;
        LazyTickLogic.setIntervalSafe(control, defaultTick);
    }



    @Unique
    private int CLT$FunnelDelayTick = 0;

    @Unique
    private boolean createLazyTick$wasPaused = false;



    @Override
    public boolean clt$tryCustomTick() {
        if (!ServerConfig.getEnableLazyTick()
                || !ServerConfig.getEnableLazyFunnel()
                || !CLT$SAME_TICK_CLASS.get(this.getClass())) {
            return false;
        }
        if (level == null) {
            return true;
        }

        ISmartBlockEntityControl control = ((Object) this instanceof ISmartBlockEntityControl smart)
                ? smart
                : SmartLazyTickStateHelper.control(this);
        if (control == null) {
            if (!createLazyTick$hasWarned) {
                createLazyTick$hasWarned = true;
                mes.error(createLazyTick$buildIncompatibleSkipMessage());
            }
            return false;
        }

        super.tick();
        if (level.isClientSide) {
            flap.tickChaser();
            return true;
        }

        NetworkSyncHelper.createLazyTick$syncPacketData(
                control,
                this.level,
                this.worldPosition,
                control.createLazyTick$getCurrentSuperTick(),
                ServerConfig.getFunnelDelayMax(),
                this
        );

        Funnel.Mode mode = determineCurrentMode();

        // Redstone resets the extraction cooldown
        if (mode == Funnel.Mode.PAUSED) {
            createLazyTick$resetDelayTick(control);
            createLazyTick$wasPaused = true;
            this.clt$sleepBlockState = this.getBlockState();
            this.clt$sleepCountsDelay = false;
            this.clt$sleepTicksRemaining = 20;
            return true;
        }
        boolean justUnpaused = ServerConfig.getEnableFunnelOverclock()
                && createLazyTick$wasPaused
                && (mode == Funnel.Mode.EXTRACT || mode == Funnel.Mode.PUSHING_TO_BELT);
        createLazyTick$wasPaused = false;
        if (justUnpaused) {
            if (mode == Funnel.Mode.EXTRACT)
                activateExtractor();
            else
                clt$activateExtractingBeltFunnelFast(control);
            return true;
        }
        if (mode != Funnel.Mode.EXTRACT && mode != Funnel.Mode.PUSHING_TO_BELT) {
            this.clt$sleepBlockState = this.getBlockState();
            this.clt$sleepCountsDelay = false;
            this.clt$sleepTicksRemaining = 20;
            return true;
        }

        // Read the actual cached extraction target, not unrelated neighboring blocks.
        // Deployer overflow blocks its next operation until drained: retain vanilla
        // extraction cadence even when the selected lazy interval is longer.
        Object inventory = invManipulation.getInventory();
        boolean deployerInput = inventory instanceof DeployerItemHandler;
        int transferInterval = control.createLazyTick$getCurrentSuperTick();
        if (!deployerInput && !control.createLazyTick$isDelayForced()) {
            int minimum = ServerConfig.getFunnelDelayMin();
            if (minimum == 0) {
                minimum = AllConfigs.server().logistics.defaultExtractionTimer.get();
            }
            if (minimum > transferInterval) {
                int dynamicPercent = control.createLazyTick$getDynamicValue();
                if (dynamicPercent <= 0) dynamicPercent = 100;
                int dynamicMax = Math.max(1, (int) (ServerConfig.getFunnelDelayMax() * (dynamicPercent / 100.0f)));
                transferInterval = Math.max(transferInterval, Math.min(minimum, dynamicMax));
            }
        }
        CLT$FunnelDelayTick++;
        boolean portableInterface = inventory instanceof net.pinkcats.createlazytick.bridge.Create.IPortableInterfaceLease.Source;
        if (portableInterface) {
            int remaining = transferInterval - CLT$FunnelDelayTick;
            ((net.pinkcats.createlazytick.bridge.Create.IPortableInterfaceLease.Source) inventory)
                    .createLazyTick$getLeaseOwner().createLazyTick$awaitFunnel(
                            (FunnelBlockEntity) (Object) this, inventory, remaining);
        }
        if (!deployerInput) {
            if (CLT$FunnelDelayTick < transferInterval) {
                if (!portableInterface) {
                    int remaining = transferInterval - CLT$FunnelDelayTick;
                    if (remaining > 1) {
                        this.clt$sleepBlockState = this.getBlockState();
                        this.clt$sleepCountsDelay = true;
                        this.clt$sleepTicksRemaining = remaining - 1;
                    }
                }
                return true;
            }
        } else {
            if (CLT$FunnelDelayTick < AllConfigs.server().logistics.defaultExtractionTimer.get()) {
                return true;
            }
        }
        CLT$FunnelDelayTick = 0;

        if (mode == Funnel.Mode.PUSHING_TO_BELT) {
            clt$activateExtractingBeltFunnelFast(control);
        }

        if (mode == Funnel.Mode.EXTRACT) {
            activateExtractor();
        }

        return true;
    }

    @Unique
    private void clt$activateExtractingBeltFunnelFast(ISmartBlockEntityControl control) {
        if (invVersionTracker.stillWaiting(invManipulation)) {
            return;
        }
        BlockState blockState = getBlockState();

        Direction facing = blockState.getValue(BeltFunnelBlock.HORIZONTAL_FACING);
        DirectBeltInputBehaviour inputBehaviour =
                BlockEntityBehaviour.get(level, worldPosition.below(), DirectBeltInputBehaviour.TYPE);

        if (inputBehaviour == null) {
            return;
        }
        if (!inputBehaviour.canInsertFromSide(facing)) {
            return;
        }
        if (inputBehaviour.isOccupied(facing)) {
            createLazyTick$FunnelBackOff(control);
            return;
        }

        int amountToExtract = getAmountToExtract();
        ItemHelper.ExtractionCountMode mode = getModeToExtract();
        MutableBoolean deniedByInsertion = new MutableBoolean(false);

        ItemStack stack = invManipulation.extract(mode, amountToExtract, s -> {
            ItemStack handleInsertion = inputBehaviour.handleInsertion(s, facing, true);
            if (handleInsertion.isEmpty()) {
                return true;
            }
            deniedByInsertion.setTrue();
            return false;
        });

        if (stack.isEmpty()) {
            createLazyTick$FunnelBackOff(control);
            if (deniedByInsertion.isFalse())
                invVersionTracker.awaitNewVersion(invManipulation.getInventory());
            return;
        }

        flap(false);
        onTransfer(stack);
        inputBehaviour.handleInsertion(stack, facing, false);

        createLazyTick$resetDelayTick(control);
    }
}



