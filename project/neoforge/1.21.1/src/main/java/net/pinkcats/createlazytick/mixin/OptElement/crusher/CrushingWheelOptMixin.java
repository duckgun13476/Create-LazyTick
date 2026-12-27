package net.pinkcats.createlazytick.mixin.OptElement.crusher;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingInventory;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;
import net.pinkcats.createlazytick.CreateLazyTick;
import net.pinkcats.createlazytick.bridge.Create.ICltFastEmpty;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Optimizes CrushingWheelControllerBlockEntity:
 * 1. Reuses ICltFastEmpty#clt$isEmptyFast() inside isOccupied() to avoid scanning 32 slots every tick.
 * 2. Adds a single-entry input-item recipe cache (including negative misses) around findRecipe(),
 *    validating matches() on hits and clearing on IsServerReload.
 */
@Mixin(value = CrushingWheelControllerBlockEntity.class, remap = false)
public abstract class CrushingWheelOptMixin extends SmartBlockEntity {

    @Shadow(remap = false)
    public ProcessingInventory inventory;

    @Shadow(remap = false)
    private RecipeWrapper wrapper;

    @Unique
    private ItemStack clt$cachedInput = ItemStack.EMPTY;

    @Unique
    private boolean clt$hasCachedRecipe = false;

    @Unique
    private Optional<RecipeHolder<StandardProcessingRecipe<RecipeWrapper>>> clt$cachedResult = Optional.empty();

    protected CrushingWheelOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(
            method = "isOccupied",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/processing/recipe/ProcessingInventory;isEmpty()Z"
            ),
            remap = false
    )
    private boolean clt$fastOccupiedCheck(ProcessingInventory inv, Operation<Boolean> original) {
        if (ServerConfig.getEnableLazyTick() && inv instanceof ICltFastEmpty fast) {
            return fast.clt$isEmptyFast();
        }
        return original.call(inv);
    }

    @Inject(method = "findRecipe", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$checkCachedRecipe(
            CallbackInfoReturnable<Optional<RecipeHolder<StandardProcessingRecipe<RecipeWrapper>>>> cir
    ) {
        if (!ServerConfig.getEnableLazyTick()) {
            return;
        }
        if (CreateLazyTick.IsServerReload) {
            this.clt$clearRecipeCache();
            return;
        }
        ItemStack input = this.inventory.getStackInSlot(0);
        if (this.clt$hasCachedRecipe
                && !input.isEmpty()
                && ItemStack.isSameItemSameComponents(input, this.clt$cachedInput)) {
            if (this.clt$cachedResult.isPresent()) {
                if (this.level != null && this.clt$cachedResult.get().value().matches(this.wrapper, this.level)) {
                    cir.setReturnValue(this.clt$cachedResult);
                    return;
                }
                this.clt$clearRecipeCache();
            } else {
                cir.setReturnValue(Optional.empty());
            }
        }
    }

    @Inject(method = "findRecipe", at = @At("RETURN"), remap = false)
    private void clt$storeCachedRecipe(
            CallbackInfoReturnable<Optional<RecipeHolder<StandardProcessingRecipe<RecipeWrapper>>>> cir
    ) {
        if (!ServerConfig.getEnableLazyTick() || CreateLazyTick.IsServerReload) {
            return;
        }
        ItemStack input = this.inventory.getStackInSlot(0);
        if (!input.isEmpty()) {
            this.clt$cachedInput = input.copyWithCount(1);
            this.clt$cachedResult = cir.getReturnValue();
            this.clt$hasCachedRecipe = true;
        }
    }

    @Unique
    private void clt$clearRecipeCache() {
        this.clt$cachedInput = ItemStack.EMPTY;
        this.clt$cachedResult = Optional.empty();
        this.clt$hasCachedRecipe = false;
    }
}
