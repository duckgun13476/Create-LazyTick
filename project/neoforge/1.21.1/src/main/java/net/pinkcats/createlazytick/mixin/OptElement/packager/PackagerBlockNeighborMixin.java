package net.pinkcats.createlazytick.mixin.OptElement.packager;

import com.simibubi.create.content.logistics.packager.PackagerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.bridge.Create.ICltLinksWakeable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PackagerBlock.class, remap = false)
public class PackagerBlockNeighborMixin {

    @Inject(method = "neighborChanged", at = @At("HEAD"), remap = false)
    private void clt$wakePackagerLinksOnNeighborChanged(
            BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston,
            CallbackInfo ci) {
        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ICltLinksWakeable wakeable) {
                wakeable.clt$markLinksDirty();
            }
        }
    }

    @Inject(method = "onNeighborChange", at = @At("HEAD"), remap = false)
    private void clt$wakePackagerLinksOnNeighborChange(
            BlockState state, LevelReader level, BlockPos pos, BlockPos neighbor, CallbackInfo ci) {
        if (level instanceof Level lvl && !lvl.isClientSide) {
            BlockEntity be = lvl.getBlockEntity(pos);
            if (be instanceof ICltLinksWakeable wakeable) {
                wakeable.clt$markLinksDirty();
            }
        }
    }
}
