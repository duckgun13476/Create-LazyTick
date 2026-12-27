package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import com.simibubi.create.foundation.advancement.CreateAdvancement;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Optimizes OpenEndedPipe.removeFluidFromSpace() safely and composably:
 * 1. Skips repeated AdvancementBehaviour.tryAward(WATER_SUPPLY) BlockEntity lookups
 *    once WATER_SUPPLY has already been awarded on this pipe instance.
 * 2. Wraps VanillaFluidTargets.drainBlock() to cache the last confirmed non-drainable
 *    stateless BlockState (exact reference equality) for simulate=true probes, preserving
 *    compatibility with Sable sublevel redirection, CreateDragonsPlus, and CreateSchematicChecker.
 */
@Mixin(value = OpenEndedPipe.class, remap = false)
public abstract class OpenEndedPipeOptMixin {

    @Unique
    private boolean clt$waterSupplyAwarded = false;

    @Unique
    private BlockState clt$lastEmptyState = null;

    @WrapOperation(
            method = "removeFluidFromSpace",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/advancement/AdvancementBehaviour;tryAward(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lcom/simibubi/create/foundation/advancement/CreateAdvancement;)V"
            ),
            remap = false
    )
    private void clt$awardWaterSupplyOnce(
            BlockGetter reader,
            BlockPos pos,
            CreateAdvancement advancement,
            Operation<Void> original
    ) {
        if (ServerConfig.getEnableLazyTick() && advancement == AllAdvancements.WATER_SUPPLY) {
            if (this.clt$waterSupplyAwarded) {
                return;
            }
            this.clt$waterSupplyAwarded = true;
        }
        original.call(reader, pos, advancement);
    }

    @WrapOperation(
            method = "removeFluidFromSpace",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/fluids/pipes/VanillaFluidTargets;drainBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/neoforged/neoforge/fluids/FluidStack;"
            ),
            remap = false
    )
    private FluidStack clt$cacheEmptyVanillaDrain(
            Level level,
            BlockPos pos,
            BlockState state,
            boolean simulate,
            Operation<FluidStack> original
    ) {
        if (simulate
                && ServerConfig.getEnableLazyTick()
                && ServerConfig.getEnableLazyFluid()
                && !state.hasBlockEntity()
                && state.getFluidState().isEmpty()) {
            if (state == this.clt$lastEmptyState) {
                return FluidStack.EMPTY;
            }
            FluidStack res = original.call(level, pos, state, simulate);
            if (res != null && res.isEmpty()) {
                this.clt$lastEmptyState = state;
            } else {
                this.clt$lastEmptyState = null;
            }
            return res;
        }
        this.clt$lastEmptyState = null;
        return original.call(level, pos, state, simulate);
    }
}
