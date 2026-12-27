package net.pinkcats.createlazytick.mixin.Create;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.pinkcats.createlazytick.bridge.Create.ICltParkable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Wakes parked kinetic block entities when KineticNetwork marks networkDirty
 * during add() or remove().
 */
@Mixin(value = KineticNetwork.class, remap = false)
public class KineticNetworkWakeMixin {

    @Inject(method = {"add", "remove"}, at = @At("HEAD"), remap = false)
    private void clt$wakeOnNetworkChange(KineticBlockEntity be, CallbackInfo ci) {
        if (be instanceof ICltParkable parkable && parkable.clt$isParked()) {
            parkable.clt$wakeTicker();
        }
    }
}
