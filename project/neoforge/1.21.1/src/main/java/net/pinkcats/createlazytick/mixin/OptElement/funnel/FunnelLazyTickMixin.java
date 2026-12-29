package net.pinkcats.createlazytick.mixin.OptElement.funnel;

import net.pinkcats.createlazytick.Gui.mes;
import net.pinkcats.createlazytick.bridge.Create.CltHooks;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.bridge.Funnel;
import net.pinkcats.createlazytick.helper.NetworkSyncHelper;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.DeployerItemHandler;
import com.simibubi.create.content.logistics.funnel.*;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryTrackerBehaviour;
import com.simibubi.create.foundation.item.ItemHelper;
import net.createmod.catnip.math.BlockFace;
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
import net.pinkcats.createlazytick.helper.TickIntervalMath;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.util.SmartLazyTickStateHelper;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.ref.WeakReference;
import java.util.List;


@Mixin(value = FunnelBlockEntity.class, remap = false)
public abstract class FunnelLazyTickMixin extends SmartBlockEntity implements IHaveHoveringInformation, CltHooks.Sleepable, CltHooks.CustomTick {

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try { return type.getMethod("tick").getDeclaringClass() == FunnelBlockEntity.class; }
            catch (NoSuchMethodException e) { return Boolean.FALSE; }
        }
    };

    @Unique private int clt$sleepTicksRemaining;
    @Unique private boolean clt$sleepCountsDelay;
    @Unique private BlockState clt$sleepBlockState;
    @Unique private BlockPos clt$belowPos;
    @Unique private WeakReference<BeltBlockEntity> clt$cachedBelowBelt;

    @Override
    public boolean clt$trySkipServerTick(Level level, BlockPos pos, BlockState state) {
        if (!ServerConfig.getEnableLazyFunnel() || !((CltHooks.Smart) this).clt$isInitialized()) {
            this.clt$sleepTicksRemaining = 0;
            return false;
        }
        if (this.clt$sleepTicksRemaining > 0 && state == this.clt$sleepBlockState) {
            this.clt$sleepTicksRemaining--;
            if (this.clt$sleepCountsDelay) this.CLT$FunnelDelayTick++;
            return true;
        }
        this.clt$sleepTicksRemaining = 0;
        return false;
    }

    @Unique
    private BeltBlockEntity clt$getBelowBelt() {
        BlockPos below = clt$belowPos != null ? clt$belowPos : (clt$belowPos = worldPosition.below());
        if (this.level != null && !this.level.isClientSide) {
            WeakReference<BeltBlockEntity> ref = this.clt$cachedBelowBelt;
            if (ref != null) {
                BeltBlockEntity cached = ref.get();
                if (cached != null && !cached.isRemoved() && !cached.isChunkUnloaded()
                        && cached.getLevel() == this.level && below.equals(cached.getBlockPos())) {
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

    @Shadow
    LerpedFloat flap;

    @Shadow
    private InvManipulationBehaviour invManipulation;

    @Shadow
    protected abstract ItemStack handleDirectBeltInput(TransportedItemStack stack, Direction side, boolean simulate);

    @Shadow
    protected abstract boolean supportsAmountOnFilter();

    @Shadow
    private FilteringBehaviour filtering;

    @Shadow
    protected abstract boolean supportsFiltering();

    @Shadow
    protected abstract boolean supportsDirectBeltInput(Direction side);

    @Shadow
    private VersionedInventoryTrackerBehaviour invVersionTracker;


    public FunnelLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Shadow
    public abstract void flap(boolean inward);

    @Shadow
    protected abstract void activateExtractingBeltFunnel();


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
    private int createLazyTick$dynamicInterval(ISmartBlockEntityControl control, int interval) {
        return TickIntervalMath.funnelInterval(interval, AllConfigs.server().logistics.defaultExtractionTimer.get(),
                ServerConfig.getFunnelDelayMin(), ServerConfig.getFunnelDelayMax(), control.createLazyTick$getDynamicValue());
    }

    @Unique
    private void createLazyTick$applyBackoff(ISmartBlockEntityControl control) {
        int currentLazyTickInterval = control.createLazyTick$getCurrentSuperTick();
        int newLazyTickInterval = LazyTickLogic.computeNextInterval(
                control, currentLazyTickInterval, ServerConfig.getFunnelDelayMax()
        );
        // mes.error(newLazyTickInterval);
        newLazyTickInterval = createLazyTick$dynamicInterval(control, newLazyTickInterval);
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
        LazyTickLogic.setIntervalSafe(control, createLazyTick$dynamicInterval(control, defaultTick));
    }



    @Unique
    private int CLT$FunnelDelayTick = 0;

    @Unique
    private boolean createLazyTick$wasPaused = false;



    @Override
    public boolean clt$tryCustomTick() {

        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyFunnel()
                || !CLT$SAME_TICK_CLASS.get(this.getClass())) {
            return false;
        }
        if (level == null) {
            return true;
        }

        ISmartBlockEntityControl control = SmartLazyTickStateHelper.control(this);
        if (control == null) {
            if (!createLazyTick$hasWarned) {
                createLazyTick$hasWarned = true;
                mes.error(createLazyTick$buildIncompatibleSkipMessage());
            }
            return false;}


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
                activateExtractingBeltFunnel();
            return true;
        }
        if (mode == Funnel.Mode.TAKING_FROM_BELT) {
            BlockState st = this.getBlockState();
            if (st.getBlock() instanceof BeltFunnelBlock && st.getValue(BeltFunnelBlock.SHAPE) == BeltFunnelBlock.Shape.PULLING) {
                this.clt$sleepBlockState = st;
                this.clt$sleepCountsDelay = false;
                this.clt$sleepTicksRemaining = 20;
            }
            return true;
        }
        if (mode == Funnel.Mode.COLLECT) {
            BlockState st = this.getBlockState();
            if (st.getBlock() instanceof FunnelBlock && !st.getValue(FunnelBlock.EXTRACTING)) {
                this.clt$sleepBlockState = st;
                this.clt$sleepCountsDelay = false;
                this.clt$sleepTicksRemaining = 20;
            }
            return true;
        }

        // Read the actual cached extraction target, not unrelated neighboring blocks.
        // Deployer overflow blocks its next operation until drained: retain vanilla
        // extraction cadence even when the selected lazy interval is longer.
        Object inventory = invManipulation.getInventory();
        boolean deployerInput = inventory instanceof DeployerItemHandler;
        int transferInterval = control.createLazyTick$getCurrentSuperTick();
        if (!deployerInput && !control.createLazyTick$isDelayForced()
                && (mode == Funnel.Mode.EXTRACT || mode == Funnel.Mode.PUSHING_TO_BELT)) {
            transferInterval = createLazyTick$dynamicInterval(control, transferInterval);
        }
        CLT$FunnelDelayTick++;
        boolean portableInterface = inventory instanceof net.pinkcats.createlazytick.bridge.Create.IPortableInterfaceLease.Source;
        if (portableInterface && (mode == Funnel.Mode.EXTRACT || mode == Funnel.Mode.PUSHING_TO_BELT)) {
            int remaining = transferInterval - CLT$FunnelDelayTick;
            ((net.pinkcats.createlazytick.bridge.Create.IPortableInterfaceLease.Source) inventory)
                    .createLazyTick$getLeaseOwner().createLazyTick$awaitFunnel(
                            (FunnelBlockEntity) (Object) this, inventory, remaining);
        }
        if (!deployerInput) {
            if (CLT$FunnelDelayTick < transferInterval) {
                if (!portableInterface && (mode == Funnel.Mode.EXTRACT || mode == Funnel.Mode.PUSHING_TO_BELT)) {
                    int remaining = transferInterval - CLT$FunnelDelayTick;
                    if (remaining > 1) {
                        this.clt$sleepBlockState = this.getBlockState();
                        this.clt$sleepCountsDelay = true;
                        this.clt$sleepTicksRemaining = remaining - 1;
                    }
                }
                return true;}

        } else {
            if (CLT$FunnelDelayTick < AllConfigs.server().logistics.defaultExtractionTimer.get()) {
                return true;}
        }
        CLT$FunnelDelayTick = 0;


        if (mode == Funnel.Mode.PUSHING_TO_BELT) {
            //mes.warn("if (mode == Funnel.Mode.PUSHING_TO_BELT) {");
            activateExtractingBeltFunnel();

        }

        if (mode == Funnel.Mode.EXTRACT) {
            //mes.warn("if (mode == Funnel.Mode.EXTRACT) {");
            activateExtractor();
        }

        return true;
    }

    @Inject(method = "activateExtractingBeltFunnel" ,at=@At("HEAD" ),cancellable = true,remap = false)
    private void clt$activateExtractingBeltFunnel(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyFunnel()) {
            return;
        }

        ISmartBlockEntityControl control = SmartLazyTickStateHelper.control(this);
        if (control == null) {
            //mes.error("BlockEntity is not a SmartBlockEntityControl!");
            return;}

        if (invVersionTracker.stillWaiting(invManipulation)) {
            //mes.blue("if (invVersionTracker.stillWaiting(invManipulation)) {");
            ci.cancel();
            return;
        }
        BlockState blockState = getBlockState();

        //System.out.println();
        Direction facing = blockState.getValue(BeltFunnelBlock.HORIZONTAL_FACING);
        DirectBeltInputBehaviour inputBehaviour =
                BlockEntityBehaviour.get(level, worldPosition.below(), DirectBeltInputBehaviour.TYPE);

        if (inputBehaviour == null) {
           // mes.blue("if (inputBehaviour == null) {");
            ci.cancel();
            return;
        }
        if (!inputBehaviour.canInsertFromSide(facing)) {
           // mes.blue("   if (!inputBehaviour.canInsertFromSide(facing)) {");
            ci.cancel();
            return;
        }
        if (inputBehaviour.isOccupied(facing)) {
            createLazyTick$FunnelBackOff(control);
            ci.cancel();
            return;
        }

        int amountToExtract = getAmountToExtract();
        ItemHelper.ExtractionCountMode mode = getModeToExtract();
        MutableBoolean deniedByInsertion = new MutableBoolean(false);

        // delay from this
        ItemStack stack = invManipulation.extract(mode, amountToExtract, s -> {

            ItemStack handleInsertion = inputBehaviour.handleInsertion(s, facing, true);
            if (handleInsertion.isEmpty()) {
                //System.out.println("Extracting fail!");
                ci.cancel();
                return true;
            }
            deniedByInsertion.setTrue();
            //System.out.println("Extracting success!");
            ci.cancel();
            return false;
        });

        if (stack.isEmpty()) {

            //mes.blue("if (stack.isEmpty()) {");
            createLazyTick$FunnelBackOff(control);
            if (deniedByInsertion.isFalse())
                invVersionTracker.awaitNewVersion(invManipulation.getInventory());
            ci.cancel();
            return;
        }

        flap(false);
        onTransfer(stack);
        inputBehaviour.handleInsertion(stack, facing, false);

        createLazyTick$resetDelayTick(control);
       // mes.blue("end");
        ci.cancel();
    }





    /**
     * @author PinkCats
     * @reason For Inject
     */
    @Overwrite
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        invManipulation =
                new InvManipulationBehaviour(this, (w, p, s) -> new BlockFace(p, AbstractFunnelBlock.getFunnelFacing(s)
                        .getOpposite()));
        behaviours.add(invManipulation);

        behaviours.add(invVersionTracker = new VersionedInventoryTrackerBehaviour(this));

        filtering = new FilteringBehaviour(this, new FunnelFilterSlotPositioning());
        filtering.showCountWhen(this::supportsAmountOnFilter);
        filtering.onlyActiveWhen(this::supportsFiltering);
        filtering.withCallback($ -> invVersionTracker.reset());
        behaviours.add(filtering);

        behaviours.add(new DirectBeltInputBehaviour(this).onlyInsertWhen(this::supportsDirectBeltInput)
                .setInsertionHandler(this::handleDirectBeltInput));
        registerAwardables(behaviours, AllAdvancements.FUNNEL);
    }








}



