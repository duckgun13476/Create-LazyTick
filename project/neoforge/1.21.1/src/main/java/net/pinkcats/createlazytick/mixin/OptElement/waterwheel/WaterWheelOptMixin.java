package net.pinkcats.createlazytick.mixin.OptElement.waterwheel;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.waterwheel.LargeWaterWheelBlockEntity;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import com.simibubi.create.foundation.fluid.FluidHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.pinkcats.createlazytick.config.ServerConfig;
import net.pinkcats.createlazytick.helper.WaterWheelOffsetTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eliminates BlockPos, Vec3i, and Vec3 allocations in WaterWheelBlockEntity.determineAndApplyFlowScore()
 * using a lazily cached offset and tangent table. Guarded to exact vanilla small and large water wheel classes.
 */
@Mixin(value = WaterWheelBlockEntity.class, remap = false)
public abstract class WaterWheelOptMixin extends GeneratingKineticBlockEntity {

    @Shadow(remap = false)
    protected abstract int getSize();

    @Shadow(remap = false)
    protected abstract Direction.Axis getAxis();

    @Shadow(remap = false)
    public abstract void setFlowScoreAndUpdate(int score);

    protected WaterWheelOptMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "determineAndApplyFlowScore", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$determineFlowScoreZeroAlloc(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || this.level == null) {
            return;
        }
        Class<?> cls = this.getClass();
        if (cls != WaterWheelBlockEntity.class && cls != LargeWaterWheelBlockEntity.class) {
            return;
        }

        Direction.Axis axis = this.getAxis();
        double mx = axis == Direction.Axis.X ? 0.0 : 1.0;
        double my = axis == Direction.Axis.Y ? 0.0 : 1.0;
        double mz = axis == Direction.Axis.Z ? 0.0 : 1.0;

        WaterWheelOffsetTable.Entry[] entries = WaterWheelOffsetTable.get(this.getSize() > 1, axis);
        BlockPos origin = this.worldPosition;
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        int flowScore = 0;
        boolean lava = false;

        for (int i = 0; i < entries.length; i++) {
            WaterWheelOffsetTable.Entry e = entries[i];
            mpos.set(ox + e.dx, oy + e.dy, oz + e.dz);
            FluidState fluidState = this.level.getFluidState(mpos);
            if (fluidState.isEmpty()) {
                continue;
            }
            if (!lava && FluidHelper.isLava(fluidState.getType())) {
                lava = true;
            }

            double fx;
            double fy;
            double fz;
            BlockState blockState = this.level.getBlockState(mpos);
            if (blockState.getBlock() == Blocks.BUBBLE_COLUMN) {
                fx = 0.0;
                fy = blockState.getValue(BubbleColumnBlock.DRAG_DOWN) ? -1.0 : 1.0;
                fz = 0.0;
            } else {
                Vec3 flow = fluidState.getFlow(this.level, mpos);
                fx = flow.x;
                fy = flow.y;
                fz = flow.z;
            }

            fx *= mx;
            fy *= my;
            fz *= mz;

            double lenSqr = fx * fx + fy * fy + fz * fz;
            if (lenSqr == 0.0) {
                continue;
            }
            double invLen = 1.0 / Math.sqrt(lenSqr);
            double dot = (fx * invLen) * e.tx + (fy * invLen) * e.ty + (fz * invLen) * e.tz;
            if (Math.abs(dot) > 0.5) {
                flowScore = (int) (flowScore + Math.signum(dot));
            }
        }

        if (flowScore != 0 && !this.level.isClientSide()) {
            this.award(lava ? AllAdvancements.LAVA_WHEEL : AllAdvancements.WATER_WHEEL);
        }
        this.setFlowScoreAndUpdate(flowScore);
        ci.cancel();
    }
}
