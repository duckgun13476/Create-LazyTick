package net.pinkcats.createlazytick.mixin.OptElement.crafter;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.bridge.Create.ICltRedstoneWakeable;
import net.pinkcats.createlazytick.bridge.Create.ISmartBlockEntityControl;
import net.pinkcats.createlazytick.helper.util.LazyTickLogic;
import net.pinkcats.createlazytick.helper.NetworkSyncHelper;
import net.pinkcats.createlazytick.helper.util.ScheduleTicker;
import net.pinkcats.createlazytick.helper.extraDataTool.CrafterExtraDataTool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

import static net.pinkcats.createlazytick.CreateLazyTick.IsServerReload;
import static net.pinkcats.createlazytick.helper.extraDataTool.CrafterExtraDataTool.packCrafterData;
//需要翻译文本
@Mixin(value = MechanicalCrafterBlockEntity.class,remap = false)
public abstract class CrafterRedstoneLazyTickMixin extends SmartBlockEntity implements ISmartBlockEntityControl, ICltRedstoneWakeable {

    @Shadow(remap = false)
    protected boolean wasPoweredBefore;

    @Unique
    private int lazytick$redstoneTick = 0;
    @Unique
    private long lazytick$lastActiveTime = -1;

    // Event-driven dirty flag: set immediately by MechanicalCrafterBlock.neighborChanged()
    // giving 0-tick redstone pulse latency while avoiding periodic hasNeighborSignal() polling!
    @Unique
    private boolean lazytick$redstoneDirty = true;

    @Unique
    private static final int CLT$SAFETY_RECONCILE_TICKS = 200;

    @Override
    public void clt$markRedstoneDirty() {
        this.lazytick$redstoneDirty = true;
    }

    // 独立缓存:记住上次查到的真实信号,不依赖机器的 wasPoweredBefore,防止超高频震荡
    @Unique
    private boolean lazytick$cachedSignal = false;

    // 分级活跃窗口
    // 有信号:等待 2分钟(2400t) - 便于需要人工控制合成的情况(拉拉杆(?))
    @Unique
    private static final int WINDOW_POWERED = 2400;
    // 无信号:等待 10秒(200t) - 优化闲置机器
    @Unique
    private static final int WINDOW_UNPOWERED = 200;

    public CrafterRedstoneLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Unique
    private void lazytick$lowFrequencySync() {
        if (level == null) return;
        long time = level.getGameTime();
        boolean isPowered = this.lazytick$cachedSignal;

        boolean lazytick$cachedInWindow = lazytick$isInWindow(time, isPowered);

        boolean isDelayForced = this.createLazyTick$isDelayForced();
        this.lazytick$setExtraData(packCrafterData(isPowered, lazytick$cachedInWindow, isDelayForced));
    }

    @Unique
    private final ScheduleTicker LowFreq_Schedule = new ScheduleTicker(10, this::lazytick$lowFrequencySync);

    @Unique
    private boolean lazytick$isInWindow(long gameTime, boolean isPowered) {
        // 动态窗口检查
        // !wasPoweredBefore && isPowered -> 合成
        // 根据当前是否有被激活,决定活跃窗口期是2分钟还是10秒
        int currentWindow = isPowered ? WINDOW_POWERED : WINDOW_UNPOWERED;
        return (gameTime - lazytick$lastActiveTime < currentWindow);
    }

