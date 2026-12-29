package net.pinkcats.createlazytick.bridge.Create;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Consolidated internal scheduling and fast-path hook contracts for CLT-R10. */
public final class CltHooks {
    private CltHooks() {}
    public interface Smart {
        byte clt$getOuterDispatchMask();
        boolean clt$isInitialized();
        boolean clt$hasEmptyTickableBehaviours();
    }
    public interface OuterSkip { boolean clt$tryOuterSkip(); }
    public interface Sleepable { boolean clt$trySkipServerTick(Level level, BlockPos pos, BlockState state); }
    public interface CustomTick { boolean clt$tryCustomTick(); }
    public interface CustomBehaviourTick { boolean clt$tryCustomBehaviourTick(); }
    public interface BeltFast {
        byte clt$getBeltRole();
        boolean clt$isControllerIdleFastSkipReady();
    }
    public interface RedstoneWake { void clt$markRedstoneDirty(); }
}
