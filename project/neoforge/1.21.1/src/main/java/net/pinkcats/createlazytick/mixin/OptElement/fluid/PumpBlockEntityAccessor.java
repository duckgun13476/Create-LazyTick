package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = PumpBlockEntity.class, remap = false)
public interface PumpBlockEntityAccessor {

    @Invoker(value = "isFront", remap = false)
    boolean clt$isFront(Direction side);
}
