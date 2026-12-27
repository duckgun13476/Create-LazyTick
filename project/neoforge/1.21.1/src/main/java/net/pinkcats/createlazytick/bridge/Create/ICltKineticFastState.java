package net.pinkcats.createlazytick.bridge.Create;

/**
 * Bridge interface exposing shared steady-state kinetic fast-skip checks and
 * pending-effect invalidation on KineticBlockEntity.
 */
public interface ICltKineticFastState {
    void clt$markPendingEffects();
}
