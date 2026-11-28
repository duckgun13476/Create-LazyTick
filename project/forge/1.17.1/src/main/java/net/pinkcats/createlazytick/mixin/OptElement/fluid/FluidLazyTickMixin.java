package net.pinkcats.createlazytick.mixin.OptElement.fluid;


import com.simibubi.create.content.contraptions.fluids.FluidTransportBehaviour;
import com.simibubi.create.foundation.tileEntity.SmartTileEntity;
import com.simibubi.create.foundation.tileEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.tileEntity.TileEntityBehaviour;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.pinkcats.createlazytick.config.ServerConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(value = FluidTransportBehaviour.class, remap = false)
public class FluidLazyTickMixin extends TileEntityBehaviour {


    @Shadow
    public static final BehaviourType<FluidTransportBehaviour> TYPE = new BehaviourType<>();


    public FluidLazyTickMixin(SmartTileEntity be) {
        super(be);
    }

    @Unique
    int CLT$pipeTick = 0;

    @Shadow
    public BehaviourType<?> getType() {return TYPE;}

    @Inject(method = "tick" ,at=@At("HEAD" ),cancellable = true,remap = false)
    public void tick(CallbackInfo ci) {
        if (!ServerConfig.getEnableLazyTick() || !ServerConfig.getEnableLazyFluid()) {
            return;
        }

        CLT$pipeTick++;
        if (CLT$pipeTick < ServerConfig.getFluidDelayMax())
        {
            ci.cancel();
            return;
        }
        CLT$pipeTick =0;
    }


}
