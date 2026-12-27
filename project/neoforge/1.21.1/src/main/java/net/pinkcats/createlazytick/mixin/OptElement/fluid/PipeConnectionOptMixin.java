package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.PipeConnection;
import net.createmod.catnip.data.Couple;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Function;

/**
 * Eliminates lambda, Couple, and zero-Float allocations in PipeConnection.addPressure()
 * and PipeConnection.wipePressure().
 */
@Mixin(value = PipeConnection.class, remap = false)
public abstract class PipeConnectionOptMixin {

    @Unique
    private static final Float CLT$ZERO = Float.valueOf(0.0f);

    @Shadow(remap = false)
    Couple<Float> pressure;

    @Inject(method = "addPressure", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$addPressureZeroAlloc(boolean inbound, float amount, CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || this.pressure == null) {
            return;
        }
        if (amount == 0.0f) {
            ci.cancel();
            return;
        }
        Float current = this.pressure.get(inbound);
        float next = (current == null ? 0.0f : current.floatValue()) + amount;
        this.pressure.set(inbound, next == 0.0f ? CLT$ZERO : Float.valueOf(next));
        ci.cancel();
    }

    @WrapOperation(
            method = "wipePressure",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/createmod/catnip/data/Couple;replace(Ljava/util/function/Function;)V"
            ),
            remap = false
    )
    private void clt$wipePressureZeroAlloc(Couple<Float> couple, Function<Float, Float> fn, Operation<Void> original) {
        if (!ServerConfig.getEnableLazyTick()) {
            original.call(couple, fn);
            return;
        }
        couple.setFirst(CLT$ZERO);
        couple.setSecond(CLT$ZERO);
    }
}
