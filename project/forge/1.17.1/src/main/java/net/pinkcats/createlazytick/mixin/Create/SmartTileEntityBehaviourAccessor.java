package net.pinkcats.createlazytick.mixin.Create;

import com.simibubi.create.foundation.tileEntity.SmartTileEntity;
import com.simibubi.create.foundation.tileEntity.TileEntityBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(value = SmartTileEntity.class, remap = false)
public interface SmartTileEntityBehaviourAccessor {
    @Accessor("behaviourList")
    List<TileEntityBehaviour> createLazyTick$getBehaviours();
}
