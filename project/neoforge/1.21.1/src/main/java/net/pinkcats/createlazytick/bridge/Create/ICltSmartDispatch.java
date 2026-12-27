package net.pinkcats.createlazytick.bridge.Create;

/**
 * Cached single-virtual-call dispatcher for SmartBlockEntity custom server ticks,
 * avoiding repeated megamorphic instanceof checks against ICltCustomTick.
 */
public interface ICltSmartDispatch {
    byte clt$getOuterDispatchMask();
    boolean clt$hasEmptyTickableBehaviours();
}
