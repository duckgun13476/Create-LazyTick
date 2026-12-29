package net.pinkcats.createlazytick.mixin.Create;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntityTicker;
import net.minecraft.world.level.Level;
import net.pinkcats.createlazytick.Channel.ClockSyncPacket;
import net.pinkcats.createlazytick.bridge.Create.CltHooks;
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
    private boolean clt$gateServerTick(SmartBlockEntity smartBE) {
        if (!ServerConfig.getEnableLazyTick()) return true;
        byte mask = ((CltHooks.Smart) smartBE).clt$getOuterDispatchMask();
        if ((mask & 1) != 0 && ((CltHooks.OuterSkip) smartBE).clt$tryOuterSkip()) {
            return false;
        }
        if ((mask & 4) != 0 && !ClockSyncPacket.hasPendingRequests()) {
            Level level = smartBE.getLevel();
            if (level != null && !level.isClientSide
                    && ((CltHooks.Sleepable) smartBE).clt$trySkipServerTick(level, smartBE.getBlockPos(), smartBE.getBlockState())) {
                return false;
            }
        }
        return (mask & 2) == 0 || !((CltHooks.CustomTick) smartBE).clt$tryCustomTick();
    }
}
