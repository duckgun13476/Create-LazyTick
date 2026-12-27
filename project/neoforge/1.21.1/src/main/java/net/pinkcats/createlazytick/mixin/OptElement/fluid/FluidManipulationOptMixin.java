package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.simibubi.create.content.fluids.transfer.FluidManipulationBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.pinkcats.createlazytick.helper.DequeBackedList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Replaces Create's ArrayList BFS frontier with DequeBackedList to turn remove(0)
 * from O(N) shifting into O(1) polling during large water/lava pool searches.
 */
@Mixin(value = FluidManipulationBehaviour.class, remap = false)
public abstract class FluidManipulationOptMixin {

    @Shadow(remap = false)
    List<FluidManipulationBehaviour.BlockPosEntry> frontier;

    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void clt$useDequeFrontier(SmartBlockEntity be, CallbackInfo ci) {
        this.frontier = new DequeBackedList<>();
    }
}
