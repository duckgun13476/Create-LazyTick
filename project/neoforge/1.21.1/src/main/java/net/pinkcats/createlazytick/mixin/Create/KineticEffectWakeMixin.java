package net.pinkcats.createlazytick.mixin.Create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticEffectHandler;
import net.pinkcats.createlazytick.bridge.Create.ICltKineticFastState;
import net.pinkcats.createlazytick.bridge.Create.ICltParkable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Wakes parked kinetic block entities and flags pending effects when rotation indicator particles are queued.
 */
@Mixin(value = KineticEffectHandler.class, remap = false)
public class KineticEffectWakeMixin {

    @Shadow(remap = false)
    KineticBlockEntity kte;

    @Inject(method = "queueRotationIndicators", at = @At("HEAD"), remap = false)
    private void clt$wakeOnRotationIndicators(CallbackInfo ci) {
        if (this.kte instanceof ICltKineticFastState fastState) {
            fastState.clt$markPendingEffects();
        }
        if (this.kte instanceof ICltParkable parkable && parkable.clt$isParked()) {
            parkable.clt$wakeTicker();
        }
    }
}
