package net.pinkcats.createlazytick.mixin.Create;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.pinkcats.createlazytick.bridge.Create.ICltParkable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Wakes parked kinetic block entities when KineticBlock writes preventSpeedUpdate
 * or updateSpeed directly during placement or indirect neighbor updates.
 */
@Mixin(value = KineticBlock.class, remap = false)
public class KineticBlockWakeMixin {

    @Unique
    private static void clt$wakeIfParked(LevelAccessor worldIn, BlockPos pos) {
        if (worldIn != null && worldIn.getClass() == ServerLevel.class) {
            ServerLevel sl = (ServerLevel) worldIn;
            LevelChunk chunk = sl.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk != null) {
                BlockEntity be = chunk.getBlockEntity(pos);
                if (be instanceof ICltParkable parkable && parkable.clt$isParked()) {
                    parkable.clt$wakeTicker();
                }
            }
        }
    }

    @Inject(method = "onPlace", at = @At("TAIL"), remap = false)
    private void clt$wakeOnPlace(BlockState state, Level worldIn, BlockPos pos, BlockState oldState, boolean isMoving, CallbackInfo ci) {
        clt$wakeIfParked(worldIn, pos);
    }

    @Inject(method = "updateIndirectNeighbourShapes", at = @At("TAIL"), remap = false)
    private void clt$wakeOnIndirectNeighbour(BlockState stateIn, LevelAccessor worldIn, BlockPos pos, int flags, int count, CallbackInfo ci) {
        clt$wakeIfParked(worldIn, pos);
    }
}
