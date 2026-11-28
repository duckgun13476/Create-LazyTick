package net.pinkcats.createlazytick.mixin.OptElement.funnel;

import com.simibubi.create.content.contraptions.components.actors.PortableItemInterfaceTileEntity;
import net.pinkcats.createlazytick.bridge.Create.IPortableInterfaceLease;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "com.simibubi.create.content.contraptions.components.actors.PortableItemInterfaceTileEntity$InterfaceItemHandler", remap = false)
public abstract class PortableItemHandlerLeaseMixin implements IPortableInterfaceLease.Source {
    @Shadow @Final PortableItemInterfaceTileEntity this$0;

    @Override
    public IPortableInterfaceLease createLazyTick$getLeaseOwner() {
        return (IPortableInterfaceLease) this$0;
    }
}
