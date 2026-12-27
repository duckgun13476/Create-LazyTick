package net.pinkcats.createlazytick.helper;

import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Lazily precomputed offset and tangential unit vector tables for small and large water wheels.
 * Eliminates per-lazy-tick BlockPos, Vec3i, and Vec3 allocations in determineAndApplyFlowScore().
 */
public final class WaterWheelOffsetTable {

    public static final class Entry {
        public final int dx;
        public final int dy;
        public final int dz;
        public final double tx;
        public final double ty;
        public final double tz;

        Entry(int dx, int dy, int dz, double tx, double ty, double tz) {
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.tx = tx;
            this.ty = ty;
            this.tz = tz;
        }
    }

    private static final Entry[][][] CACHE = new Entry[2][3][];

    private WaterWheelOffsetTable() {
    }

    public static Entry[] get(boolean large, Direction.Axis axis) {
        int sizeIdx = large ? 1 : 0;
        int axisIdx = axis.ordinal();
        Entry[] cached = CACHE[sizeIdx][axisIdx];
        if (cached != null) {
            return cached;
        }
        synchronized (CACHE) {
            cached = CACHE[sizeIdx][axisIdx];
            if (cached != null) {
                return cached;
            }
            Set<BlockPos> offsets = (large
                    ? WaterWheelBlockEntity.LARGE_OFFSETS
                    : WaterWheelBlockEntity.SMALL_OFFSETS).get(axis);
            if (offsets == null || offsets.isEmpty()) {
                cached = new Entry[0];
            } else {
                Entry[] built = new Entry[offsets.size()];
                int i = 0;
                for (BlockPos offset : offsets) {
                    Vec3 offsetVec = Vec3.atLowerCornerOf(offset).normalize();
                    Vec3 tangential = VecHelper.rotate(offsetVec, 90.0, axis);
                    built[i++] = new Entry(
                            offset.getX(),
                            offset.getY(),
                            offset.getZ(),
                            tangential.x,
                            tangential.y,
                            tangential.z
                    );
                }
                cached = built;
            }
            CACHE[sizeIdx][axisIdx] = cached;
            return cached;
        }
    }
}
