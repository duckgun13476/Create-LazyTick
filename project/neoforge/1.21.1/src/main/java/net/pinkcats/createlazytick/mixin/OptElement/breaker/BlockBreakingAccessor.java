package net.pinkcats.createlazytick.mixin.OptElement.breaker;

import com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes progress fields on BlockBreakingKineticBlockEntity for safe stopped-drill parking checks.
 */
@Mixin(value = BlockBreakingKineticBlockEntity.class, remap = false)
public interface BlockBreakingAccessor {
    @Accessor(value = "ticksUntilNextProgress", remap = false)
    int clt$getTicksUntilNextProgress();

    @Accessor(value = "destroyProgress", remap = false)
    int clt$getDestroyProgress();
}
