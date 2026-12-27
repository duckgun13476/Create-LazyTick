package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.simibubi.create.content.fluids.pipes.valve.FluidValveBlock;
import com.simibubi.create.content.fluids.pipes.valve.FluidValveBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips redundant server-side LerpedFloat.tickChaser() and ENABLED property checks
 * on settled FluidValveBlockEntities until speed or NBT changes.
 */
@Mixin(value = FluidValveBlockEntity.class, remap = false)
public abstract class FluidValveOptMixin extends KineticBlockEntity {

    @Shadow(remap = false)
    LerpedFloat pointer;

    @Unique
    private BlockState clt$settledValveState;

    protected FluidValveOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "onSpeedChanged", at = @At("RETURN"), remap = false)
    private void clt$invalidateValveOnSpeed(float previousSpeed, CallbackInfo ci) {
        this.clt$settledValveState = null;
    }

    @Inject(method = "read", at = @At("RETURN"), remap = false)
    private void clt$invalidateValveOnRead(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        this.clt$settledValveState = null;
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/createmod/catnip/animation/LerpedFloat;tickChaser()V"
            ),
            cancellable = true,
            remap = false
    )
    private void clt$skipSettledServerValveTick(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick()
                || this.level == null
                || this.level.isClientSide
                || !this.pointer.settled()) {
            return;
        }
        BlockState state = this.getBlockState();
        if (state == this.clt$settledValveState) {
            ci.cancel();
            return;
        }
        if (state.getBlock() instanceof FluidValveBlock) {
            boolean enabled = state.getValue(FluidValveBlock.ENABLED);
            float val = this.pointer.getValue();
            if (!(enabled && val == 0f) && !(!enabled && val == 1f)) {
                this.clt$settledValveState = state;
                ci.cancel();
            }
        }
    }
}
