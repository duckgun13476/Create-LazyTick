package net.pinkcats.createlazytick.mixin.OptElement.belt;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes itemHandler on BeltBlockEntity to ensure slave belt segments only fast-skip
 * after initializeItemHandler() has completed.
 */
@Mixin(value = BeltBlockEntity.class, remap = false)
public interface BeltSlaveAccessor {
    @Accessor(value = "itemHandler", remap = false)
    IItemHandler clt$getItemHandler();
}
