package net.pinkcats.createlazytick.mixin.OptElement.depot;

import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.bridge.Create.ICltIdleCheck;
import net.pinkcats.createlazytick.bridge.Create.ICltSleepable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartInitialized;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(DepotBlockEntity.class)
public abstract class DepotBlockEntityMixin extends SmartBlockEntity implements ICltSleepable {

    @Shadow(remap = false)
    DepotBehaviour depotBehaviour;

    public DepotBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean clt$trySkipServerTick(Level level, BlockPos pos, BlockState state) {
        return ServerConfig.getEnableLazyDepot()
                && ((ICltSmartInitialized) this).clt$isInitialized()
                && this.depotBehaviour instanceof ICltIdleCheck idle
                && idle.clt$isIdle();
    }

    @Inject(method = "addBehaviours", at = @At("RETURN"), remap = false)
    private void lazytick$addScrollBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        // Disabled for Depot: avoid Create ValueSettings UI channel path in mixin.
        // Custom Nut UI is opened from LazyTickClockItem.useOn().
    }

}
