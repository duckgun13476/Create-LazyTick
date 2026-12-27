package net.pinkcats.createlazytick.mixin.OptElement.itemdrain;

import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.utility.BlockHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomTick;
import net.pinkcats.createlazytick.bridge.Create.ICltIdleCheck;
import net.pinkcats.createlazytick.bridge.Create.ICltSleepable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartInitialized;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.NetworkSyncHelper;
import net.pinkcats.createlazytick.helper.util.SmartLazyTickStateHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = ItemDrainBlockEntity.class,remap = false)
public abstract class ItemDrainLazyTickMixin extends SmartBlockEntity implements ICltSleepable, ICltCustomTick {

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("tick").getDeclaringClass() == ItemDrainBlockEntity.class;
            } catch (NoSuchMethodException e) {
                return Boolean.FALSE;
            }
        }
    };

    @Shadow(remap = false)
    SmartFluidTankBehaviour internalTank;

    @Shadow(remap = false)
    TransportedItemStack heldItem;

    @Shadow(remap = false)
    protected int processingTicks;

    // 当前实际生效的冷却倒计时
    @Unique
    private int createLazyTick$itemDrainTick = 0;

    public ItemDrainLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean clt$trySkipServerTick(Level level, BlockPos pos, BlockState state) {
        if (!ServerConfig.getEnableLazyItemDrain() || !((ICltSmartInitialized) this).clt$isInitialized()) {
            return false;
        }
        if (this.heldItem != null || this.processingTicks != 0) {
            return false;
        }
        return !(this.internalTank instanceof ICltIdleCheck idle) || idle.clt$isIdle();
    }

    @Override
    public boolean clt$tryCustomTick() {
        if (!ServerConfig.getEnableLazyTick()
                || !ServerConfig.getEnableLazyItemDrain()
                || !CLT$SAME_TICK_CLASS.get(this.getClass())) {
            return false;
        }

        super.tick();

        ISmartBlockEntityControl control = ((Object) this instanceof ISmartBlockEntityControl smart)
                ? smart
                : SmartLazyTickStateHelper.control(this);
        if (control == null) {
            return true;
        }

        NetworkSyncHelper.createLazyTick$syncPacketData(control,
                this.level, this.worldPosition, control.createLazyTick$getCurrentSuperTick(), ServerConfig.getItemDrainDelayMax(), this);

        ItemDrainAccessor accessor = (ItemDrainAccessor) this;
        TransportedItemStack heldItem = accessor.getHeldItem();
        int processingTicks = accessor.getProcessingTicks();

        if (heldItem == null) {
            accessor.setProcessingTicks(0);
            createLazyTick$resetDelayTick();
            return true;
        }

        createLazyTick$itemDrainTick++;
        if (createLazyTick$itemDrainTick < control.createLazyTick$getCurrentSuperTick()) {
            return true;
        }
        createLazyTick$itemDrainTick = 0;

        boolean onClient = level != null && level.isClientSide && !isVirtual();

        if (level == null) {
            return true;
        }

        if (processingTicks > 0) {
            heldItem.prevBeltPosition = .5f;
            boolean wasAtBeginning = processingTicks == ItemDrainBlockEntity.FILLING_TIME;
            if (!onClient) {
                int interval = control.createLazyTick$getCurrentSuperTick();
                boolean success = createLazyTick$performLazyDrain(accessor, interval);

                if (!success) {
                    accessor.setProcessingTicks(0);
                    notifyUpdate();
                    return true;
                }

                if (accessor.getProcessingTicks() == ItemDrainBlockEntity.FILLING_TIME) {
                    createLazyTick$applyBackoff();
                    return true;
                }

                if (accessor.getProcessingTicks() > 0) {
                    createLazyTick$resetDelayTick();
                    if (wasAtBeginning != (accessor.getProcessingTicks() == ItemDrainBlockEntity.FILLING_TIME))
                        this.sendData();
                    return true;
                }
            }

            createLazyTick$resetDelayTick();

            if (wasAtBeginning != (accessor.getProcessingTicks() == ItemDrainBlockEntity.FILLING_TIME))
                this.sendData();

            return true;
        }

        heldItem.prevBeltPosition = heldItem.beltPosition;
        heldItem.prevSideOffset = heldItem.sideOffset;

        int currentInterval = control.createLazyTick$getCurrentSuperTick();
        float movementSpeed = 1 / 8f;
        float proposedDist = movementSpeed * currentInterval;
        float targetPos = heldItem.beltPosition + proposedDist;

        boolean crossingCenter = heldItem.beltPosition < 0.5f && targetPos >= 0.5f;

        if (crossingCenter && GenericItemEmptying.canItemBeEmptied(level, heldItem.stack)) {
            heldItem.beltPosition = 0.5f;
        } else {
            heldItem.beltPosition = targetPos;
        }

        if (heldItem.beltPosition > 1) {
            heldItem.beltPosition = 1;

            if (onClient) {
                return true;
            }

            Direction side = heldItem.insertedFrom;

            ItemStack tryExportingToBeltFunnel = getBehaviour(DirectBeltInputBehaviour.TYPE)
                    .tryExportingToBeltFunnel(heldItem.stack, side.getOpposite(), false);
            if (tryExportingToBeltFunnel != null) {
                if (tryExportingToBeltFunnel.getCount() != heldItem.stack.getCount()) {
                    if (tryExportingToBeltFunnel.isEmpty())
                        accessor.setHeldItem(null);
                    else
                        heldItem.stack = tryExportingToBeltFunnel;
                    notifyUpdate();
                    createLazyTick$resetDelayTick();
                    return true;
                }
                if (!tryExportingToBeltFunnel.isEmpty()) {
                    createLazyTick$applyBackoff();
                    return true;
                }
            }

            BlockPos nextPosition = worldPosition.relative(side);
            DirectBeltInputBehaviour directBeltInputBehaviour =
                    BlockEntityBehaviour.get(level, nextPosition, DirectBeltInputBehaviour.TYPE);

            if (directBeltInputBehaviour == null) {
                if (!BlockHelper.hasBlockSolidSide(level.getBlockState(nextPosition), level, nextPosition,
                        side.getOpposite())) {
                    ItemStack ejected = heldItem.stack;
                    Vec3 outPos = VecHelper.getCenterOf(worldPosition)
                            .add(Vec3.atLowerCornerOf(side.getNormal()).scale(.75));
                    Vec3 outMotion = Vec3.atLowerCornerOf(side.getNormal())
                            .scale(1 / 8f).add(0, 1 / 8f, 0);
                    outPos = outPos.add(outMotion.normalize());
                    ItemEntity entity = new ItemEntity(level, outPos.x, outPos.y + 6 / 16f, outPos.z, ejected);
                    entity.setDeltaMovement(outMotion);
                    entity.setDefaultPickUpDelay();
                    entity.hurtMarked = true;
                    level.addFreshEntity(entity);

                    accessor.setHeldItem(null);
                    notifyUpdate();
                    createLazyTick$resetDelayTick();
                } else {
                    createLazyTick$applyBackoff();
                }
                return true;
            }

            if (!directBeltInputBehaviour.canInsertFromSide(side)) {
                createLazyTick$applyBackoff();
                return true;
            }

            ItemStack returned = directBeltInputBehaviour.handleInsertion(heldItem.copy(), side, false);

            if (returned.isEmpty()) {
                if (level.getBlockEntity(nextPosition) instanceof ItemDrainBlockEntity)
                    award(AllAdvancements.CHAINED_DRAIN);
                accessor.setHeldItem(null);
                notifyUpdate();
                createLazyTick$resetDelayTick();
                return true;
            }

            if (returned.getCount() == heldItem.stack.getCount()) {
                createLazyTick$applyBackoff();
                return true;
            }

            heldItem.stack = returned;
            notifyUpdate();
            createLazyTick$resetDelayTick();
            return true;
        }

        if (heldItem.prevBeltPosition < .5f && heldItem.beltPosition >= .5f) {
            if (!GenericItemEmptying.canItemBeEmptied(level, heldItem.stack)) {
                return true;
            }
            heldItem.beltPosition = .5f;
            if (onClient) {
                return true;
            }
            accessor.setProcessingTicks(ItemDrainBlockEntity.FILLING_TIME);
            this.sendData();
        }

        return true;
    }

    @Unique
    private void createLazyTick$applyBackoff() {
        ISmartBlockEntityControl control = ((Object) this instanceof ISmartBlockEntityControl smart)
                ? smart
                : SmartLazyTickStateHelper.control(this);
        if (control == null) {
            return;
        }
        createLazyTick$itemDrainTick = 0;

        int currentInterval = control.createLazyTick$getCurrentSuperTick();
        int newInterval = LazyTickLogic.computeNextInterval(control, currentInterval, ServerConfig.getItemDrainDelayMax());
        if (newInterval != currentInterval) {
            LazyTickLogic.setIntervalSafe(control, newInterval);
        }
    }

    @Unique
    private void createLazyTick$resetDelayTick() {
        ISmartBlockEntityControl control = ((Object) this instanceof ISmartBlockEntityControl smart)
                ? smart
                : SmartLazyTickStateHelper.control(this);
        if (control == null) {
            return;
        }
        createLazyTick$itemDrainTick = 0;

        LazyTickLogic.setIntervalSafe(control, 1);
    }


    /**
     * 封装了跨越关键帧(5 ticks)时的模拟与执行逻辑(修复关于倒液和物品延迟过长的问题)
     * @return true=流程正常结束(需进一步检查是否装满); false=流程中断(物品消失/空了)
     */
    @Unique
    private static boolean createLazyTick$performLazyDrain(ItemDrainAccessor accessor, int interval) {
        int currentTicks = accessor.getProcessingTicks();
        int targetTicks = Math.max(0, currentTicks - interval);

        // 是否跨越了倒水阈值 (5 tick) 原版:>5 (检查), ==5 (e执行), <5 (动画)
        boolean crossingThreshold = currentTicks > 5 && targetTicks <= 5;
        // 如果需要倒...(跨越阈值)
        if (crossingThreshold) {
            // 1. 强制触发模拟检查
            accessor.setProcessingTicks(6);
            if (accessor.getHeldItem() == null || !accessor.invokeContinueProcessing()) {
                return false; // 物品被移除了，中断
            }

            // 容量满了Ticks 会被重置回 20 (FILLING_TIME)
            // 停止，不倒水
            if (accessor.getProcessingTicks() == ItemDrainBlockEntity.FILLING_TIME) {
                return true; // 返回 true,由调用者处理"满了"的情况
            }

            // 2. 容量未满且物品正常,强制触发倒水
            accessor.setProcessingTicks(5);
            if (accessor.getHeldItem() == null || !accessor.invokeContinueProcessing()) {
                return false; // 倒水后如果物品意外消失/耗尽
            }

            // 阻止多次触发导致的循环
            if (targetTicks == 5) {
                return accessor.getHeldItem() != null;
            }
            // 检查通过且成功倒水后,应用计时器
        }

        // 3. 应用剩余时间
        // 无论是跨越了阈值，还是普通倒计时，最后都定位到目标时间
        accessor.setProcessingTicks(targetTicks);

        // 拦截可能的NPE
        if (accessor.getHeldItem() == null) {
            return false;
        }

        // 执行动画逻辑
        return accessor.invokeContinueProcessing();
    }
}
