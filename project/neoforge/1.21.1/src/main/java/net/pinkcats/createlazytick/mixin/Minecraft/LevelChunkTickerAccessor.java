package net.pinkcats.createlazytick.mixin.Minecraft;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes LevelChunk's ticker registration helpers for safe server-side
 * ticker parking and immediate event-driven wakeups.
 */
@Mixin(LevelChunk.class)
public interface LevelChunkTickerAccessor {
    @Invoker(value = "removeBlockEntityTicker", remap = false)
    void clt$removeBlockEntityTicker(BlockPos pos);

    @Invoker(value = "updateBlockEntityTicker", remap = false)
    <T extends BlockEntity> void clt$updateBlockEntityTicker(T blockEntity);
}
