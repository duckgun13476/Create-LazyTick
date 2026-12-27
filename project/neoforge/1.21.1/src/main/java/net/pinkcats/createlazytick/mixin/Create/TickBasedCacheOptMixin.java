package net.pinkcats.createlazytick.mixin.Create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.utility.TickBasedCache;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.apache.commons.lang3.mutable.MutableInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Replaces TickBasedCache.cleanUp()'s temporary HashSet and multi-lambda passes
 * with an in-place iterator removal loop.
 */
@Mixin(value = TickBasedCache.class, remap = false)
public abstract class TickBasedCacheOptMixin {

    @Shadow(remap = false)
    private Map<Object, MutableInt> timestamps;

    @Shadow(remap = false)
    private ConcurrentHashMap<Object, Object> map;

    @Shadow(remap = false)
    private int ticksUntilTimeout;

    @Shadow(remap = false)
    private boolean resetTimerOnAccess;

    @Shadow(remap = false)
    public abstract int ticks();

    @Unique
    private void clt$cleanUpInPlace() {
        if (this.timestamps.isEmpty()) {
            return;
        }
        int now = this.ticks();
        int cutoff = now - this.ticksUntilTimeout;
        Iterator<Map.Entry<Object, MutableInt>> it = this.timestamps.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Object, MutableInt> entry = it.next();
            MutableInt ts = entry.getValue();
            if (ts.intValue() < cutoff) {
                it.remove();
                this.map.remove(entry.getKey());
            } else if (this.resetTimerOnAccess) {
                ts.setValue(now);
            }
        }
    }

    @WrapOperation(
            method = "size",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/utility/TickBasedCache;cleanUp()V"
            ),
            remap = false
    )
    private void clt$cleanUpInPlaceFromSize(TickBasedCache<?, ?> self, Operation<Void> original) {
        if (!ServerConfig.getEnableLazyTick()) {
            original.call(self);
            return;
        }
        this.clt$cleanUpInPlace();
    }

    @Inject(method = "cleanUp", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$cleanUpInPlaceHead(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick()) {
            return;
        }
        this.clt$cleanUpInPlace();
        ci.cancel();
    }
}
