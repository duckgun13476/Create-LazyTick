package net.pinkcats.createlazytick.mixin.OptElement.depot;


import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.logistics.funnel.AbstractFunnelBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.item.ItemHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.pinkcats.createlazytick.Gui.mes;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomBehaviourTick;
import net.pinkcats.createlazytick.bridge.Create.ICltIdleCheck;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.NetworkSyncHelper;
import net.pinkcats.createlazytick.helper.util.SmartLazyTickStateHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;

@Mixin(value = DepotBehaviour.class, remap = false)
public class DepotLazyTickMixin extends BlockEntityBehaviour implements ICltIdleCheck, ICltCustomBehaviourTick {

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("tick").getDeclaringClass() == DepotBehaviour.class;
            } catch (NoSuchMethodException e) {
                return Boolean.FALSE;
            }
        }
    };

    @Override
    public boolean clt$isIdle() {
        if (this.heldItem != null || (this.incoming != null && !this.incoming.isEmpty())) {
            return false;
        }
        if (this.processingOutputBuffer != null) {
            int slots = this.processingOutputBuffer.getSlots();
            for (int i = 0; i < slots; i++) {
                if (!this.processingOutputBuffer.getStackInSlot(i).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    @Shadow
    Predicate<Direction> canFunnelsPullFrom;

    @Shadow
    ItemStackHandler processingOutputBuffer;

    @Shadow
    TransportedItemStack heldItem;

    @Shadow
    List<TransportedItemStack> incoming;

    @Shadow
    TransportedItemStackHandlerBehaviour transportedHandler;

    @Shadow
    public static final BehaviourType<DepotBehaviour> TYPE = new BehaviourType<>();

    public DepotLazyTickMixin(SmartBlockEntity be) {
        super(be);
    }

    @Shadow
    protected boolean tick(TransportedItemStack heldItem) {
        return false;
    }

    @Shadow
    public BehaviourType<?> getType() {
        return TYPE;
    }

    @Unique
    private int createLazyTick$DepotDelayTick = 0;

    @Unique
    private static boolean createLazyTick$hasWarned = false;

    @Unique
    private String createLazyTick$buildIncompatibleSkipMessage() {
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(this.blockEntity.getBlockState().getBlock());
        String dimension = this.blockEntity.getLevel() != null
                ? this.blockEntity.getLevel().dimension().location().toString()
                : "unknown";
        return "[DepotLazyTickMixin] Incompatible block entity detected; CLT will skip lazy tick handling and fall back to vanilla logic. "
                + "class=" + this.blockEntity.getClass().getName()
                + ", blockId=" + (blockId != null ? blockId : "unknown")
                + ", pos=" + this.blockEntity.getBlockPos()
                + ", dimension=" + dimension;
    }

    @Unique
    private void createLazyTick$applyBackoff(ISmartBlockEntityControl control) {
        int currentLazyTickInterval = control.createLazyTick$getCurrentSuperTick();
        int newLazyTickInterval = LazyTickLogic.computeNextInterval(
                control, currentLazyTickInterval, ServerConfig.getDepotDelayMax()
        );
        if (newLazyTickInterval != currentLazyTickInterval) {
            LazyTickLogic.setIntervalSafe(control, newLazyTickInterval);
        }
    }

    @Unique
    private void createLazyTick$resetDelayTick(ISmartBlockEntityControl control) {
        createLazyTick$DepotDelayTick = 0;
        LazyTickLogic.setIntervalSafe(control, 1);
    }

    @Override
    public boolean clt$tryCustomBehaviourTick() {
        if (!ServerConfig.getEnableLazyTick()
                || !ServerConfig.getEnableLazyDepot()
                || !CLT$SAME_TICK_CLASS.get(this.getClass())) {
            return false;
        }

        Level world = blockEntity.getLevel();
        if (world == null) {
            return true;
        }

        ISmartBlockEntityControl control = (this.blockEntity instanceof DepotBlockEntity && this.blockEntity instanceof ISmartBlockEntityControl smart)
                ? smart
                : SmartLazyTickStateHelper.control(this.blockEntity);
        if (control == null) {
            ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(this.blockEntity.getBlockState().getBlock());
            boolean expectedSharedOwner = "create".equals(blockId.getNamespace()) && ("weighted_ejector".equals(blockId.getPath()) || "track_station".equals(blockId.getPath()));
            if (!expectedSharedOwner && !createLazyTick$hasWarned) {
                createLazyTick$hasWarned = true;
                mes.error(createLazyTick$buildIncompatibleSkipMessage());
            }
            return false;
        }

        super.tick();

        NetworkSyncHelper.createLazyTick$syncPacketData(
                control,
                this.blockEntity.getLevel(),
                this.blockEntity.getBlockPos(),
                control.createLazyTick$getCurrentSuperTick(),
                ServerConfig.getDepotDelayMax(),
                this.blockEntity);

        if (!incoming.isEmpty()) {
            for (Iterator<TransportedItemStack> iterator = incoming.iterator(); iterator.hasNext();) {
                TransportedItemStack ts = iterator.next();
                boolean tick_res = tick(ts);

                if (!tick_res)
                    continue;
                if (world.isClientSide && !blockEntity.isVirtual())
                    continue;
                if (heldItem == null) {
                    heldItem = ts;
                } else {
                    if (!ItemHelper.canItemStackAmountsStack(heldItem.stack, ts.stack)) {
                        Vec3 vec = VecHelper.getCenterOf(blockEntity.getBlockPos());
                        Containers.dropItemStack(world, vec.x, vec.y + .5f, vec.z, ts.stack);
                    } else {
                        heldItem.stack.grow(ts.stack.getCount());
                    }
                }
                iterator.remove();
                blockEntity.notifyUpdate();
            }
        }

        if (heldItem == null) {
            if (createLazyTick$DepotDelayTick != 0 || control.createLazyTick$getCurrentSuperTick() != 1) {
                createLazyTick$resetDelayTick(control);
            }
            return true;
        }
        if (!tick(heldItem)) {
            return true;
        }

        BlockPos pos = blockEntity.getBlockPos();

        if (world.isClientSide) {
            return true;
        }

        createLazyTick$DepotDelayTick++;
        if (createLazyTick$DepotDelayTick < control.createLazyTick$getCurrentSuperTick()) {
            return true;
        }
        createLazyTick$DepotDelayTick = 0;

        if (clt$handleBeltFunnelOutputFast(control)) {
            return true;
        }

        BeltProcessingBehaviour processingBehaviour =
                BlockEntityBehaviour.get(world, pos.above(2), BeltProcessingBehaviour.TYPE);
        if (processingBehaviour == null) {
            createLazyTick$applyBackoff(control);
            return true;
        }
        if (!heldItem.locked && BeltProcessingBehaviour.isBlocked(world, pos)) {
            return true;
        }

        ItemStack previousItem = heldItem.stack;
        boolean wasLocked = heldItem.locked;
        BeltProcessingBehaviour.ProcessingResult result = wasLocked ? processingBehaviour.handleHeldItem(heldItem, transportedHandler)
                : processingBehaviour.handleReceivedItem(heldItem, transportedHandler);

        if (result == BeltProcessingBehaviour.ProcessingResult.PASS) {
            createLazyTick$applyBackoff(control);
        }

        if (result == BeltProcessingBehaviour.ProcessingResult.HOLD) {
            createLazyTick$resetDelayTick(control);
        }

        if (heldItem == null || result == BeltProcessingBehaviour.ProcessingResult.REMOVE) {
            heldItem = null;
            blockEntity.sendData();
            return true;
        }
        heldItem.locked = result == BeltProcessingBehaviour.ProcessingResult.HOLD;
        if (heldItem.locked != wasLocked || !ItemStack.matches(heldItem.stack, previousItem)) {
            blockEntity.sendData();
        }
        return true;
    }

    @Unique
    private boolean clt$handleBeltFunnelOutputFast(ISmartBlockEntityControl control) {
        BlockState funnel = getWorld().getBlockState(getPos().above());
        Direction funnelFacing = AbstractFunnelBlock.getFunnelFacing(funnel);
        if (funnelFacing == null || !canFunnelsPullFrom.test(funnelFacing.getOpposite())) {
            return false;
        }

        for (int slot = 0; slot < processingOutputBuffer.getSlots(); slot++) {
            ItemStack previousItem = processingOutputBuffer.getStackInSlot(slot);
            if (previousItem.isEmpty())
                continue;

            ItemStack afterInsert = blockEntity.getBehaviour(DirectBeltInputBehaviour.TYPE)
                    .tryExportingToBeltFunnel(previousItem, null, false);

            if (afterInsert == null) {
                return false;
            }
            if (previousItem.getCount() != afterInsert.getCount()) {
                processingOutputBuffer.setStackInSlot(slot, afterInsert);
                blockEntity.notifyUpdate();
                return true;
            }
        }

        ItemStack previousItem = heldItem.stack;
        ItemStack afterInsert = blockEntity.getBehaviour(DirectBeltInputBehaviour.TYPE)
                .tryExportingToBeltFunnel(previousItem, null, false);

        if (afterInsert == null) {
            return false;
        }

        if (afterInsert.getCount() != 0) {
            createLazyTick$applyBackoff(control);
        } else {
            createLazyTick$resetDelayTick(control);
        }

        if (previousItem.getCount() != afterInsert.getCount()) {
            if (afterInsert.isEmpty())
                heldItem = null;
            else
                heldItem.stack = afterInsert;
            blockEntity.notifyUpdate();
            return true;
        }

        return false;
    }

    @Unique
    public int createLazyTick$getCurrentDelayTick() {
        ISmartBlockEntityControl control = (this.blockEntity instanceof DepotBlockEntity && this.blockEntity instanceof ISmartBlockEntityControl smart)
                ? smart
                : SmartLazyTickStateHelper.control(this.blockEntity);
        return control == null ? 1 : control.createLazyTick$getCurrentSuperTick();
    }

    @Unique
    public int createLazyTick$getDepotDelayTick() {
        return createLazyTick$DepotDelayTick;
    }
}
