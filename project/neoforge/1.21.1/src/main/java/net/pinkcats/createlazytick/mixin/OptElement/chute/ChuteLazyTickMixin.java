package net.pinkcats.createlazytick.mixin.OptElement.chute;

import net.pinkcats.createlazytick.helper.ChuteInputRetry;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.logistics.chute.AbstractChuteBlock;
import com.simibubi.create.content.logistics.chute.ChuteBlockEntity;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryTrackerBehaviour;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.pinkcats.createlazytick.bridge.Create.CltHooks;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.CreateLazyTick;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.NetworkSyncHelper;
import net.pinkcats.createlazytick.helper.util.SmartLazyTickStateHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = ChuteBlockEntity.class, remap = false)
public class ChuteLazyTickMixin extends SmartBlockEntity implements IHaveGoggleInformation, CltHooks.Sleepable, CltHooks.CustomTick {

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try { return type.getMethod("tick").getDeclaringClass() == ChuteBlockEntity.class; }
            catch (NoSuchMethodException e) { return Boolean.FALSE; }
        }
    };

    @Unique
    private final ChuteInputRetry createLazyTick$inputRetry = new ChuteInputRetry();
    @Unique private boolean clt$lastRetryAbove = true;
    @Unique private BlockPos clt$abovePos;
    @Unique private BlockPos clt$belowPos;
    @Unique private BlockState clt$cachedSelfState;
    @Unique private boolean clt$cachedSelfIsChute;
    @Unique private boolean clt$cachedSelfIsOpen;
    @Unique private BlockState clt$cachedAboveState;
    @Unique private boolean clt$cachedAboveAllowsDirect;

    @Override
    public boolean clt$trySkipServerTick(Level level, BlockPos pos, BlockState state) {
        if (!ServerConfig.getEnableLazyChute() || !((CltHooks.Smart) this).clt$isInitialized()) return false;
        return this.item.isEmpty() && (level.getGameTime() & 3L) != 0L
                && this.createLazyTick$inputRetry.waiting(this.clt$lastRetryAbove, level.getGameTime());
    }

    @Shadow
    boolean canPickUpItems;

    @Shadow
    VersionedInventoryTrackerBehaviour invVersionTracker;

    @Shadow
    public boolean canDirectlyInsertCached() {return false;}

    @Shadow
    protected boolean canActivate() {return true;}

    @Shadow
    private boolean canDirectlyInsert() {return false;}

    @Shadow
    private void handleInputFromBelow() {}

    @Shadow
    public float getItemMotion() {return 0;}

    @Shadow
    private void spawnParticles(float itemMotion) {}

    @Shadow
    private void tickAirStreams(float itemSpeed) {}

    @Shadow
    ItemStack item;

    @Shadow
    private void handleInputFromAbove() {}

    @Shadow
    net.createmod.catnip.animation.LerpedFloat itemPosition;

    @Shadow
    private boolean handleDownwardOutput(boolean simulate) {return false;}

    @Shadow
    private boolean handleUpwardOutput(boolean simulate) {return false;}

    public ChuteLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(method = "grabCapability", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;"), remap = false)
    private BlockPos clt$cachedRelativePos(BlockPos pos, Direction dir, Operation<BlockPos> original) {
        if (ServerConfig.getEnableLazyTick() && pos == this.worldPosition) {
            if (dir == Direction.UP) return clt$abovePos != null ? clt$abovePos : (clt$abovePos = worldPosition.above());
            if (dir == Direction.DOWN) return clt$belowPos != null ? clt$belowPos : (clt$belowPos = worldPosition.below());
        }
        return original.call(pos, dir);
    }

    @Unique
    private boolean clt$canDirectlyInsertSafe(float itemMotion) {
        if (level == null || !this.clt$cachedSelfIsOpen) return false;
        BlockPos abovePos = clt$abovePos != null ? clt$abovePos : (clt$abovePos = worldPosition.above());
        BlockState aboveState = level.getBlockState(abovePos);
        if (aboveState != this.clt$cachedAboveState) {
            this.clt$cachedAboveState = aboveState;
            this.clt$cachedAboveAllowsDirect = AbstractChuteBlock.getChuteFacing(aboveState) != Direction.DOWN;
        }
        return this.clt$cachedAboveAllowsDirect && (itemMotion <= 0.0f || canDirectlyInsert());
    }

    @Unique
    int createLazyTick$chuteTick = 0;


    @Unique
    private void createLazyTick$LazyTickChute(boolean CanDownload){
        ISmartBlockEntityControl control = SmartLazyTickStateHelper.control(this);
        if (control == null) {
            return;
        }

        int currentLazyTickInterval = control.createLazyTick$getCurrentSuperTick();
        if (level != null && !level.isClientSide) {
            // Current tick
            if (CanDownload) {
                LazyTickLogic.setIntervalSafe(control,1);
            } else {
                if (currentLazyTickInterval < ServerConfig.getChuteDelayMax()) {
                    int newInterval = LazyTickLogic.computeNextInterval(control, currentLazyTickInterval, ServerConfig.getChuteDelayMax());
                    LazyTickLogic.setIntervalSafe(control, newInterval);
                }
            }
        }
    }

    @Override
    public boolean clt$tryCustomTick() {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyChute()
                || !CLT$SAME_TICK_CLASS.get(this.getClass())) {
            return false;
        }
        if (level != null) {
            BlockState selfState = level.getBlockState(worldPosition);
            if (selfState != this.clt$cachedSelfState) {
                this.clt$cachedSelfState = selfState;
                this.clt$cachedSelfIsChute = AbstractChuteBlock.isChute(selfState);
                this.clt$cachedSelfIsOpen = this.clt$cachedSelfIsChute && AbstractChuteBlock.isOpenChute(selfState);
            }
            if (!this.clt$cachedSelfIsChute) return true;
        }

        super.tick();

        ISmartBlockEntityControl control = SmartLazyTickStateHelper.control(this);
        if (control == null) {
            return true;
        }

        NetworkSyncHelper.createLazyTick$syncPacketData(control,
                this.level, this.worldPosition, control.createLazyTick$getCurrentSuperTick(), ServerConfig.getChuteDelayMax(), this);


        boolean clientSide = level != null && level.isClientSide && !isVirtual();
        float itemMotion = getItemMotion();
        if (itemMotion != 0 && level != null && level.isClientSide)
            spawnParticles(itemMotion);
        tickAirStreams(itemMotion);

        if (item.isEmpty() && !clientSide) {
            boolean serverSide = level != null && !level.isClientSide;
            boolean above = itemMotion < 0;
            this.clt$lastRetryAbove = above;
            boolean mayWait = serverSide && (above || itemMotion > 0);
            long now = mayWait ? level.getGameTime() : 0;
            boolean waiting = mayWait && createLazyTick$inputRetry.waiting(above, now);
            if (serverSide && (!waiting || (now & 3L) == 0L)) {
                canPickUpItems = clt$canDirectlyInsertSafe(itemMotion);
            }
            if (!waiting) {
                if (!canActivate()) {
                    createLazyTick$inputRetry.clear();
                } else {
                    if (above) handleInputFromAbove();
                    else if (itemMotion > 0) handleInputFromBelow();
                    if (mayWait && item.isEmpty()) {
                        createLazyTick$inputRetry.afterMiss(level, worldPosition, above, now,
                                ServerConfig.getChuteFailedPullRetryTicks());
                    } else {
                        createLazyTick$inputRetry.clear();
                    }
                }
            }
            if (item.isEmpty()) {
                // 空了要把计时器归零
                createLazyTick$chuteTick = 0;
            }
            return true;
        }
        if (level != null && !level.isClientSide) canPickUpItems = clt$canDirectlyInsertSafe(itemMotion);

        createLazyTick$inputRetry.clear();
        int timeMultiplier = 1;

        if (level != null && !level.isClientSide) {
            // 获取当前实际的休眠间隔
            timeMultiplier = control.createLazyTick$getCurrentSuperTick();
        }

        // 计算补偿位移
        float compensatedMotion = itemMotion * timeMultiplier;

        // 应用位移
        float nextOffset = itemPosition.getValue() + compensatedMotion;

        if (level != null && !level.isClientSide) {
            createLazyTick$chuteTick++;
            //System.out.println("chuteTick: "+createLazyTick$chuteTick+"|"+control.createLazyTick$getLazyTickInterval());
            if (createLazyTick$chuteTick < control.createLazyTick$getCurrentSuperTick()) {
                return true;
            }
            createLazyTick$chuteTick = 0;
            //System.out.println("Run tick");
        }

        if (itemMotion < 0) {
            if (nextOffset < .5f) {

                boolean CanSimulateInput = handleDownwardOutput(true);

                createLazyTick$LazyTickChute(CanSimulateInput);


                if  (!CanSimulateInput) {
                    nextOffset = .5f;
                }

                else if (nextOffset < 0) {
                    boolean CanActualInput = handleDownwardOutput(clientSide);
                    createLazyTick$LazyTickChute(CanActualInput);



                    nextOffset = itemPosition.getValue();
                }
            }
        } else if (itemMotion > 0) {
            if (nextOffset > .5f) {
                if (!handleUpwardOutput(true))
                    nextOffset = .5f;
                else if (nextOffset > 1) {
                    boolean result = handleUpwardOutput(clientSide);
                    if (!result && ServerConfig.getEnableDebugLog()) {
                        CreateLazyTick.LOGGER.debug("Chute has modified Unpredicted. Location: {}", this.worldPosition);
                    }
                    nextOffset = itemPosition.getValue();
                }
            }
        }

        itemPosition.setValue(nextOffset);
        return true;
    }


    /**
     * @author PinkCats
     * @reason For Inject
     */
    @Overwrite
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new DirectBeltInputBehaviour(this).onlyInsertWhen((d) -> canDirectlyInsertCached()));
        behaviours.add(invVersionTracker = new VersionedInventoryTrackerBehaviour(this));
        registerAwardables(behaviours, AllAdvancements.CHUTE);
        // new ↓
    }
}
