package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.simibubi.create.content.fluids.transfer.FluidManipulationBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = FluidManipulationBehaviour.class, remap = false)
public interface FluidManipulationAccessor {
    @Accessor(value = "revalidateIn", remap = false)
    void clt$setRevalidateIn(int value);
}
