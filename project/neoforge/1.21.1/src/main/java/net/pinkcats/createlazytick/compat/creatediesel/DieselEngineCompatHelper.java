package net.pinkcats.createlazytick.compat.creatediesel;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Zero-dependency reflection/MethodHandle helper for Create: Diesel Generators.
 * Only loaded when ModularDieselEngineOptMixin is applied by CltMixinPlugin.
 */
public final class DieselEngineCompatHelper {

    private static final boolean AVAILABLE;
    private static final MethodHandle GET_UPGRADE;
    private static final Object EMPTY_UPGRADE;

    static {
        boolean ok = false;
        MethodHandle mh = null;
        Object empty = null;
        try {
            ClassLoader cl = DieselEngineCompatHelper.class.getClassLoader();
            Class<?> engineCls = Class.forName(
                    "com.jesz.createdieselgenerators.content.diesel_engine.modular.ModularDieselEngineBlockEntity",
                    false, cl);
            Class<?> upgradeCls = Class.forName(
                    "com.jesz.createdieselgenerators.content.diesel_engine.EngineUpgrades",
                    false, cl);
            empty = upgradeCls.getField("EMPTY").get(null);
            mh = MethodHandles.publicLookup()
                    .findVirtual(engineCls, "getUpgrade", MethodType.methodType(upgradeCls))
                    .asType(MethodType.methodType(Object.class, Object.class));
            ok = (empty != null);
        } catch (Throwable ignored) {
            ok = false;
            mh = null;
            empty = null;
        }
        AVAILABLE = ok;
        GET_UPGRADE = mh;
        EMPTY_UPGRADE = empty;
    }

    private DieselEngineCompatHelper() {}

    public static boolean isUpgradeEmpty(Object engine) {
        if (!AVAILABLE) {
            return false;
        }
        try {
            return GET_UPGRADE.invokeExact(engine) == EMPTY_UPGRADE;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
