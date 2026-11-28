package net.pinkcats.createlazytick.mixin.OptElement.depot;

import com.simibubi.create.content.logistics.block.depot.DepotTileEntity;
import com.simibubi.create.foundation.tileEntity.SmartTileEntity;
import com.simibubi.create.foundation.tileEntity.TileEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(DepotTileEntity.class)
public abstract class DepotBlockEntityMixin extends SmartTileEntity {

    public DepotBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "addBehaviours", at = @At("RETURN"), remap = false)
    private void lazytick$addScrollBehaviour(List<TileEntityBehaviour> behaviours, CallbackInfo ci) {
        // Disabled for Depot: avoid Create ValueSettings UI channel path in mixin.
        // Custom Nut UI is opened from LazyTickClockItem.useOn().
    }
}
