package net.pinkcats.createlazytick.bridge.Basin;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.item.SmartInventory;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public class BasinStateSnapshot {
    private final Object2IntMap<Item> itemQuantities;
    private boolean hasNbtSensitiveItems;
    private int fluidHash;
    private final ItemStack filterSnapshot;
    private final boolean outputBufferEmpty; // true = 无堵塞

    private final BlazeBurnerBlock.HeatLevel heatLevel;

    public BasinStateSnapshot(BasinBlockEntity basin) {
        this.itemQuantities = new Object2IntOpenHashMap<>();
        this.hasNbtSensitiveItems = false;
        this.fluidHash = 1;

        extractInventory(basin.getInputInventory());
        extractInventory(basin.getOutputInventory());

        if (basin.getTanks() != null) {
            basin.getTanks().forEach(this::extractFluidTank);
        }

        if (basin.getFilter() != null && basin.getFilter().getFilter() != null) {
            this.filterSnapshot = basin.getFilter().getFilter().copy();
        } else {
            this.filterSnapshot = ItemStack.EMPTY;
        }

        if (basin instanceof IBasinOptimization opt) {
            this.heatLevel = opt.clt$getHeatLevel();
            this.outputBufferEmpty = opt.clt$isOutputBufferEmpty();
        } else {
            this.heatLevel = BlazeBurnerBlock.HeatLevel.NONE;
            this.outputBufferEmpty = true;
        }
    }

    private void extractInventory(SmartInventory inv) {
        if (inv == null) return;
        for (int i = 0; i < inv.getSlots(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty()) continue;

            Item item = stack.getItem();
            this.itemQuantities.put(item, this.itemQuantities.getInt(item) + stack.getCount());

            if (!stack.getComponentsPatch().isEmpty() && BasinRecipeIndex.isNbtSensitive(item)) {//<-
                this.hasNbtSensitiveItems = true;
            }
        }
    }

    private void extractFluidTank(SmartFluidTankBehaviour tankBehaviour) {
        if (tankBehaviour == null) return;
        IFluidHandler fluidHandler = tankBehaviour.getCapability();
        if (fluidHandler == null) return;
        for (int i = 0; i < fluidHandler.getTanks(); i++) {
            FluidStack fs = fluidHandler.getFluidInTank(i);
            if (!fs.isEmpty()) {
                int typeHash = fs.getFluid().hashCode();
                int tagHash = !fs.getComponentsPatch().isEmpty() ? fs.getComponentsPatch().hashCode() : 0;
                this.fluidHash = 31 * this.fluidHash + typeHash * 31 + fs.getAmount() + tagHash;
            }
        }
    }

    public Object2IntMap<Item> getItemQuantities() { return itemQuantities; }
    public boolean hasNbtSensitiveItems() { return hasNbtSensitiveItems; }
    public int getFluidHash() { return fluidHash; }
    public ItemStack getFilterSnapshot() { return filterSnapshot; }

    // Getters
    public boolean isOutputBufferEmpty() { return outputBufferEmpty; }
    public BlazeBurnerBlock.HeatLevel getHeatLevel() { return heatLevel; }

    public boolean matchesBasin(BasinBlockEntity basin) {
        if (this.hasNbtSensitiveItems) {
            return false;
        }
        BlazeBurnerBlock.HeatLevel currentHeat;
        boolean currentOutputEmpty;
        if (basin instanceof IBasinOptimization opt) {
            currentHeat = opt.clt$getHeatLevel();
            currentOutputEmpty = opt.clt$isOutputBufferEmpty();
        } else {
            currentHeat = BlazeBurnerBlock.HeatLevel.NONE;
            currentOutputEmpty = true;
        }
        if (this.heatLevel != currentHeat || this.outputBufferEmpty != currentOutputEmpty) {
            return false;
        }

        ItemStack currentFilter = (basin.getFilter() != null && basin.getFilter().getFilter() != null)
                ? basin.getFilter().getFilter()
                : ItemStack.EMPTY;
        if (!ItemStack.isSameItemSameComponents(this.filterSnapshot, currentFilter)) {
            return false;
        }

        int currentFluidHash = 1;
        var tanks = basin.getTanks();
        if (tanks != null) {
            for (SmartFluidTankBehaviour tankBehaviour : tanks) {
                if (tankBehaviour == null) continue;
                IFluidHandler fluidHandler = tankBehaviour.getCapability();
                if (fluidHandler == null) continue;
                int numTanks = fluidHandler.getTanks();
                for (int i = 0; i < numTanks; i++) {
                    FluidStack fs = fluidHandler.getFluidInTank(i);
                    if (!fs.isEmpty()) {
                        int typeHash = fs.getFluid().hashCode();
                        int tagHash = !fs.getComponentsPatch().isEmpty() ? fs.getComponentsPatch().hashCode() : 0;
                        currentFluidHash = 31 * currentFluidHash + typeHash * 31 + fs.getAmount() + tagHash;
                    }
                }
            }
        }
        if (this.fluidHash != currentFluidHash) {
            return false;
        }

        // Fast zero-allocation item check for empty or single/distinct-slot basins.
        SmartInventory inInv = basin.getInputInventory();
        SmartInventory outInv = basin.getOutputInventory();
        int expectedDistinct = this.itemQuantities.size();

        if (expectedDistinct == 0) {
            return isInventoryEmpty(inInv) && isInventoryEmpty(outInv);
        }

        // For non-empty basins, verify if every non-empty slot has a distinct item matching expected count
        // (common case: 1-4 distinct items across slots) with zero allocations.
        // If duplicate items appear in multiple slots, fall back to false so caller builds full snapshot.
        int matchedDistinct = 0;
        boolean currentNbtSensitive = false;
        Item seen0 = null, seen1 = null, seen2 = null, seen3 = null;
        int seenCount = 0;

        for (int pass = 0; pass < 2; pass++) {
            SmartInventory inv = pass == 0 ? inInv : outInv;
            if (inv == null) continue;
            int slots = inv.getSlots();
            for (int i = 0; i < slots; i++) {
                ItemStack stack = inv.getStackInSlot(i);
                if (stack.isEmpty()) continue;
                Item item = stack.getItem();
                if (!stack.getComponentsPatch().isEmpty() && BasinRecipeIndex.isNbtSensitive(item)) {
                    return false;
                }
                int expectedQty = this.itemQuantities.getInt(item);
                if (expectedQty == 0) {
                    return false;
                }
                if (stack.getCount() != expectedQty) {
                    // Either quantity changed or item is split across multiple slots; fall back.
                    return false;
                }
                if (item == seen0 || item == seen1 || item == seen2 || item == seen3 || seenCount >= 4) {
                    return false;
                }
                if (seenCount == 0) seen0 = item;
                else if (seenCount == 1) seen1 = item;
                else if (seenCount == 2) seen2 = item;
                else seen3 = item;
                seenCount++;
                matchedDistinct++;
            }
        }

        return matchedDistinct == expectedDistinct && currentNbtSensitive == this.hasNbtSensitiveItems;
    }

    private static boolean isInventoryEmpty(SmartInventory inv) {
        if (inv == null) return true;
        int slots = inv.getSlots();
        for (int i = 0; i < slots; i++) {
            if (!inv.getStackInSlot(i).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BasinStateSnapshot that = (BasinStateSnapshot) o;

        if (fluidHash != that.fluidHash) return false;
        if (outputBufferEmpty != that.outputBufferEmpty) return false; // 比较输出
        if (heatLevel != that.heatLevel) return false;               // 比较热量
        if (hasNbtSensitiveItems != that.hasNbtSensitiveItems) return false;
        if (!ItemStack.isSameItemSameComponents(filterSnapshot, that.filterSnapshot)) return false;
        if (itemQuantities.size() != that.itemQuantities.size()) return false;
        if (itemQuantities.isEmpty()) return true;
        for (Object2IntMap.Entry<Item> entry : itemQuantities.object2IntEntrySet()) {
            if (that.itemQuantities.getInt(entry.getKey()) != entry.getIntValue()) {
                return false;
            }
        }
        return true;
    }

    // For debug
    @Override
    public String toString() {
        return "Snap{" +
                "Items=" + itemQuantities.size() +
                ", FluidH=" + fluidHash +
                ", OutH=" + outputBufferEmpty +
                ", Heat=" + heatLevel +
                '}';
    }
}
