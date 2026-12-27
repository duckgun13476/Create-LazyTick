package net.pinkcats.createlazytick.helper;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Per chute, server-side only. Never caches a capability or a successful pull. */
public final class ChuteInputRetry {
    private BlockEntity missed;
    private BlockState state;
    private boolean fromAbove;
    private long retryAt;
    private BlockPos cachedAbove;
    private BlockPos cachedBelow;

    public boolean waiting(boolean above, long now) {
        return missed != null && above == fromAbove && now < retryAt
                && !missed.isRemoved() && missed.getBlockState() == state;
    }

    public void afterMiss(Level level, BlockPos chute, boolean above, long now, int retryTicks) {
        // Reclassify unknown neighbours occasionally; their real pulls still run every tick.
        if (missed == null && fromAbove == above && now < retryAt) return;
        BlockPos targetPos;
        if (above) {
            targetPos = cachedAbove;
            if (targetPos == null) {
                targetPos = chute.above();
                cachedAbove = targetPos;
            }
        } else {
            targetPos = cachedBelow;
            if (targetPos == null) {
                targetPos = chute.below();
                cachedBelow = targetPos;
            }
        }
        BlockEntity source = level.getBlockEntity(targetPos);
        fromAbove = above;
        // Unknown inventories may exist only for a short transfer window (e.g. a moving interface).
        String className = source == null ? null : source.getClass().getName();
        if (source == null || !(source.getType() == BlockEntityType.BARREL
                || source.getType() == BlockEntityType.CHEST || source.getType() == BlockEntityType.TRAPPED_CHEST
                || "com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity".equals(className)
                || "net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity".equals(className))) {
            missed = null;
            state = null;
            retryAt = now + 8;
            return;
        }
        missed = source;
        state = source.getBlockState();
        retryAt = now + retryTicks;
    }

    public void clear() {
        missed = null;
        state = null;
        retryAt = 0;
    }
}
