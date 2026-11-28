package net.pinkcats.createlazytick.bridge.Create;

import com.simibubi.create.content.logistics.block.funnel.FunnelTileEntity;

/** A bounded wait for an already scheduled funnel attempt, not a successful transfer. */
public interface IPortableInterfaceLease {
    void createLazyTick$awaitFunnel(FunnelTileEntity funnel, Object inventory, int remainingTicks);

    interface Source {
        IPortableInterfaceLease createLazyTick$getLeaseOwner();
    }
}
