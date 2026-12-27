package net.pinkcats.createlazytick.mixin.OptElement.breaker;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Reuses the cached breakingPos on idle/cooldown ticks (ticksUntilNextProgress != 0) when
 * BlockState identity is unchanged, skipping both BlockPos.relative allocation and Sable's
 * sublevel lookup when tick() will immediately return without reading breakingPos.
 * Active probe ticks (ticksUntilNextProgress == 0) always call original.call(self).
 */
@Mixin(value = BlockBreakingKineticBlockEntity.class, remap = false)
public abstract class BlockBreakingOptMixin extends KineticBlockEntity {

    @Shadow(remap = false)
    protected BlockPos breakingPos;

    @Shadow(remap = false)
    protected int ticksUntilNextProgress;

    @Unique
    private BlockState clt$lastBreakingState;

    protected BlockBreakingOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/base/BlockBreakingKineticBlockEntity;getBreakingPos()Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos clt$reuseIdleBreakingPos(
            BlockBreakingKineticBlockEntity self,
            Operation<BlockPos> original
    ) {
        BlockState state = this.getBlockState();
        if (ServerConfig.getEnableLazyTick()
                && this.breakingPos != null
                && this.ticksUntilNextProgress != 0
                && state == this.clt$lastBreakingState) {
            return this.breakingPos;
        }
        BlockPos result = original.call(self);
        this.clt$lastBreakingState = state;
        return result;
    }
}
