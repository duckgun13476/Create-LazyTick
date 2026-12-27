package net.pinkcats.createlazytick.bridge.Create;

/**
 * Bridge interface exposing cached role and idle controller readiness on BeltBlockEntity.
 */
public interface ICltBeltFastState {
    /**
     * @return {@code 0} if unknown, {@code 1} if controller, or {@code 2} if slave.
     */
    byte clt$getBeltRole();

    boolean clt$isControllerIdleFastSkipReady();
}
