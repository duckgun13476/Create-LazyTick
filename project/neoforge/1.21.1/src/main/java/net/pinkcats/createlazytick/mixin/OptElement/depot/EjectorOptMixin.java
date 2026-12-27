package net.pinkcats.createlazytick.mixin.OptElement.depot;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.logistics.depot.EjectorBlockEntity;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Avoids empty iterator allocations in EjectorBlockEntity.tick() without
 * cancelling tick(), preserving Sable's EjectorBlockEntityMixin hooks.
 */
@Mixin(value = EjectorBlockEntity.class, remap = false)
public abstract class EjectorOptMixin {

    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/List;iterator()Ljava/util/Iterator;"
            ),
            remap = false
    )
    private Iterator<?> clt$emptyIterator(List<?> list, Operation<Iterator<?>> original) {
        if (ServerConfig.getEnableLazyTick() && list.isEmpty()) {
            return Collections.emptyIterator();
        }
        return original.call(list);
    }
}
