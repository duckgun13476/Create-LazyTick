package net.pinkcats.createlazytick.mixin.OptElement.fan;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.IAirCurrentSource;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.createmod.catnip.data.Iterate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Reduces allocations in AirCurrent.rebuild(), AirCurrent.findAffectedHandlers(),
 * and AirCurrent.findEntities() while preserving immutable BlockPos passed to
 * FanProcessingType.getAt() for Sable compatibility and keeping AirCurrent.tick() intact.
 */
@Mixin(value = AirCurrent.class, remap = false)
public abstract class AirCurrentRebuildOptMixin {

    @Unique
    private static final Vec3[] CLT$UNIT_NORMALS = new Vec3[]{
            Vec3.atLowerCornerOf(Direction.DOWN.getNormal()),
            Vec3.atLowerCornerOf(Direction.UP.getNormal()),
            Vec3.atLowerCornerOf(Direction.NORTH.getNormal()),
            Vec3.atLowerCornerOf(Direction.SOUTH.getNormal()),
            Vec3.atLowerCornerOf(Direction.WEST.getNormal()),
            Vec3.atLowerCornerOf(Direction.EAST.getNormal())
    };

    @Shadow(remap = false)
    @Final
    public IAirCurrentSource source;

    @Shadow(remap = false)
    public Direction direction;

    @Shadow(remap = false)
    public float maxDistance;

    @Shadow(remap = false)
    protected List<Pair<TransportedItemStackHandlerBehaviour, FanProcessingType>> affectedItemHandlers;

    @Shadow(remap = false)
    protected List<Entity> caughtEntities;

    @Shadow(remap = false)
    private int getLimit() {
        return 0;
    }

    @Shadow(remap = false)
    public abstract FanProcessingType getTypeAt(float offset);

    @WrapOperation(
            method = "rebuild",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/phys/Vec3;atLowerCornerOf(Lnet/minecraft/core/Vec3i;)Lnet/minecraft/world/phys/Vec3;"
            ),
            remap = false
    )
    private Vec3 clt$cachedUnitNormal(Vec3i vec, Operation<Vec3> original) {
        if (!ServerConfig.getEnableLazyTick()) {
            return original.call(vec);
        }
        int x = vec.getX();
        int y = vec.getY();
        int z = vec.getZ();
        if (y == -1 && x == 0 && z == 0) return CLT$UNIT_NORMALS[0];
        if (y == 1 && x == 0 && z == 0) return CLT$UNIT_NORMALS[1];
        if (z == -1 && x == 0 && y == 0) return CLT$UNIT_NORMALS[2];
        if (z == 1 && x == 0 && y == 0) return CLT$UNIT_NORMALS[3];
        if (x == -1 && y == 0 && z == 0) return CLT$UNIT_NORMALS[4];
        if (x == 1 && y == 0 && z == 0) return CLT$UNIT_NORMALS[5];
        return original.call(vec);
    }

    @Inject(method = "findAffectedHandlers", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$findAffectedHandlersFast(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || this.direction == null) {
            return;
        }
        Level world = this.source.getAirCurrentWorld();
        BlockPos start = this.source.getAirCurrentPos();
        this.affectedItemHandlers.clear();
        if (world == null || start == null) {
            ci.cancel();
            return;
        }
        int limit = this.getLimit();
        Direction dir = this.direction;
        int sx = start.getX();
        int sy = start.getY();
        int sz = start.getZ();
        int dx = dir.getStepX();
        int dy = dir.getStepY();
        int dz = dir.getStepZ();
        boolean vertical = dir.getAxis().isVertical();
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        for (int i = 1; i <= limit; i++) {
            FanProcessingType type = this.getTypeAt(i - 1);
            int bx = sx + dx * i;
            int by = sy + dy * i;
            int bz = sz + dz * i;
            for (int offset : Iterate.zeroAndOne) {
                mpos.set(bx, by - offset, bz);
                if (world.getBlockState(mpos).hasBlockEntity()) {
                    TransportedItemStackHandlerBehaviour behaviour = BlockEntityBehaviour.get(
                            world, mpos, TransportedItemStackHandlerBehaviour.TYPE
                    );
                    if (behaviour != null) {
                        FanProcessingType handlerType = FanProcessingType.getAt(world, mpos.immutable());
                        if (handlerType == null) {
                            handlerType = type;
                        }
                        this.affectedItemHandlers.add(Pair.of(behaviour, handlerType));
                    }
                }
                if (vertical) {
                    break;
                }
            }
        }
        ci.cancel();
    }

    @Inject(method = "findEntities", at = @At("HEAD"), cancellable = true, remap = false)
    private void clt$skipEmptyBoundsEntities(CallbackInfo ci) {
        if (ServerConfig.getEnableLazyTick() && this.maxDistance < 0.25f) {
            this.caughtEntities.clear();
            ci.cancel();
        }
    }
}
