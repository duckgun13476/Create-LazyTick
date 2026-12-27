package net.pinkcats.createlazytick.mixin.OptElement.millstone;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips the 9-slot outputInv full-check loop on idle Millstones (timer at most 0 and empty input).
 */
@Mixin(value = MillstoneBlockEntity.class, remap = false)
public abstract class MillstoneOptMixin extends KineticBlockEntity {

    @Shadow(remap = false)
    public ItemStackHandler inputInv;

    @Shadow(remap = false)
    public int timer;

    protected MillstoneOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;tick()V",
                    shift = At.Shift.AFTER
            ),
            cancellable = true,
            remap = false
    )
    private void clt$skipIdleOutputScan(CallbackInfo ci) {
        if (ServerConfig.getEnableLazyTick()
                && this.level != null
                && !this.level.isClientSide
                && this.timer <= 0
                && this.inputInv.getStackInSlot(0).isEmpty()) {
            ci.cancel();
        }
    }
}
