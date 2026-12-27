package net.pinkcats.createlazytick.mixin.OptElement.fan;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.fan.NozzleBlockEntity;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Avoids empty iterator allocations in NozzleBlockEntity.tick().
 * Leaves VecHelper.getCenterOf untouched for Sable's NozzleBEFixesMixin.
 */
@Mixin(value = NozzleBlockEntity.class, remap = false)
public abstract class NozzleOptMixin {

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
