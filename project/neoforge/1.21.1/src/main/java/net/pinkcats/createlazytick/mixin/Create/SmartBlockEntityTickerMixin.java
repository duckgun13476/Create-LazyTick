package net.pinkcats.createlazytick.mixin.Create;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntityTicker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.Channel.ClockSyncPacket;
import net.pinkcats.createlazytick.bridge.Create.ICltCustomTick;
import net.pinkcats.createlazytick.bridge.Create.ICltParkable;
import net.pinkcats.createlazytick.bridge.Create.ICltSleepable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartDispatch;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SmartBlockEntityTicker.class, remap = false)
public class SmartBlockEntityTickerMixin {

    @WrapWithCondition(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/blockEntity/SmartBlockEntity;tick()V"
            ),
            remap = false
    )
    private boolean clt$gateSleepableServerTick(SmartBlockEntity smartBE) {
        if (ServerConfig.getEnableLazyTick()) {
            ICltSmartDispatch dispatch = (ICltSmartDispatch) smartBE;
            byte mask = dispatch.clt$getOuterDispatchMask();
            if ((mask & 1) != 0
                    && (AblationFlags.ENABLE_TICKER_PARKING || AblationFlags.ENABLE_KINETIC_FAST_SKIP || AblationFlags.ENABLE_P3_FAST_PATHS)
                    && ((ICltParkable) smartBE).clt$tryOuterSkipOrPark()) {
                return false;
            }
            if (AblationFlags.ENABLE_L4
                    && !ClockSyncPacket.hasPendingRequests()
                    && smartBE instanceof ICltSleepable sleepable) {
                Level level = smartBE.getLevel();
                if (level != null && !level.isClientSide) {
                    BlockPos pos = smartBE.getBlockPos();
                    BlockState state = smartBE.getBlockState();
                    if (sleepable.clt$trySkipServerTick(level, pos, state)) {
                        return false;
                    }
                }
            }
            if ((mask & 2) != 0 && ((ICltCustomTick) smartBE).clt$tryCustomTick()) {
                return false;
            }
        }
        return true;
    }
}
