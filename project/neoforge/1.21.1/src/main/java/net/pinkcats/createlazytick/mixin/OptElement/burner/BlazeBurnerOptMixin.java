package net.pinkcats.createlazytick.mixin.OptElement.burner;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Skips redundant per-tick updateBlockState() calls on burning Blaze Burners when
 * activeFuel == NORMAL and neither the blockstate nor the fading threshold (remainingBurnTime below 125)
 * has changed since the last sync.
 */
@Mixin(value = BlazeBurnerBlockEntity.class, remap = false)
public abstract class BlazeBurnerOptMixin extends SmartBlockEntity {

    @Shadow(remap = false)
    protected BlazeBurnerBlockEntity.FuelType activeFuel;

    @Shadow(remap = false)
    protected int remainingBurnTime;

    @Unique
    private BlockState clt$lastSyncedState;

    @Unique
    private boolean clt$lastWasFading;

    protected BlazeBurnerOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/processing/burner/BlazeBurnerBlockEntity;updateBlockState()V"
            ),
            remap = false
    )
    private void clt$skipUnchangedBurnerStateUpdate(BlazeBurnerBlockEntity self, Operation<Void> original) {
        if (ServerConfig.getEnableLazyTick()
                && this.level != null
                && !this.level.isClientSide
                && this.activeFuel == BlazeBurnerBlockEntity.FuelType.NORMAL) {
            BlockState state = this.getBlockState();
            boolean isFading = this.remainingBurnTime < 125;
            if (state == this.clt$lastSyncedState && isFading == this.clt$lastWasFading) {
                return;
            }
            original.call(self);
            this.clt$lastSyncedState = this.getBlockState();
            this.clt$lastWasFading = isFading;
            return;
        }
        this.clt$lastSyncedState = null;
        original.call(self);
    }
}
