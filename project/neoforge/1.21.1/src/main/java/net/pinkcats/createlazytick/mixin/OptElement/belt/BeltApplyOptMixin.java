package net.pinkcats.createlazytick.mixin.OptElement.belt;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import net.minecraft.world.item.ItemStack;
import net.pinkcats.createlazytick.config.AblationFlags;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Eliminates wasted ItemStack.copy() and PatchedDataComponentMap.copy() allocations in
 * BeltInventory.applyToEachWithin() when a transported item is outside the target distance window.
 */
@Mixin(value = BeltInventory.class, remap = false)
public abstract class BeltApplyOptMixin {

    @WrapOperation(
            method = "applyToEachWithin",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"
            ),
            remap = false
    )
    private ItemStack clt$skipOutOfRangeCopy(
            ItemStack stack,
            Operation<ItemStack> original,
            @Local(argsOnly = true, ordinal = 0) float position,
            @Local(argsOnly = true, ordinal = 1) float maxDistanceToPosition,
            @Local TransportedItemStack transported) {
        if (AblationFlags.ENABLE_P3_FAST_PATHS
                && ServerConfig.getEnableLazyTick()
                && transported != null
                && Math.abs(position - transported.beltPosition) >= maxDistanceToPosition) {
            return ItemStack.EMPTY;
        }
        return original.call(stack);
    }
}
