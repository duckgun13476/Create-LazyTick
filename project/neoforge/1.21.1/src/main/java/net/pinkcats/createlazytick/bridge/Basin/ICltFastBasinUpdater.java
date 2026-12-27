package net.pinkcats.createlazytick.bridge.Basin;

import com.simibubi.create.foundation.blockEntity.behaviour.simple.DeferralBehaviour;

public interface ICltFastBasinUpdater {
    boolean clt$isBasinChecker(DeferralBehaviour behaviour);

    /** Returns 1 if handled (clear needsUpdate), 0 if handled (keep needsUpdate), -1 to fall back to vanilla callback. */
    int clt$tryFastUpdateBasin();
}
