package net.pinkcats.createlazytick.config;

/**
 * Static final ablation toggles read from JVM system properties at classload time
 * so HotSpot C2 constant-folds disabled branches to zero overhead during ablation runs.
 * Defaults to safe G3 mode (L2 + flat behaviour array ON, L4 whole-entity sleep OFF).
 */
public final class AblationFlags {
    public static final boolean ENABLE_L2 = Boolean.parseBoolean(System.getProperty("clt.ablation.l2", "true"));
    public static final boolean ENABLE_BEHAVIOURS = Boolean.parseBoolean(System.getProperty("clt.ablation.behaviours", "true"));
    public static final boolean ENABLE_L4 = Boolean.parseBoolean(System.getProperty("clt.ablation.l4", "false"));
    public static final boolean ENABLE_TICKER_PARKING = Boolean.parseBoolean(System.getProperty("clt.ablation.parking", "true"));
    public static final boolean ENABLE_KINETIC_FAST_SKIP = Boolean.parseBoolean(System.getProperty("clt.ablation.kinetic_fast_skip", "true"));
    public static final boolean ENABLE_P3_FAST_PATHS = Boolean.parseBoolean(System.getProperty("clt.ablation.p3", "true"));
    public static final boolean ENABLE_ADDON_COMPAT = Boolean.parseBoolean(System.getProperty("clt.ablation.addon_compat", "true"));

    private AblationFlags() {}
}
