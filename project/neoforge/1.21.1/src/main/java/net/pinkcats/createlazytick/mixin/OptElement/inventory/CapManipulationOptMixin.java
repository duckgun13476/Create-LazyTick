package net.pinkcats.createlazytick.mixin.OptElement.inventory;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.CapManipulationBehaviourBase;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Caches target and opposite BlockFace per BlockState identity in
 * CapManipulationBehaviourBase.findNewCapability(). Leaves getBlockEntity and
 * getCapability untouched for Sable's CapManipulationBehaviourBaseMixin.
 */
@Mixin(value = CapManipulationBehaviourBase.class, remap = false)
public abstract class CapManipulationOptMixin extends BlockEntityBehaviour {

    @Unique
    private BlockState clt$cachedState;

    @Unique
    private BlockFace clt$cachedTarget;

    @Unique
    private BlockFace clt$cachedOpposite;

    protected CapManipulationOptMixin(SmartBlockEntity be) {
        super(be);
    }

    @WrapOperation(
            method = "findNewCapability",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/inventory/CapManipulationBehaviourBase;getTarget()Lnet/createmod/catnip/math/BlockFace;"
            ),
            remap = false
    )
    private BlockFace clt$cachedTargetFace(
            CapManipulationBehaviourBase<?, ?> self,
            Operation<BlockFace> original
    ) {
        if (!ServerConfig.getEnableLazyTick()) {
            return original.call(self);
        }
        BlockState state = this.blockEntity.getBlockState();
        if (state == this.clt$cachedState && this.clt$cachedTarget != null) {
            return this.clt$cachedTarget;
        }
        BlockFace fresh = original.call(self);
        this.clt$cachedState = state;
        this.clt$cachedTarget = fresh;
        this.clt$cachedOpposite = null;
        return fresh;
    }

    @WrapOperation(
            method = "findNewCapability",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/createmod/catnip/math/BlockFace;getOpposite()Lnet/createmod/catnip/math/BlockFace;"
            ),
            remap = false
    )
    private BlockFace clt$cachedOppositeFace(BlockFace face, Operation<BlockFace> original) {
        if (ServerConfig.getEnableLazyTick() && face != null && face == this.clt$cachedTarget) {
            BlockFace opp = this.clt$cachedOpposite;
            if (opp == null) {
                opp = original.call(face);
                this.clt$cachedOpposite = opp;
            }
            return opp;
        }
        return original.call(face);
    }
}
