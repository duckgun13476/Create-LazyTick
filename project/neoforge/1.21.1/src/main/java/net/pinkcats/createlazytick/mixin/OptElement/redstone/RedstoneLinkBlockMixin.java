package net.pinkcats.createlazytick.mixin.OptElement.redstone;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlockEntity;
import net.pinkcats.createlazytick.redstone.RedstoneLinkRefreshAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Limit only Create's ordinary block-update transmission, not explicit callers. */
@Mixin(RedstoneLinkBlock.class)
public abstract class RedstoneLinkBlockMixin {

    @WrapOperation(
            method = "lambda$updateTransmittedSignal$1",
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/redstone/link/RedstoneLinkBlockEntity;transmit(I)V"),
            remap = false
    )
    private static void createLazyTick$limitUnchangedBlockUpdate(
            RedstoneLinkBlockEntity blockEntity, int signal, Operation<Void> original) {
        if (((RedstoneLinkRefreshAccess) blockEntity).createLazyTick$allowRegularTransmission(signal)) {
            original.call(blockEntity, signal);
        }
    }
}
