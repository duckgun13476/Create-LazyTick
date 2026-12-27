package net.pinkcats.createlazytick.mixin.OptElement.display;

import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.content.redstone.displayLink.LinkWithBulbBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eliminates Optional and Boolean boxing allocations in DisplayLinkBlockEntity.tickSource().
 */
@Mixin(value = DisplayLinkBlockEntity.class, remap = false)
public abstract class DisplayLinkOptMixin extends LinkWithBulbBlockEntity {

    @Shadow(remap = false)
    public int refreshTicks;

    @Shadow(remap = false)
    public abstract void updateGatheredData();

    protected DisplayLinkOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "tickSource", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$tickSourceFast(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick()) {
            return;
        }
        this.refreshTicks = 0;
        BlockState state = this.getBlockState();
        if (!state.hasProperty(DisplayLinkBlock.POWERED) || state.getValue(DisplayLinkBlock.POWERED)) {
            ci.cancel();
            return;
        }
        if (this.level != null && !this.level.isClientSide) {
            this.updateGatheredData();
        }
        ci.cancel();
    }
}
