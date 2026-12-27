package net.pinkcats.createlazytick.mixin.OptElement.train;

import com.simibubi.create.content.trains.signal.SignalBlock;
import com.simibubi.create.content.trains.signal.SignalBlockEntity;
import com.simibubi.create.content.trains.signal.SignalBoundary;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the two per-tick Optional.ifPresent + capturing lambda allocations in
 * SignalBlockEntity.tick() with direct hasProperty()/getValue() checks.
 */
@Mixin(value = SignalBlockEntity.class, remap = false)
public abstract class SignalOptMixin extends SmartBlockEntity {

    @Shadow(remap = false)
    private boolean lastReportedPower;

    @Shadow(remap = false)
    public abstract SignalBoundary getSignal();

    @Shadow(remap = false)
    public abstract void enterState(SignalBlockEntity.SignalState state);

    @Shadow(remap = false)
    public abstract void setOverlay(SignalBlockEntity.OverlayState state);

    protected SignalOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/trains/signal/SignalBlockEntity;getBlockState()Lnet/minecraft/world/level/block/state/BlockState;"
            ),
            cancellable = true,
            remap = false
    )
    private void clt$allocFreeSignalUpdate(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick()) {
            return;
        }
        SignalBoundary signal = this.getSignal();
        if (signal == null || this.level == null) {
            return;
        }
        BlockState blockState = this.getBlockState();
        if (blockState.hasProperty(SignalBlock.POWERED)) {
            boolean powered = blockState.getValue(SignalBlock.POWERED);
            if (this.lastReportedPower != powered) {
                this.lastReportedPower = powered;
                signal.updateBlockEntityPower((SignalBlockEntity) (Object) this);
                this.notifyUpdate();
            }
        }
        if (blockState.hasProperty(SignalBlock.TYPE)) {
            SignalBlock.SignalType currentType = blockState.getValue(SignalBlock.TYPE);
            SignalBlock.SignalType targetType = signal.getTypeFor(this.worldPosition);
            if (currentType != targetType) {
                this.level.setBlock(this.worldPosition, blockState.setValue(SignalBlock.TYPE, targetType), 3);
                this.refreshBlockState();
            }
        }
        this.enterState(signal.getStateFor(this.worldPosition));
        this.setOverlay(signal.getOverlayFor(this.worldPosition));
        ci.cancel();
    }
}
