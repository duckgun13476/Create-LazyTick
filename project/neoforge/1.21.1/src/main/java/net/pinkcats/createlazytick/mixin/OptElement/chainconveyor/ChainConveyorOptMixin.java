package net.pinkcats.createlazytick.mixin.OptElement.chainconveyor;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

/**
 * Eliminates dead server-side ArrayList + ChainConveyorBB + ChainConveyorOBB + Vec3
 * allocations inside updateChainShapes() on lazyTick(), while keeping connectionStats
 * lazily initialized via prepareStats().
 */
@Mixin(value = ChainConveyorBlockEntity.class, remap = false)
public abstract class ChainConveyorOptMixin extends KineticBlockEntity {

    @Shadow(remap = false)
    public Map<BlockPos, ?> connectionStats;

    @Shadow(remap = false)
    public abstract void prepareStats();

    protected ChainConveyorOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapWithCondition(
            method = "lazyTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/chainConveyor/ChainConveyorBlockEntity;updateChainShapes()V"
            ),
            remap = false
    )
    private boolean clt$skipServerChainShapes(ChainConveyorBlockEntity self) {
        if (ServerConfig.getEnableLazyTick() && this.level != null && !this.level.isClientSide) {
            if (this.connectionStats == null) {
                this.prepareStats();
            }
            return false;
        }
        return true;
    }
}
