package net.pinkcats.createlazytick.mixin.OptElement.chute;

import net.pinkcats.createlazytick.helper.ChuteInputRetry;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.logistics.chute.AbstractChuteBlock;
import com.simibubi.create.content.logistics.chute.ChuteBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.CreateLazyTick;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomTick;
import net.pinkcats.createlazytick.bridge.Create.ICltSleepable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartInitialized;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.NetworkSyncHelper;
import net.pinkcats.createlazytick.helper.util.SmartLazyTickStateHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ChuteBlockEntity.class, remap = false)
public abstract class ChuteLazyTickMixin extends SmartBlockEntity implements IHaveGoggleInformation, ICltSleepable, ICltCustomTick {

    @Unique
    private static final ClassValue<Boolean> CLT$SAME_TICK_CLASS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("tick").getDeclaringClass() == ChuteBlockEntity.class;
            } catch (NoSuchMethodException e) {
                return Boolean.FALSE;
            }
        }
    };

    @Unique
    private final ChuteInputRetry createLazyTick$inputRetry = new ChuteInputRetry();

    @Unique
    private boolean createLazyTick$lastRetryAbove = true;

    @Override
    public boolean clt$trySkipServerTick(Level level, BlockPos pos, BlockState state) {
        if (!ServerConfig.getEnableLazyChute() || !((ICltSmartInitialized) this).clt$isInitialized()) {
            return false;
        }
        if (this.item.isEmpty()) {
            long now = level.getGameTime();
            return (now & 3L) != 0L && this.createLazyTick$inputRetry.waiting(this.createLazyTick$lastRetryAbove, now);
        }
        return false;
    }

    @Shadow
    boolean canPickUpItems;

    @Shadow
    private boolean canDirectlyInsert() {return false;}

    @Shadow
    protected boolean canActivate() {return true;}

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

    @Unique
    private BlockPos createLazyTick$abovePos;

    @Unique
    private BlockPos createLazyTick$belowPos;

    @Unique
    private BlockPos createLazyTick$getAbovePos() {
        BlockPos p = this.createLazyTick$abovePos;
        if (p == null) {
            p = this.worldPosition.above();
            this.createLazyTick$abovePos = p;
        }
        return p;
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

    @WrapOperation(
            method = "grabCapability",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos createLazyTick$cachedRelativePos(BlockPos pos, Direction dir, Operation<BlockPos> original) {
        if (ServerConfig.getEnableLazyTick() && pos == this.worldPosition) {
            if (dir == Direction.UP) return createLazyTick$getAbovePos();
            if (dir == Direction.DOWN) return createLazyTick$getBelowPos();
        }
        return original.call(pos, dir);
    }

    @WrapOperation(
            method = "canDirectlyInsert",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos;above()Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos clt$cachedCanDirectlyInsertAbovePos(BlockPos pos, Operation<BlockPos> original) {
        if (ServerConfig.getEnableLazyTick() && pos == this.worldPosition) {
            return createLazyTick$getAbovePos();
        }
        return original.call(pos);
    }

    @Unique
    private BlockState clt$cachedSelfState;

    @Unique
    private boolean clt$cachedSelfIsChute;

    @Unique
    private boolean clt$cachedSelfIsOpen;

    @Unique
    private BlockState clt$cachedAboveState;

    @Unique
    private boolean clt$cachedAboveAllowsDirect;

    @Unique
    private void clt$refreshSelfStateCache(BlockState state) {
        if (state != this.clt$cachedSelfState) {
            this.clt$cachedSelfState = state;
            boolean isChute = AbstractChuteBlock.isChute(state);
            this.clt$cachedSelfIsChute = isChute;
            this.clt$cachedSelfIsOpen = isChute && AbstractChuteBlock.isOpenChute(state);
        }
    }

    @Unique
    private boolean clt$canDirectlyInsertSafe(float itemMotion) {
        if (level == null) {
            return false;
        }
        BlockState selfState = this.getBlockState();
        clt$refreshSelfStateCache(selfState);
        if (!this.clt$cachedSelfIsOpen) {
            return false;
        }
        if (AblationFlags.ENABLE_P3_FAST_PATHS) {
            BlockState aboveState = level.getBlockState(createLazyTick$getAbovePos());
            if (aboveState != this.clt$cachedAboveState) {
                this.clt$cachedAboveState = aboveState;
                this.clt$cachedAboveAllowsDirect = AbstractChuteBlock.getChuteFacing(aboveState) != Direction.DOWN;
            }
            if (!this.clt$cachedAboveAllowsDirect) {
                return false;
            }
            if (itemMotion <= 0.0f) {
                return true;
            }
        }
        return canDirectlyInsert();
    }

    @Unique
    int createLazyTick$chuteTick = 0;


    @Unique
    private void createLazyTick$LazyTickChute(boolean CanDownload){
        ISmartBlockEntityControl control = ((Object) this instanceof ISmartBlockEntityControl smart)
                ? smart
                : SmartLazyTickStateHelper.control(this);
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
        if (!ServerConfig.getEnableLazyTick()
                || !ServerConfig.getEnableLazyChute()
                || !CLT$SAME_TICK_CLASS.get(this.getClass())) {
            return false;
        }

        if (level != null) {
            BlockState selfState = this.getBlockState();
            clt$refreshSelfStateCache(selfState);
            if (!this.clt$cachedSelfIsChute) {
                return true;
            }
        }

        super.tick();

        ISmartBlockEntityControl control = ((Object) this instanceof ISmartBlockEntityControl smart)
                ? smart
                : SmartLazyTickStateHelper.control(this);
        if (control == null) {
            return true;
        }

        NetworkSyncHelper.createLazyTick$syncPacketData(control,
                this.level, this.worldPosition, control.createLazyTick$getCurrentSuperTick(), ServerConfig.getChuteDelayMax(), this);

        boolean serverSide = level != null && !level.isClientSide;
        boolean clientSide = level != null && level.isClientSide && !isVirtual();
        float itemMotion = getItemMotion();
        if (itemMotion != 0 && level != null && level.isClientSide)
            spawnParticles(itemMotion);
        tickAirStreams(itemMotion);

        if (item.isEmpty() && !clientSide) {
            boolean above = itemMotion < 0;
            this.createLazyTick$lastRetryAbove = above;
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
                createLazyTick$chuteTick = 0;
            }
            return true;
        }

        if (serverSide) {
            canPickUpItems = clt$canDirectlyInsertSafe(itemMotion);
        }

        createLazyTick$inputRetry.clear();
        int timeMultiplier = 1;

        if (level != null && !level.isClientSide) {
            timeMultiplier = control.createLazyTick$getCurrentSuperTick();
        }

        float compensatedMotion = itemMotion * timeMultiplier;
        float nextOffset = itemPosition.getValue() + compensatedMotion;

        if (level != null && !level.isClientSide) {
            createLazyTick$chuteTick++;
            if (createLazyTick$chuteTick < control.createLazyTick$getCurrentSuperTick()) {
                return true;
            }
            createLazyTick$chuteTick = 0;
        }

        if (itemMotion < 0) {
            if (nextOffset < .5f) {
                boolean CanSimulateInput = handleDownwardOutput(true);
                createLazyTick$LazyTickChute(CanSimulateInput);

                if (!CanSimulateInput) {
                    nextOffset = .5f;
                } else if (nextOffset < 0) {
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
}
