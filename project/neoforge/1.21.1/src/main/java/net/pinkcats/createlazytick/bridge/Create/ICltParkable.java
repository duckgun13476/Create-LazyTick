package net.pinkcats.createlazytick.bridge.Create;

/**
 * Implemented by Create block entities that support safe outer-tick parking
 * (removal from Level.blockEntityTickers while provably dormant) and/or
 * zero-allocation steady-state tick gating in SmartBlockEntityTicker.
 */
public interface ICltParkable {
    boolean clt$isParked();
    void clt$wakeTicker();
    void clt$clearParked();
    /**
     * Evaluated on server ticks before SmartBlockEntity.tick().
     * @return true if this tick should be skipped (either parked out of Level.blockEntityTickers
     *         or fast-skipped on a steady-state non-validation tick).
     */
    boolean clt$tryOuterSkipOrPark();
}
