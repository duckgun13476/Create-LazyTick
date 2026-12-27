package net.pinkcats.createlazytick.bridge.Create;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;

/**
 * Bridge interface exposing cached controller role and weak controller lookup on FluidTankBlockEntity.
 */
public interface ICltFluidTankFastState {
    boolean clt$isCachedControllerSelf();

    FluidTankBlockEntity clt$getCachedControllerDirect();

    boolean clt$matchesCachedController(FluidTankBlockEntity expected);
}
