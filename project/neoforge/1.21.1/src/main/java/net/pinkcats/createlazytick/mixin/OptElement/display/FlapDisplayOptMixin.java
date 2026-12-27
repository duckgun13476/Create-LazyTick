package net.pinkcats.createlazytick.mixin.OptElement.display;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.trains.display.FlapDisplayBlock;
import com.simibubi.create.content.trains.display.FlapDisplayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Checks steady-state FlapDisplayBlockEntity multiblock dimensions using a single
 * MutableBlockPos and zero Optional allocations, falling through to vanilla whenever
 * controller status or dimensions actually change.
 */
@Mixin(value = FlapDisplayBlockEntity.class, remap = false)
public abstract class FlapDisplayOptMixin extends KineticBlockEntity {

    @Shadow(remap = false)
    public boolean isController;

    @Shadow(remap = false)
    public int xSize;

    @Shadow(remap = false)
    public int ySize;

    protected FlapDisplayOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "updateControllerStatus", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$skipUnchangedControllerScan(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || this.level == null || this.level.isClientSide) {
            return;
        }
        BlockState blockState = this.getBlockState();
        if (!(blockState.getBlock() instanceof FlapDisplayBlock)) {
            return;
        }
        Direction nextDirection = blockState.getValue(FlapDisplayBlock.HORIZONTAL_FACING).getClockWise();
        int ox = this.worldPosition.getX();
        int oy = this.worldPosition.getY();
        int oz = this.worldPosition.getZ();
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        boolean shouldBeController = !blockState.getValue(FlapDisplayBlock.UP)
                && this.level.getBlockState(mpos.set(ox + nextDirection.getStepX(), oy, oz + nextDirection.getStepZ())) != blockState;

        int nextXSize = 1;
        int nextYSize = 1;
        if (shouldBeController) {
            Direction scanDir = nextDirection.getOpposite();
            int sx = scanDir.getStepX();
            int sz = scanDir.getStepZ();
            for (int xOffset = 1; xOffset < 32; xOffset++) {
                if (this.level.getBlockState(mpos.set(ox + sx * xOffset, oy, oz + sz * xOffset)) != blockState) {
                    break;
                }
                nextXSize++;
            }
            for (int yOffset = 0; yOffset < 32; yOffset++) {
                BlockState s = this.level.getBlockState(mpos.set(ox, oy - yOffset, oz));
                if (!s.hasProperty(FlapDisplayBlock.DOWN) || !s.getValue(FlapDisplayBlock.DOWN)) {
                    break;
                }
                nextYSize++;
            }
        }

        if (this.isController == shouldBeController
                && nextXSize == this.xSize
                && nextYSize == this.ySize) {
            ci.cancel();
        }
    }
}
