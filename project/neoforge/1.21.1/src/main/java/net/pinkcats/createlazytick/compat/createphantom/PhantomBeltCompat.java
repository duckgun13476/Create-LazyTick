package net.pinkcats.createlazytick.compat.createphantom;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import net.neoforged.fml.ModList;
import net.pinkcats.createlazytick.mixin.compat.createphantom.AirCourierBeltHooksInvoker;

public final class PhantomBeltCompat {
    private static final boolean LOADED = ModList.get().isLoaded("createphantom");

    private PhantomBeltCompat() {}

    public static boolean tryLaunch(BeltBlockEntity belt, TransportedItemStack stack, float nextOffset) {
        return LOADED && AirCourierBeltHooksInvoker.createLazyTick$tryLaunchCourierAtEnd(belt, stack, nextOffset);
    }
}
