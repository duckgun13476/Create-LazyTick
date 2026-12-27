package net.pinkcats.createlazytick.mixin.OptElement.crafter;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.Pointing;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.pinkcats.createlazytick.bridge.Create.ICltRedstoneWakeable;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.helper.LazyTickScrollerOpenHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MechanicalCrafterBlock.class)
public class MechanicalCrafterBlockUseMixin {

    @Unique
    private static final Direction[][] CLT$TARGET_DIR_LUT = clt$buildTargetDirLut();

    @Unique
    private static Direction[][] clt$buildTargetDirLut() {
        Direction[] dirs = Direction.values();
        Pointing[] points = Pointing.values();
        Direction[][] lut = new Direction[dirs.length][points.length];
        for (Direction facing : dirs) {
            for (Pointing point : points) {
                Vec3 targetVec = new Vec3(0, 1, 0);
                targetVec = VecHelper.rotate(targetVec, -point.getXRotation(), Direction.Axis.Z);
                targetVec = VecHelper.rotate(targetVec, AngleHelper.horizontalAngle(facing) + 180, Direction.Axis.Y);
                lut[facing.ordinal()][point.ordinal()] = Direction.getNearest(targetVec.x, targetVec.y, targetVec.z);
            }
        }
        return lut;
    }

    /**
     * Precomputed 16-entry LUT for pure function (HORIZONTAL_FACING x POINTING) -> Direction;
     * zero Vec3/trig allocs, implemented via composable @Inject instead of @Overwrite.
     */
    @Inject(method = "getTargetDirection", at = @At("HEAD"), cancellable = true, remap = false)
    private static void clt$fastGetTargetDirection(BlockState state, CallbackInfoReturnable<Direction> cir) {
        if (!ServerConfig.getEnableLazyTick() || !AllBlocks.MECHANICAL_CRAFTER.has(state)) {
            return;
        }
        Direction facing = state.getValue(MechanicalCrafterBlock.HORIZONTAL_FACING);
        Pointing point = state.getValue(MechanicalCrafterBlock.POINTING);
        cir.setReturnValue(CLT$TARGET_DIR_LUT[facing.ordinal()][point.ordinal()]);
    }

    @Inject(method = "useItemOn", remap = false, at = @At("HEAD"), cancellable = true)
    private void createLazyTick$openScrollerUi(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                               InteractionHand hand, BlockHitResult hit,
                                               CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (LazyTickScrollerOpenHelper.tryOpen(level, pos, player, hand, hit)) {
            cir.setReturnValue(ItemInteractionResult.CONSUME);
        }
    }

    @Inject(method = "neighborChanged", remap = false, at = @At("HEAD"))
    private void createLazyTick$wakeCrafterOnNeighborChange(
            BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston,
            CallbackInfo ci) {
        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof ICltRedstoneWakeable wakeable) {
                wakeable.clt$markRedstoneDirty();
            }
        }
    }
}
