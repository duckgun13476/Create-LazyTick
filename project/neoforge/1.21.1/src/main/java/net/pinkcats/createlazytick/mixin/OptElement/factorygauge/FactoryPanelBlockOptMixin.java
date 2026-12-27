package net.pinkcats.createlazytick.mixin.OptElement.factorygauge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Caches the behind-panel BlockPos in FactoryPanelBlockEntity.lazyTick() and
 * getRestockedPackager() keyed by exact BlockState and Direction identity to
 * avoid repeated BlockPos allocations.
 */
@Mixin(value = FactoryPanelBlockEntity.class, remap = false)
public abstract class FactoryPanelBlockOptMixin extends SmartBlockEntity {

    @Unique
    private BlockState clt$cachedState;

    @Unique
    private Direction clt$cachedDir;

    @Unique
    private BlockPos clt$cachedBehindPos;

    protected FactoryPanelBlockOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(
            method = {"lazyTick", "getRestockedPackager"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos clt$cachedBehindPanelPos(BlockPos pos, Direction dir, Operation<BlockPos> original) {
        if (ServerConfig.getEnableLazyTick() && pos == this.worldPosition) {
            BlockState state = this.getBlockState();
            if (state == this.clt$cachedState
                    && dir == this.clt$cachedDir
                    && this.clt$cachedBehindPos != null) {
                return this.clt$cachedBehindPos;
            }
            BlockPos fresh = original.call(pos, dir);
            this.clt$cachedState = state;
            this.clt$cachedDir = dir;
            this.clt$cachedBehindPos = fresh;
            return fresh;
        }
        return original.call(pos, dir);
    }
}
