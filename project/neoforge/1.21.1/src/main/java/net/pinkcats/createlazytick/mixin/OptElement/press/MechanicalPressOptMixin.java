package net.pinkcats.createlazytick.mixin.OptElement.press;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.CreateLazyTick;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Single-entry positive/negative recipe cache on MechanicalPressBlockEntity.getRecipe(ItemStack)
 * for component-clean, non-sequenced-assembly items. Invalidates on RecipeManager change or reload.
 */
@Mixin(value = MechanicalPressBlockEntity.class, remap = false)
public abstract class MechanicalPressOptMixin extends BasinOperatingBlockEntity {

    @Unique
    private RecipeManager clt$cachedRecipeManager;

    @Unique
    private Item clt$lastPressItem;

    @Unique
    private boolean clt$hasPressCache;

    @Unique
    private Optional<RecipeHolder<PressingRecipe>> clt$lastPressResult;

    protected MechanicalPressOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Unique
    private void clt$clearPressCache() {
        this.clt$hasPressCache = false;
        this.clt$lastPressItem = null;
        this.clt$lastPressResult = null;
    }

    @Inject(method = "getRecipe", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$lookupPressRecipeCache(
            ItemStack item,
            CallbackInfoReturnable<Optional<RecipeHolder<PressingRecipe>>> cir
    ) {
        if (!ServerConfig.getEnableLazyTick()
                || CreateLazyTick.IsServerReload
                || this.level == null
                || this.level.isClientSide) {
            this.clt$clearPressCache();
            return;
        }
        if (item == null
                || item.isEmpty()
                || !item.isComponentsPatchEmpty()
                || item.has(AllDataComponents.SEQUENCED_ASSEMBLY)) {
            return;
        }
        RecipeManager rm = this.level.getRecipeManager();
        if (rm != this.clt$cachedRecipeManager) {
            this.clt$clearPressCache();
            this.clt$cachedRecipeManager = rm;
            return;
        }
        if (this.clt$hasPressCache && item.getItem() == this.clt$lastPressItem) {
            cir.setReturnValue(this.clt$lastPressResult != null ? this.clt$lastPressResult : Optional.empty());
        }
    }

    @Inject(method = "getRecipe", at = @At("RETURN"), remap = false)
    private void clt$storePressRecipeCache(
            ItemStack item,
            CallbackInfoReturnable<Optional<RecipeHolder<PressingRecipe>>> cir
    ) {
        if (!ServerConfig.getEnableLazyTick()
                || CreateLazyTick.IsServerReload
                || this.level == null
                || this.level.isClientSide) {
            return;
        }
        if (item == null
                || item.isEmpty()
                || !item.isComponentsPatchEmpty()
                || item.has(AllDataComponents.SEQUENCED_ASSEMBLY)) {
            return;
        }
        this.clt$cachedRecipeManager = this.level.getRecipeManager();
        this.clt$lastPressItem = item.getItem();
        this.clt$lastPressResult = cir.getReturnValue();
        this.clt$hasPressCache = true;
    }
}
