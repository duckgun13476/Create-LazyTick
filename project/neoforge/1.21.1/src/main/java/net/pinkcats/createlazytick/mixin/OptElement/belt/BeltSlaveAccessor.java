package net.pinkcats.createlazytick.mixin.OptElement.belt;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = BeltBlockEntity.class, remap = false)
public interface BeltSlaveAccessor {
    @Accessor("itemHandler") IItemHandler clt$getItemHandler();
}
