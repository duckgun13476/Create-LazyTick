package net.pinkcats.createlazytick.helper;

/** Integer tick calculations with widened intermediates before applying their bounds. */
public final class TickIntervalMath {
    private TickIntervalMath() {
    }

    public static int growByTenPercent(int current, int maximum) {
        return (int) Math.min((long) maximum, (long) current + Math.max(1, current / 10));
    }

    // A low dynamic cap limits extra waiting; it must not overclock Create's normal extraction.
    public static int funnelInterval(int interval, int nativeTicks, int minimum, int maximum, int percent) {
        int cap = percentage(maximum, percent <= 0 ? 100 : percent);
        int floor = minimum > 0 && minimum < nativeTicks ? minimum : nativeTicks;
        int requested = Math.max(interval, minimum);
        return Math.max(floor, Math.min(requested, cap));
    }

    public static int percentage(int maximum, int percentage) {
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, (long) maximum * percentage / 100));
    }
}
