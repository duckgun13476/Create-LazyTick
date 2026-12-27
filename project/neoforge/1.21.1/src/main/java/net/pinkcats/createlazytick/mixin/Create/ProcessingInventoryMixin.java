package net.pinkcats.createlazytick.mixin.Create;

import com.simibubi.create.content.processing.recipe.ProcessingInventory;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.pinkcats.createlazytick.bridge.Create.ICltFastEmpty;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tracks a one-sided "known empty" cache on ProcessingInventory (32 slots) exposed via
 * {@link ICltFastEmpty#clt$isEmptyFast()}. Leaves {@code isEmpty()} untouched to avoid
 * both {@code @Overwrite} conflicts and per-call {@code CallbackInfoReturnable} allocations.
 */
@Mixin(value = ProcessingInventory.class, remap = false)
public abstract class ProcessingInventoryMixin extends ItemStackHandler implements ICltFastEmpty {

    @Unique
    private boolean clt$knownEmpty = false;

    @Override
    protected void onContentsChanged(int slot) {
        super.onContentsChanged(slot);
        this.clt$knownEmpty = false;
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        this.clt$knownEmpty = false;
        super.setStackInSlot(slot, stack);
    }

    @Inject(method = "insertItem", at = @At("HEAD"), remap = false)
    private void clt$onInsertItem(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (!simulate && !stack.isEmpty()) {
            this.clt$knownEmpty = false;
        }
    }

    @Inject(method = "deserializeNBT(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/CompoundTag;)V", at = @At("TAIL"), remap = false)
    private void clt$onDeserialize(HolderLookup.Provider provider, CompoundTag nbt, CallbackInfo ci) {
        this.clt$knownEmpty = false;
    }

    @Inject(method = "clear", at = @At("TAIL"), remap = false)
    private void clt$onClear(CallbackInfo ci) {
        this.clt$knownEmpty = true;
    }

    @Override
    public boolean clt$isEmptyFast() {
        if (this.clt$knownEmpty) {
            return true;
        }
        int slots = this.getSlots();
        for (int i = 0; i < slots; i++) {
            if (!this.getStackInSlot(i).isEmpty()) {
                return false;
            }
        }
        this.clt$knownEmpty = true;
        return true;
    }
}
