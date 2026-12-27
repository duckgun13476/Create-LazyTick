
package net.pinkcats.createlazytick.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import java.util.List;

public class ServerConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec SPEC;

    // ==========================================
    // ServerConfig Spec Objects (Private)
    // ==========================================

    // General
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_TICK;
    private static final ModConfigSpec.BooleanValue ENABLE_INFO_LOG;
    private static final ModConfigSpec.BooleanValue ENABLE_DEBUG_LOG;
    private static final ModConfigSpec.IntValue GLOBAL_CACHE_RECORD_DELAY;

    // Fluids
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_FLUID;
    private static final ModConfigSpec.IntValue FLUID_DELAY_MAX;

    // Logistics (Funnel, Chute, Belt)
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_FUNNEL;
    private static final ModConfigSpec.BooleanValue ENABLE_FUNNEL_OVERCLOCK;
    private static final ModConfigSpec.IntValue FUNNEL_DELAY_MAX;
    private static final ModConfigSpec.IntValue FUNNEL_DELAY_MIN;
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_CHUTE;
    private static final ModConfigSpec.IntValue CHUTE_DELAY_MAX;
    private static final ModConfigSpec.IntValue CHUTE_FAILED_PULL_RETRY_TICKS;
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_BELT;
    private static final ModConfigSpec.IntValue BELT_DELAY_MAX;
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_BELT_STALLED_PASSENGERS;
    private static final ModConfigSpec.IntValue BELT_STALLED_PASSENGER_INTERVAL;

    // Processing (Depot, Saw, Basin, Item Drain, Deployer, Spout)
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_DEPOT;
    private static final ModConfigSpec.IntValue DEPOT_DELAY_MAX;
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_SAW;
    private static final ModConfigSpec.IntValue SAW_DELAY_MAX;
    private static final ModConfigSpec.IntValue SAW_BLOCKED_OUTPUT_RETRY_MIN;
    private static final ModConfigSpec.BooleanValue ENABLE_CACHE_SAW;
    private static final ModConfigSpec.IntValue SAW_CACHE_MAX;
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_BASIN;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> EXTRA_BASIN_RELATED_RECIPE_TYPES;
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_ITEM_DRAIN;
    private static final ModConfigSpec.IntValue ITEM_DRAIN_DELAY_MAX;
    private static final ModConfigSpec.BooleanValue ENABLE_CACHE_DEPLOYER;
    private static final ModConfigSpec.BooleanValue ENABLE_CACHE_SPOUT;
    private static final ModConfigSpec.IntValue SPOUT_CACHE_MAX;

    // Crafter
    private static final ModConfigSpec.BooleanValue ENABLE_CACHE_CRAFTER;
    private static final ModConfigSpec.BooleanValue ENABLE_CACHE_CRAFTER_DEBUGGER;
    private static final ModConfigSpec.IntValue CRAFTER_GLOBAL_CACHE_MAX;
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_CRAFTER_REDSTONE;
    private static final ModConfigSpec.IntValue CRAFTER_REDSTONE_DELAY_MAX;

    // Factory Gauge
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_FACTORY_GAUGE;
    private static final ModConfigSpec.IntValue FACTORY_GAUGE_STABLE_DELAY_MAX;

    // Mechanical Arm
    private static final ModConfigSpec.BooleanValue ENABLE_LAZY_ARM;
    private static final ModConfigSpec.IntValue ARM_DELAY_MAX;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> ARM_IGNORE_LAZYTICK_LIST;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> ARM_WEAK_LAZYTICK_LIST;
    private static final ModConfigSpec.IntValue ARM_WEAK_DELAY_MAX;

    // LazyTick-Clock
    private static final ModConfigSpec.ConfigValue<List<? extends Integer>> CLOCK_MODE_SEQUENCE;
    private static final ModConfigSpec.BooleanValue CLOCK_MODE_DEFAULT_DYNAMIC;

    // ==========================================
    // Initialization Block
    // ==========================================
    static {
        // --- General Settings ---
        BUILDER.comment("Global Settings").push("general");

        ENABLE_LAZY_TICK = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable lazy tick mixin")
                .define("enable_lazy_tick", true);

        ENABLE_INFO_LOG = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to print CreateLazyTick info/warn logs.")
                .define("enable_info_log", true);

        ENABLE_DEBUG_LOG = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to print CreateLazyTick debug logs.")
                .define("enable_debug_log", false);

        GLOBAL_CACHE_RECORD_DELAY = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("""
                        Delay time (in seconds) for global cache to start recording again after a server reload.
                        This setting prevents abnormal recipes from being recorded in the global cache due to unstable recipes after a reload.
                        Warning: A lower value carries higher risks. Please consider carefully before changing this setting.""")
                .defineInRange("global_cache_record_delay", 40, 20, 600);

        BUILDER.pop();

        // --- Fluid Settings ---
        BUILDER.comment("Fluid System Settings").push("fluids");

        ENABLE_LAZY_FLUID = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable fluid pipe lazy tick")
                .define("enable_lazy_fluid", true);

        FLUID_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Delay ticks for fluid system.(Large number is not recommended.)")
                .defineInRange("Fluid_delay_max", 5, 1, 10);

        BUILDER.pop();

        // --- Logistics Settings (Funnels, Chutes, Belts) ---
        BUILDER.comment("Logistics Blocks Settings").push("logistics");

        // Funnel
        ENABLE_LAZY_FUNNEL = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable funnel lazy tick")
                .define("enable_lazy_funnel", true);
            ENABLE_FUNNEL_OVERCLOCK = BUILDER
                .comment("WARNING: Funnel overclocking may cause lag under frequent redstone pulses.",
                        "This conflicts with Create Lazy Tick's optimization goal. Enable only if needed.")
                .define("enable_funnel_overclock", false);
        FUNNEL_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("max delay tick if funnel is rest")
                .defineInRange("funnel_delay_max", 60, 20, Integer.MAX_VALUE);
        FUNNEL_DELAY_MIN = BUILDER
                .comment("Minimum dynamic funnel extraction interval in ticks, capped by the funnel's dynamic maximum.",
                        "0 (default) follows Create's defaultExtractionTimer. Positive values set a custom minimum.",
                        "Higher values can slow item transfer. Fixed mode is unaffected.")
                .defineInRange("funnel_delay_min", 0, 0, Integer.MAX_VALUE);

        // Chute
        ENABLE_LAZY_CHUTE = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable chute lazy tick")
                .define("enable_lazy_chute", true);
        CHUTE_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("max delay tick if chute is rest")
                .defineInRange("chute_delay_max", 60, 20, Integer.MAX_VALUE);
        CHUTE_FAILED_PULL_RETRY_TICKS = BUILDER
                .comment("Ticks between failed pulls from known stationary inventories. 1 retries every tick.")
                .defineInRange("chute_failed_pull_retry_ticks", 8, 1, Integer.MAX_VALUE);

        // Belt
        ENABLE_LAZY_BELT = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable belt lazy tick")
                .define("enable_lazy_belt", true);
        BELT_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("max delay tick if belt is rest")
                .defineInRange("belt_delay_max", 60, 20, Integer.MAX_VALUE);
        ENABLE_LAZY_BELT_STALLED_PASSENGERS = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Reduce repeated belt movement attempts for non-player living entities that remain blocked")
                .define("enable_lazy_belt_stalled_passengers", true);
        BELT_STALLED_PASSENGER_INTERVAL = BUILDER
                .comment("")
                .comment("Ticks between retrying a belt passenger that stayed stationary for two movement attempts")
                .defineInRange("belt_stalled_passenger_interval", 5, 2, 20);

        BUILDER.pop();

        // --- Processing Settings (Depot, Saw, Basin, Item Drain, Deployer, Spout) ---
        BUILDER.comment("Processing Blocks Settings").push("processing");

        // Depot
        ENABLE_LAZY_DEPOT = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable depot lazy tick")
                .define("enable_lazy_depot", true);
        DEPOT_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("max delay tick if depot is rest")
                .defineInRange("depot_delay_max", 60, 20, Integer.MAX_VALUE);

        // Saw
        ENABLE_LAZY_SAW = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable saw lazy tick")
                .define("enable_lazy_saw", true);
        SAW_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("max delay tick if saw is rest")
                .defineInRange("saw_delay_max", 60, 20, Integer.MAX_VALUE);
        SAW_BLOCKED_OUTPUT_RETRY_MIN = BUILDER
                .comment("Minimum ticks between blocked output retries in dynamic mode, subject to the dynamic delay cap. 1 adds no extra delay.")
                .defineInRange("saw_blocked_output_retry_min", 1, 1, Integer.MAX_VALUE);
        ENABLE_CACHE_SAW = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable saw cache to improve efficiency of finding recipes")
                .define("enable_cache_saw", true);
        SAW_CACHE_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("max cache count for each saw")
                .defineInRange("saw_cache_max", 60, 1, Integer.MAX_VALUE);

        // Basin
        ENABLE_LAZY_BASIN = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable basin lazy tick by cached recipes(Influence on mechanical mixer and mechanical press)")
                .define("enable_lazy_basin", true);

        EXTRA_BASIN_RELATED_RECIPE_TYPES = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Additional recipe type resource locations to include in the basin recipe index.",
                        "These types will be considered in addition to the default types (BASIN, MIXING, COMPACTING, PRESSING).",
                        "Example: [\"create:cutting\", \"othermod:mixing\"]")
                .defineListAllowEmpty("extra_basin_related_recipe_types", java.util.Collections.emptyList(),
                        () -> "" ,o -> o instanceof String);

        // Item Drain
        ENABLE_LAZY_ITEM_DRAIN = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable item drain lazy tick")
                .define("enable_lazy_item_drain", true);
        ITEM_DRAIN_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("max delay tick if something stuck on the item drain")
                .defineInRange("item_drain_delay_max", 60, 20, Integer.MAX_VALUE);

        // Deployer
        ENABLE_CACHE_DEPLOYER = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable deployer cache to improve efficiency")
                .define("enable_cache_deployer", true);

        // Spout
        ENABLE_CACHE_SPOUT = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable global spout cache.")
                .define("enable_cache_spout", true);
        SPOUT_CACHE_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("max cache count for global spout cache")
                .defineInRange("spout_cache_max", 500, 1, Integer.MAX_VALUE);


        BUILDER.pop();

        // --- Crafter Settings ---
        BUILDER.comment("Crafter Settings").push("crafter");

        ENABLE_CACHE_CRAFTER = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable crafter cache to improve efficiency of finding recipes")
                .define("enable_cache_crafter", true);
        ENABLE_CACHE_CRAFTER_DEBUGGER = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable crafter debugger to show cache stats.")
                .define("enable_cache_crafter_debugger", false);
        CRAFTER_GLOBAL_CACHE_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("max cache count for global crafter")
                .defineInRange("crafter_global_cache_max", 500, 10, Integer.MAX_VALUE);
        ENABLE_LAZY_CRAFTER_REDSTONE = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("""
                        Whether to enable crafter redstone lazy tick.
                        Note: When this option is enabled, if you attempt to activate a mechanical crafter in a lazy-loaded state via redstone,
                        you must ensure that the duration of the changed redstone signal is longer than the lazy-loading interval.
                        A mechanical crafter in an active state can respond immediately without requiring the above conditions.""")
                .define("enable_lazy_crafter_redstone", true);
        CRAFTER_REDSTONE_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("The maximum delay for activating a mechanical crafter via redstone after it has been inactive for a period of time.")
                .defineInRange("crafter_redstone_delay_max", 15, 0, Integer.MAX_VALUE);

        BUILDER.pop();

        // --- Factory Gauge Settings ---
        BUILDER.comment("Factory Gauge Settings").push("factory-gauge");

        ENABLE_LAZY_FACTORY_GAUGE = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to adaptively reduce stable factory gauge storage checks.")
                .define("enable_lazy_factory_gauge", true);
        FACTORY_GAUGE_STABLE_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Maximum interval for a factory gauge that has repeatedly observed no state changes.")
                .defineInRange("factory_gauge_stable_delay_max", 60, 1, Integer.MAX_VALUE);

        BUILDER.pop();

        // --- Mechanical Arm Settings ---
        BUILDER.comment("Mechanical Arm Settings").push("arm");

        ENABLE_LAZY_ARM = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("Whether to enable mechanical arm lazy tick")
                .define("enable_lazy_arm", true);
        ARM_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("max delay tick if arm is searching for items/targets")
                .defineInRange("arm_delay_max", 60, 1, Integer.MAX_VALUE);

        ARM_IGNORE_LAZYTICK_LIST = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("List of blocks that force the arm to work at full speed (Disable Lazy Tick).",
                        "Use this for fast-moving inputs like belts.")
                .defineListAllowEmpty("arm_ignore_lazytick_list",
                        java.util.List.of("create:belt"), // 默认传送带全速
                        () -> "",
                        o -> o instanceof String);

        ARM_WEAK_LAZYTICK_LIST = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("List of blocks that allow lazy ticking but with a reduced max delay (Weak Lazy).",
                        "Use this for time-sensitive outputs like blaze burners.")
                .defineListAllowEmpty("arm_weak_lazytick_list",
                        java.util.List.of("create:blaze_burner"), // 默认燃烧室浅睡眠
                        () -> "",
                        o -> o instanceof String);

        ARM_WEAK_DELAY_MAX = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment("The max delay tick for blocks in the 'Weak Lazy' list.")
                .defineInRange("arm_weak_delay_max", 10, 1, Integer.MAX_VALUE);

        BUILDER.pop();

        BUILDER.comment("Lazytick-Clock Settings").push("lazytick-clock");

        CLOCK_MODE_SEQUENCE = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment(" [Clock Item] Right-click Cycle Sequence")
                .comment(" Defines the sequence of values cycled through when right-clicking a machine with the Clock Item.")
                .comment(" Only integers between 0 and 100 are allowed.")
                .comment("   0   = Disable Optimization (Run at full speed)")
                .comment("   100 = Maximum Effect (Represents Max Dynamic Limit % or Max Forced Interval %, depending on the mode)")
                .comment(" Default: [0, 25, 50, 75, 100]")
                .defineListAllowEmpty("clock_mode_sequence",
                        List.of(0, 25, 50, 75, 100),
                        () -> 50,
                        obj -> obj instanceof Integer && (Integer) obj >= 0 && (Integer) obj <= 100);

        CLOCK_MODE_DEFAULT_DYNAMIC = BUILDER
                .comment("")
                .comment("--------------------------------------------------------------------------")
                .comment(" [Clock Item] Default Mode Preference")
                .comment(" Determines which mode the clock item will adjust when right-clicking.")
                .comment("   true  = Dynamic Mode (Adjusts the dynamic optimization limit %)")
                .comment("   false = Forced Mode (Adjusts the fixed sleep interval %)")
                .define("clock_mode_default_dynamic", true);

        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    // ==========================================
    // Primitive Cache (refreshed on config load/reload)
    // ==========================================
    private static volatile boolean cEnableLazyTick = true;
    private static volatile boolean cEnableInfoLog = true;
    private static volatile boolean cEnableDebugLog = false;
    private static volatile int cGlobalCacheRecordDelay = 40;
    private static volatile boolean cEnableLazyFluid = true;
    private static volatile int cFluidDelayMax = 5;
    private static volatile boolean cEnableLazyFunnel = true;
    private static volatile boolean cEnableFunnelOverclock = false;
    private static volatile int cFunnelDelayMax = 60;
    private static volatile int cFunnelDelayMin = 0;
    private static volatile boolean cEnableLazyChute = true;
    private static volatile int cChuteDelayMax = 60;
    private static volatile int cChuteFailedPullRetryTicks = 8;
    private static volatile boolean cEnableLazyBelt = true;
    private static volatile int cBeltDelayMax = 60;
    private static volatile boolean cEnableLazyBeltStalledPassengers = true;
    private static volatile int cBeltStalledPassengerInterval = 5;
    private static volatile boolean cEnableLazyDepot = true;
    private static volatile int cDepotDelayMax = 60;
    private static volatile boolean cEnableLazySaw = true;
    private static volatile int cSawDelayMax = 60;
    private static volatile int cSawBlockedOutputRetryMin = 1;
    private static volatile boolean cEnableCacheSaw = true;
    private static volatile int cSawCacheMax = 60;
    private static volatile boolean cEnableLazyBasin = true;
    private static volatile boolean cEnableLazyItemDrain = true;
    private static volatile int cItemDrainDelayMax = 60;
    private static volatile boolean cEnableCacheDeployer = true;
    private static volatile boolean cEnableCacheSpout = true;
    private static volatile int cSpoutCacheMax = 500;
    private static volatile boolean cEnableCacheCrafter = true;
    private static volatile boolean cEnableCacheCrafterDebugger = false;
    private static volatile int cCrafterGlobalCacheMax = 500;
    private static volatile boolean cEnableLazyCrafterRedstone = true;
    private static volatile int cCrafterRedstoneDelayMax = 15;
    private static volatile boolean cEnableLazyFactoryGauge = true;
    private static volatile int cFactoryGaugeStableDelayMax = 60;
    private static volatile boolean cEnableLazyArm = true;
    private static volatile int cArmDelayMax = 60;
    private static volatile int cArmWeakDelayMax = 10;
    private static volatile boolean cClockModeDefaultDynamic = true;

    public static void bake() {
        if (!SPEC.isLoaded()) return;
        cEnableLazyTick = ENABLE_LAZY_TICK.get();
        cEnableInfoLog = ENABLE_INFO_LOG.get();
        cEnableDebugLog = ENABLE_DEBUG_LOG.get();
        cGlobalCacheRecordDelay = GLOBAL_CACHE_RECORD_DELAY.get();
        cEnableLazyFluid = ENABLE_LAZY_FLUID.get();
        cFluidDelayMax = FLUID_DELAY_MAX.get();
        cEnableLazyFunnel = ENABLE_LAZY_FUNNEL.get();
        cEnableFunnelOverclock = ENABLE_FUNNEL_OVERCLOCK.get();
        cFunnelDelayMax = FUNNEL_DELAY_MAX.get();
        cFunnelDelayMin = FUNNEL_DELAY_MIN.get();
        cEnableLazyChute = ENABLE_LAZY_CHUTE.get();
        cChuteDelayMax = CHUTE_DELAY_MAX.get();
        cChuteFailedPullRetryTicks = CHUTE_FAILED_PULL_RETRY_TICKS.get();
        cEnableLazyBelt = ENABLE_LAZY_BELT.get();
        cBeltDelayMax = BELT_DELAY_MAX.get();
        cEnableLazyBeltStalledPassengers = ENABLE_LAZY_BELT_STALLED_PASSENGERS.get();
        cBeltStalledPassengerInterval = BELT_STALLED_PASSENGER_INTERVAL.get();
        cEnableLazyDepot = ENABLE_LAZY_DEPOT.get();
        cDepotDelayMax = DEPOT_DELAY_MAX.get();
        cEnableLazySaw = ENABLE_LAZY_SAW.get();
        cSawDelayMax = SAW_DELAY_MAX.get();
        cSawBlockedOutputRetryMin = SAW_BLOCKED_OUTPUT_RETRY_MIN.get();
        cEnableCacheSaw = ENABLE_CACHE_SAW.get();
        cSawCacheMax = SAW_CACHE_MAX.get();
        cEnableLazyBasin = ENABLE_LAZY_BASIN.get();
        cEnableLazyItemDrain = ENABLE_LAZY_ITEM_DRAIN.get();
        cItemDrainDelayMax = ITEM_DRAIN_DELAY_MAX.get();
        cEnableCacheDeployer = ENABLE_CACHE_DEPLOYER.get();
        cEnableCacheSpout = ENABLE_CACHE_SPOUT.get();
        cSpoutCacheMax = SPOUT_CACHE_MAX.get();
        cEnableCacheCrafter = ENABLE_CACHE_CRAFTER.get();
        cEnableCacheCrafterDebugger = ENABLE_CACHE_CRAFTER_DEBUGGER.get();
        cCrafterGlobalCacheMax = CRAFTER_GLOBAL_CACHE_MAX.get();
        cEnableLazyCrafterRedstone = ENABLE_LAZY_CRAFTER_REDSTONE.get();
        cCrafterRedstoneDelayMax = CRAFTER_REDSTONE_DELAY_MAX.get();
        cEnableLazyFactoryGauge = ENABLE_LAZY_FACTORY_GAUGE.get();
        cFactoryGaugeStableDelayMax = FACTORY_GAUGE_STABLE_DELAY_MAX.get();
        cEnableLazyArm = ENABLE_LAZY_ARM.get();
        cArmDelayMax = ARM_DELAY_MAX.get();
        cArmWeakDelayMax = ARM_WEAK_DELAY_MAX.get();
        cClockModeDefaultDynamic = CLOCK_MODE_DEFAULT_DYNAMIC.get();
    }

    // ==========================================
    // Public Access Methods
    // ==========================================

    public static boolean getEnableLazyTick() {
        return cEnableLazyTick;
    }

    public static int getGlobalCacheRecordDelay() {
        return cGlobalCacheRecordDelay;
    }

    public static boolean getEnableInfoLog() {
        return cEnableInfoLog;
    }

    public static boolean getEnableDebugLog() {
        return cEnableDebugLog;
    }

    public static boolean getEnableLazyFluid() {
        return cEnableLazyFluid;
    }

    public static int getFluidDelayMax() {
        return cFluidDelayMax;
    }

    public static boolean getEnableLazyFunnel() {
        return cEnableLazyFunnel;
    }

    public static boolean getEnableFunnelOverclock() {
        return cEnableFunnelOverclock;
    }

    public static int getFunnelDelayMax() {
        return cFunnelDelayMax;
    }

    public static int getFunnelDelayMin() {
        return cFunnelDelayMin;
    }

    public static boolean getEnableLazyChute() {
        return cEnableLazyChute;
    }

    public static int getChuteDelayMax() {
        return cChuteDelayMax;
    }

    public static int getChuteFailedPullRetryTicks() {
        return cChuteFailedPullRetryTicks;
    }

    public static boolean getEnableLazyBelt() {
        return cEnableLazyBelt;
    }

    public static int getBeltDelayMax() {
        return cBeltDelayMax;
    }

    public static boolean getEnableLazyBeltStalledPassengers() {
        return cEnableLazyBeltStalledPassengers;
    }

    public static int getBeltStalledPassengerInterval() {
        return cBeltStalledPassengerInterval;
    }

    public static boolean getEnableLazyDepot() {
        return cEnableLazyDepot;
    }

    public static int getDepotDelayMax() {
        return cDepotDelayMax;
    }

    public static boolean getEnableLazySaw() {
        return cEnableLazySaw;
    }

    public static int getSawDelayMax() {
        return cSawDelayMax;
    }

    public static int getSawBlockedOutputRetryMin() {
        return cSawBlockedOutputRetryMin;
    }

    public static boolean getEnableCacheSaw() {
        return cEnableCacheSaw;
    }

    public static int getSawCacheMax() {
        return cSawCacheMax;
    }

    public static boolean getEnableLazyBasin() {
        return cEnableLazyBasin;
    }

    public static List<? extends String> getExtraBasinRelatedRecipeTypes() {
        return EXTRA_BASIN_RELATED_RECIPE_TYPES.get();
    }

    public static boolean getEnableLazyItemDrain() {
        return cEnableLazyItemDrain;
    }

    public static int getItemDrainDelayMax() {
        return cItemDrainDelayMax;
    }

    public static boolean getEnableCacheDeployer() {
        return cEnableCacheDeployer;
    }

    public static boolean getEnableCacheSpout() {
        return cEnableCacheSpout;
    }

    public static int getSpoutCacheMax() {
        return cSpoutCacheMax;
    }

    public static boolean getEnableCacheCrafter() {
        return cEnableCacheCrafter;
    }

    public static boolean getEnableCacheCrafterDebugger() {
        return cEnableCacheCrafterDebugger;
    }

    public static int getCrafterGlobalCacheMax() {
        return cCrafterGlobalCacheMax;
    }

    public static boolean getEnableLazyCrafterRedstone() {
        return cEnableLazyCrafterRedstone;
    }

    public static int getCrafterRedstoneDelayMax() {
        return cCrafterRedstoneDelayMax;
    }

    public static boolean getEnableLazyFactoryGauge() {
        return cEnableLazyFactoryGauge;
    }

    public static int getFactoryGaugeStableDelayMax() {
        return cFactoryGaugeStableDelayMax;
    }

    public static boolean getEnableLazyArm() {
        return cEnableLazyArm;
    }

    public static int getArmDelayMax() {
        return cArmDelayMax;
    }

    public static List<? extends String> getArmIgnoreLazytickList() {
        return ARM_IGNORE_LAZYTICK_LIST.get();
    }

    public static List<? extends String> getArmWeakLazytickList() {
        return ARM_WEAK_LAZYTICK_LIST.get();
    }

    public static int getArmWeakDelayMax() {
        return cArmWeakDelayMax;
    }

    public static List<? extends Integer> getClockModeSequence() {
        return CLOCK_MODE_SEQUENCE.get();
    }

    public static boolean getClockModeDefaultDynamic() {
        return cClockModeDefaultDynamic;
    }
}
