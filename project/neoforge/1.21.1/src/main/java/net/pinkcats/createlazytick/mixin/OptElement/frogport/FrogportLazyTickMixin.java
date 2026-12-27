package net.pinkcats.createlazytick.mixin.OptElement.frogport;

import com.simibubi.create.content.logistics.packagePort.PackagePortBlockEntity;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FrogportBlockEntity.class, remap = false)
public abstract class FrogportLazyTickMixin extends PackagePortBlockEntity {

    @Shadow(remap = false) public abstract boolean isAnimationInProgress();

    @Unique private int clt$idleLazySkips = 0;
    @Unique private int clt$idleLazyBackoff = 0;

    protected FrogportLazyTickMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "tryPushingToAdjacentInventories", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$skipEmptyPush(CallbackInfo ci) {
        if (net.pinkcats.createlazytick.config.AblationFlags.ENABLE_L2
                && ServerConfig.getEnableLazyTick() && this.inventory != null && this.inventory.isEmpty()) {
            ci.cancel();
        }
    }

    @Inject(method = "sendAnticipate", at = @At("HEAD"), remap = false)
    private void clt$wakeOnAnticipate(CallbackInfo ci) {
        this.clt$idleLazySkips = 0;
        this.clt$idleLazyBackoff = 0;
    }

    @Inject(method = "startAnimation", at = @At("HEAD"), remap = false)
    private void clt$wakeOnStartAnimation(ItemStack box, boolean deposit, CallbackInfo ci) {
        this.clt$idleLazySkips = 0;
        this.clt$idleLazyBackoff = 0;
    }

    @Inject(method = "lazyTick", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$backoffIdleLazyTickHead(CallbackInfo ci) {
        if (!net.pinkcats.createlazytick.config.AblationFlags.ENABLE_L2
                || !ServerConfig.getEnableLazyTick() || this.level == null || this.level.isClientSide) {
            return;
        }
        if (this.isAnimationInProgress() || (this.inventory != null && !this.inventory.isEmpty())) {
            this.clt$idleLazySkips = 0;
            this.clt$idleLazyBackoff = 0;
            return;
        }
        if (this.clt$idleLazySkips > 0) {
            this.clt$idleLazySkips--;
            ci.cancel();
        }
    }

    @Inject(method = "lazyTick", at = @At("RETURN"), remap = false)
    private void clt$backoffIdleLazyTickReturn(CallbackInfo ci) {
        if (!net.pinkcats.createlazytick.config.AblationFlags.ENABLE_L2
                || !ServerConfig.getEnableLazyTick() || this.level == null || this.level.isClientSide) {
            return;
        }
        if (this.isAnimationInProgress() || (this.inventory != null && !this.inventory.isEmpty())) {
            this.clt$idleLazySkips = 0;
            this.clt$idleLazyBackoff = 0;
        } else {
            // Bounded adaptive backoff: skip 1 -> 2 -> 3 lazyTicks (max 40 ticks = 2s between idle pulls)
            this.clt$idleLazyBackoff = Math.min(this.clt$idleLazyBackoff + 1, 3);
            this.clt$idleLazySkips = this.clt$idleLazyBackoff;
        }
    }
}
