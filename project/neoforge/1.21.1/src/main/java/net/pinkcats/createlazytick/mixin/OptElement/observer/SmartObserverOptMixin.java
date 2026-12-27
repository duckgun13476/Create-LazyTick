package net.pinkcats.createlazytick.mixin.OptElement.observer;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.redstone.smartObserver.SmartObserverBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Optimizes SmartObserverBlockEntity.tick():
 * 1. Caches the observed target BlockPos keyed by exact BlockState identity.
 * 2. Caches the last non-matching Block + full Filter ItemStack so per-tick monitoring of
 *    unchanged blocks (chests, vaults, belts, stone, etc.) skips `new ItemStack(block)` and `filtering.test(...)`.
 */
@Mixin(value = SmartObserverBlockEntity.class, remap = false)
public abstract class SmartObserverOptMixin extends SmartBlockEntity {

    @Shadow(remap = false)
    private FilteringBehaviour filtering;

    @Unique
    private BlockState clt$cachedObserverState;

    @Unique
    private BlockPos clt$cachedTargetPos;

    @Unique
    private Block clt$lastNonMatchingBlock;

    @Unique
    private ItemStack clt$lastBlockFilter = ItemStack.EMPTY;

    @Unique
    private Block clt$pendingBlock;

    protected SmartObserverOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;"
            ),
            remap = false
    )
    private BlockPos clt$cacheTargetPos(BlockPos pos, Direction dir, Operation<BlockPos> original) {
        if (ServerConfig.getEnableLazyTick() && pos.equals(this.worldPosition)) {
            BlockState state = this.getBlockState();
            if (state == this.clt$cachedObserverState && this.clt$cachedTargetPos != null) {
                return this.clt$cachedTargetPos;
            }
            BlockPos rel = original.call(pos, dir);
            this.clt$cachedObserverState = state;
            this.clt$cachedTargetPos = rel;
            return rel;
        }
        return original.call(pos, dir);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/Block;asItem()Lnet/minecraft/world/item/Item;"
            ),
            remap = false
    )
    private Item clt$skipCachedNonMatchingBlock(Block block, Operation<Item> original) {
        if (ServerConfig.getEnableLazyTick()) {
            ItemStack filter = this.filtering.getFilter();
            if (block == this.clt$lastNonMatchingBlock
                    && ItemStack.isSameItemSameComponents(filter, this.clt$lastBlockFilter)) {
                return null;
            }
            this.clt$pendingBlock = block;
        }
        return original.call(block);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/filtering/FilteringBehaviour;test(Lnet/minecraft/world/item/ItemStack;)Z",
                    ordinal = 0
            ),
            remap = false
    )
    private boolean clt$recordBlockFilterResult(
            FilteringBehaviour behaviour,
            ItemStack stack,
            Operation<Boolean> original
    ) {
        boolean matched = original.call(behaviour, stack);
        if (this.clt$pendingBlock != null) {
            if (!matched) {
                this.clt$lastNonMatchingBlock = this.clt$pendingBlock;
                this.clt$lastBlockFilter = behaviour.getFilter().copy();
            } else {
                this.clt$lastNonMatchingBlock = null;
            }
            this.clt$pendingBlock = null;
        }
        return matched;
    }
}
