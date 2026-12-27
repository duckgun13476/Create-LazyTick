package net.pinkcats.createlazytick.mixin.OptElement.fan;

import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.minecraft.world.entity.Entity;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(value = AirCurrent.class, remap = false)
public interface AirCurrentAccessor {
    @Accessor("caughtEntities")
    List<Entity> clt$getCaughtEntities();

    @Accessor("affectedItemHandlers")
    List<Pair<TransportedItemStackHandlerBehaviour, FanProcessingType>> clt$getAffectedItemHandlers();
}