    @Unique
    private void lazytick$updateInterval(boolean signalChanged, boolean isPowered, long gameTime) {
        int maxDelay = ServerConfig.getCrafterRedstoneDelayMax();

        // 信号发生改变,变回活跃状态 (刷新活跃时间)
        if (signalChanged) {
            lazytick$lastActiveTime = gameTime;
            LazyTickLogic.setIntervalSafe(this,1);
            return;
        }

        // 如果还在活跃期内,始终保持活跃检测
        if (lazytick$isInWindow(gameTime, isPowered)) {
            LazyTickLogic.setIntervalSafe(this,1);
            return;
        }

        // 不在窗口期时,累加延时检测
        int currentInterval = this.createLazyTick$getCurrentSuperTick();
        if (currentInterval < maxDelay) {
            int newDelayTick = LazyTickLogic.computeNextInterval(this, currentInterval, maxDelay);

            if (newDelayTick != currentInterval) {
                LazyTickLogic.setIntervalSafe(this, newDelayTick);
            }
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private void lazytick$onTickHead(CallbackInfo ci) {
        if (level == null || level.isClientSide) return;

        LowFreq_Schedule.RandomTick();

        NetworkSyncHelper.createLazyTick$syncPacketData(this,
                this.level, this.worldPosition, this.createLazyTick$getCurrentSuperTick(), ServerConfig.getCrafterRedstoneDelayMax());

        /*if (!level.isClientSide()) {
            System.out.println("Crafter:" + lazytick$redstoneTick + "/" + this.createLazyTick$getLazyTickInterval());
        }*/

    }

    // 仅针对MechanicalCrafterBlockEntity中的hasNeighborSignal的执行方法
    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;hasNeighborSignal(Lnet/minecraft/core/BlockPos;)Z"
            ),
            remap = false
    )
    private boolean lazytick$dynamicRedstoneCheck(Level level, BlockPos pos, Operation<Boolean> original) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyCrafterRedstone() || level.isClientSide) {
            return original.call(level, pos);
        }

        // Event-driven fast path: if no neighbor block/redstone update has occurred since our
        // last check, skip expensive 6-neighbor hasNeighborSignal() polling completely until
        // either neighborChanged() fires (0-tick latency!) or the rare 200-tick safety reconcile hits.
        if (!net.pinkcats.createlazytick.config.AblationFlags.ENABLE_L2) {
            int interval = this.createLazyTick$getCurrentSuperTick();
            if (interval > 1) {
                lazytick$redstoneTick++;
                if (lazytick$redstoneTick < interval) {
                    return this.lazytick$cachedSignal;
                }
                lazytick$redstoneTick = 0;
            }
        } else if (!this.lazytick$redstoneDirty && !IsServerReload) {
            int safetyInterval = this.createLazyTick$isDelayForced()
                    ? this.createLazyTick$getCurrentSuperTick()
                    : Math.max(CLT$SAFETY_RECONCILE_TICKS, ServerConfig.getCrafterRedstoneDelayMax());
            if (safetyInterval > 1) {
                lazytick$redstoneTick++;
                if (lazytick$redstoneTick < safetyInterval) {
                    return this.lazytick$cachedSignal;
                }
                lazytick$redstoneTick = 0;
            }
        } else {
            this.lazytick$redstoneDirty = false;
            this.lazytick$redstoneTick = 0;
        }

        long gameTime = level.getGameTime();

        if (IsServerReload) {
            lazytick$lastActiveTime = gameTime;
            LazyTickLogic.setIntervalSafe(this, 1);
            lazytick$redstoneTick = 0;
            return original.call(level, pos);
        }

        boolean realSignal = original.call(level, pos);
        this.lazytick$cachedSignal = realSignal;
        boolean changed = (realSignal != this.wasPoweredBefore);
        lazytick$updateInterval(changed, realSignal, gameTime);
        return realSignal;
    }

    @Override
    public List<Component> createLazyTick$getCustomTooltipInfo() {
        List<Component> tooltip = new ArrayList<>();

        int data = this.lazytick$getExtraData();
        boolean isPowered = CrafterExtraDataTool.unpackIsPowered(data);
        boolean isInWindow = CrafterExtraDataTool.unpackInWindow(data);
        boolean isDelayForced = CrafterExtraDataTool.unpackIsDelayForced(data);

        if (isPowered) {
            tooltip.add(Component.translatable("createlazytick.crafter.redstone_powered").withStyle(ChatFormatting.RED));
            if (!isDelayForced) {
                if (isInWindow) {
                    tooltip.add(Component.translatable("createlazytick.crafter.full_speed_window").withStyle(ChatFormatting.GREEN));
                } else {
                    tooltip.add(Component.translatable("createlazytick.crafter.idle_too_long").withStyle(ChatFormatting.RED));
                }
            } else {
                tooltip.add(Component.translatable("createlazytick.crafter.forced_control").withStyle(ChatFormatting.GRAY));
            }
        } else {
            tooltip.add(Component.translatable("createlazytick.crafter.redstone_unpowered").withStyle(ChatFormatting.DARK_GRAY));
            if (isInWindow) {
                if (isDelayForced) {
                    tooltip.add(Component.translatable("createlazytick.crafter.forced_control").withStyle(ChatFormatting.GRAY));
                } else {
                    tooltip.add(Component.translatable("createlazytick.crafter.fast_speed_window").withStyle(ChatFormatting.GREEN));
                }
            }
        }

        tooltip.add(Component.translatable("createlazytick.crafter.no_delay_full_slots").withStyle(ChatFormatting.GRAY));
        return tooltip;
    }
}
