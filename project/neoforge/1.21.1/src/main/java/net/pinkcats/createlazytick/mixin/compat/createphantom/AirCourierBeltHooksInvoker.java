package net.pinkcats.createlazytick.mixin.compat.createphantom;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Optional bridge: the target and this invoker are unused when Phantom is absent. */
@Pseudo
@Mixin(targets = "com.yision.phantom.logistics.courier.AirCourierBeltHooks", remap = false)
public interface AirCourierBeltHooksInvoker {
    @Invoker("tryLaunchCourierAtEnd")
    static boolean createLazyTick$tryLaunchCourierAtEnd(BeltBlockEntity belt,
                                                       TransportedItemStack stack, float nextOffset) {
        throw new AssertionError("Phantom belt invoker was not transformed");
    }
}
