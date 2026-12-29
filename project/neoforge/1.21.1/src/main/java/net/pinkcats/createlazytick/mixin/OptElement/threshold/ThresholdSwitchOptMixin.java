package net.pinkcats.createlazytick.mixin.OptElement.threshold;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.compat.thresholdSwitch.ThresholdSwitchCompat;
import com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = ThresholdSwitchBlockEntity.class, remap = false)
public abstract class ThresholdSwitchOptMixin extends SmartBlockEntity {
    @Shadow(remap = false) @Final private static List<ThresholdSwitchCompat> COMPAT;
    @Shadow(remap = false) public int currentLevel;
    @Shadow(remap = false) public int currentMaxLevel;
    @Shadow(remap = false) private FilteringBehaviour filtering;
    @Shadow(remap = false) private BlockPos getTargetPos() { throw new AssertionError(); }

    protected ThresholdSwitchOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapOperation(method = "updateCurrentLevel", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/items/IItemHandler;getSlots()I"), remap = false)
    private int clt$fastCountSlots(IItemHandler inv, Operation<Integer> original) {
        int slots = original.call(inv);
        if (!ServerConfig.getEnableLazyTick() || this.level == null || this.level.isClientSide || slots <= 0) return slots;
        BlockEntity targetBE = this.level.getBlockEntity(this.getTargetPos());
        ThresholdSwitchCompat matched = null;
        for (int i = 0, n = COMPAT.size(); i < n; i++) {
            ThresholdSwitchCompat compat = COMPAT.get(i);
            if (compat.isFromThisMod(targetBE)) { matched = compat; break; }
        }
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = inv.getStackInSlot(slot);
            long space = matched != null ? matched.getSpaceInSlot(inv, slot)
                    : Math.min(stack.getOrDefault(DataComponents.MAX_STACK_SIZE, 64), inv.getSlotLimit(slot));
            if (space == 0L) continue;
            this.currentMaxLevel = (int) ((long) this.currentMaxLevel + space);
            if (stack.getCount() > 0 && this.filtering.test(stack)) this.currentLevel += stack.getCount();
        }
        return 0;
    }
}
