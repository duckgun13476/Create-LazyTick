package net.pinkcats.createlazytick.bridge.Create;

/**
 * Bridge interface allowing optional-addon mixins to opt into KineticParkMixin's
 * 59/60 steady-state fast-skip without overriding mixin-introduced methods.
 */
public interface ICltCustomKineticSkip {
    boolean clt$canKineticFastSkip();
}
