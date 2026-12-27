package net.pinkcats.createlazytick.helper.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.pinkcats.createlazytick.bridge.Create.ICltParkable;
import net.pinkcats.createlazytick.mixin.Minecraft.LevelChunkTickerAccessor;

import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * Server-thread registry for Create block entities temporarily removed from
 * Level.blockEntityTickers while provably dormant. Weak keys prevent leaks
 * across chunk unloads.
 */
public final class CltTickerParking {
    private static final WeakHashMap<BlockEntity, Boolean> PARKED = new WeakHashMap<>();

    private CltTickerParking() {}

    /**
     * Removes a dormant block entity's ticker from its owning chunk on the real ServerLevel.
     * Excludes Sable sublevels, Ponder virtual levels, and schematic levels via exact class check.
     */
    public static boolean park(BlockEntity be) {
        Level level = be.getLevel();
        if (level == null || level.getClass() != ServerLevel.class || be.isRemoved()) {
            return false;
        }
        ServerLevel sl = (ServerLevel) level;
        BlockPos pos = be.getBlockPos();
        LevelChunk chunk = sl.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || chunk.getBlockEntity(pos) != be) {
            return false;
        }
        ((LevelChunkTickerAccessor) chunk).clt$removeBlockEntityTicker(pos);
        PARKED.put(be, Boolean.TRUE);
        return true;
    }

    /**
     * Re-registers a parked block entity's ticker with its owning chunk.
     */
    public static void wake(BlockEntity be) {
        PARKED.remove(be);
        Level level = be.getLevel();
        if (level == null || level.getClass() != ServerLevel.class || be.isRemoved()) {
            return;
        }
        ServerLevel sl = (ServerLevel) level;
        BlockPos pos = be.getBlockPos();
        LevelChunk chunk = sl.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || chunk.getBlockEntity(pos) != be) {
            return;
        }
        ((LevelChunkTickerAccessor) chunk).clt$updateBlockEntityTicker(be);
    }

    public static void untrack(BlockEntity be) {
        PARKED.remove(be);
    }

    public static void wakeAll() {
        if (PARKED.isEmpty()) {
            return;
        }
        ArrayList<BlockEntity> snapshot = new ArrayList<>(PARKED.keySet());
        PARKED.clear();
        for (BlockEntity be : snapshot) {
            if (be instanceof ICltParkable parkable) {
                parkable.clt$wakeTicker();
            }
        }
    }

    public static int getParkedCount() {
        return PARKED.size();
    }

    public static int staggerThreshold(BlockPos pos) {
        return 4 + (pos.hashCode() & 31);
    }
}
