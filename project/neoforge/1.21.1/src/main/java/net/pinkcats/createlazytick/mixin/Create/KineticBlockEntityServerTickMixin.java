package net.pinkcats.createlazytick.mixin.Create;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticEffectHandler;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = KineticBlockEntity.class, remap = false)
public abstract class KineticBlockEntityServerTickMixin extends SmartBlockEntity {

    protected KineticBlockEntityServerTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapWithCondition(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/base/KineticEffectHandler;tick()V"
            ),
            remap = false
    )
    private boolean clt$skipIdleServerKineticEffects(KineticEffectHandler effects) {
        if (ServerConfig.getEnableLazyTick()
                && effects != null
                && effects.getClass() == KineticEffectHandler.class
                && this.level != null
                && !this.level.isClientSide
                && ((KineticEffectHandlerAccessor) effects).clt$getParticleSpawnCountdown() <= 0) {
            return false;
        }
        return true;
    }
}
