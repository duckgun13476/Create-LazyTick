package net.pinkcats.createlazytick.mixin.OptElement.fluid;

import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.pinkcats.createlazytick.bridge.Create.ICltSleepable;
import net.pinkcats.createlazytick.bridge.Create.ICltSmartInitialized;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = FluidPipeBlockEntity.class, remap = false)
public abstract class FluidPipeSleepMixin extends SmartBlockEntity implements ICltSleepable {

    @Unique
    private int clt$pipeSkipTick = 0;

    protected FluidPipeSleepMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean clt$trySkipServerTick(Level level, BlockPos pos, BlockState state) {
        if (!ServerConfig.getEnableLazyFluid() || !((ICltSmartInitialized) this).clt$isInitialized()) {
            this.clt$pipeSkipTick = 0;
            return false;
        }
        int delay = ServerConfig.getFluidDelayMax();
        if (delay <= 1) {
            this.clt$pipeSkipTick = 0;
            return false;
        }
        // Always wake on gameTime % 40 == 0 so FluidNetwork.tick()'s 40-tick target re-discovery is never phase-locked out.
        if ((level.getGameTime() % 40L) == 0L) {
            this.clt$pipeSkipTick = 0;
            return false;
        }
        this.clt$pipeSkipTick++;
        if (this.clt$pipeSkipTick < delay) {
            return true;
        }
        this.clt$pipeSkipTick = 0;
        return false;
    }
}
