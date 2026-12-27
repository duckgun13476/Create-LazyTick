package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips the per-tick capturing BiConsumer lambda allocation and Couple.forEachWithContext()
 * in PumpBlockEntity.tick() when neither side has a pending pressure update.
 */
@Mixin(value = PumpBlockEntity.class, remap = false)
public abstract class PumpTickOptMixin extends KineticBlockEntity {

    @Shadow(remap = false)
    Couple<MutableBoolean> sidesToUpdate;

    protected PumpTickOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "FIELD",
                    target = "Lcom/simibubi/create/content/fluids/pump/PumpBlockEntity;sidesToUpdate:Lnet/createmod/catnip/data/Couple;"
            ),
            cancellable = true,
            remap = false
    )
    private void clt$skipIdleSidesToUpdate(CallbackInfo ci) {
        if (ServerConfig.getEnableLazyTick()
                && this.sidesToUpdate != null
                && this.sidesToUpdate.getFirst().isFalse()
                && this.sidesToUpdate.getSecond().isFalse()) {
            ci.cancel();
        }
    }
}
