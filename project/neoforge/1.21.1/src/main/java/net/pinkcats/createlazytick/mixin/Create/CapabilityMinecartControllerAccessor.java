package net.pinkcats.createlazytick.mixin.Create;

import com.simibubi.create.content.contraptions.minecart.capability.CapabilityMinecartController;
import net.createmod.catnip.data.WorldAttached;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.UUID;

@Mixin(value = CapabilityMinecartController.class, remap = false)
public interface CapabilityMinecartControllerAccessor {

    @Accessor(value = "queuedAdditions", remap = false)
    static WorldAttached<List<AbstractMinecart>> clt$getQueuedAdditions() {
        throw new AssertionError();
    }

    @Accessor(value = "queuedUnloads", remap = false)
    static WorldAttached<List<UUID>> clt$getQueuedUnloads() {
        throw new AssertionError();
    }
}
