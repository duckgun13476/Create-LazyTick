package net.pinkcats.createlazytick.bridge.Create;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public interface ICltSleepable {
    boolean clt$trySkipServerTick(Level level, BlockPos pos, BlockState state);
}
