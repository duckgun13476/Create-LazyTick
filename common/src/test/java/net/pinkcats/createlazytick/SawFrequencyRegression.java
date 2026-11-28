package net.pinkcats.createlazytick;

import java.util.Random;
import net.pinkcats.createlazytick.adaptive.saw.SawFrequencyFunction;
import net.pinkcats.createlazytick.adaptive.saw.SawFrequencyFunction.State;
import net.pinkcats.createlazytick.helper.TickIntervalMath;

/** Frozen pre-optimization formulas are the value-equivalence reference. */
public final class SawFrequencyRegression {
    private static int checks;

    public static void main(String[] args) {
        int[] limits = {1, 2, 5, 20, 60, 1000, Integer.MAX_VALUE};
        long[] ticks = {Long.MIN_VALUE, -1, 0, 1, 60, Long.MAX_VALUE};
        for (int max : limits) {
            for (int fallback : new int[]{Integer.MIN_VALUE, -1, 0, 1, 5, max, Integer.MAX_VALUE}) {
                for (long last : ticks) for (long now : ticks) {
                    compare(new State(fallback, last, max), now, max, fallback);
                }
            }
            State saturated = new State(max, 100, 30);
            check(SawFrequencyFunction.onRetryFailure(saturated, max) == saturated, "reuse saturated retry");
            check(SawFrequencyFunction.onIdleProbe(saturated, max) == saturated, "reuse saturated idle");
            State s = State.initial();
            for (int i = 0; i < 500; i++) {
                long now = i * 60L;
                compare(s, now, max, s.fallbackInterval());
                s = i % 7 == 0 ? SawFrequencyFunction.onInputArrival(s, now, max, s.fallbackInterval())
                        : SawFrequencyFunction.onIdleProbe(s, max);
                s = SawFrequencyFunction.expireAfterEmptyIdle(s, now, 120);
            }
        }
        Random random = new Random(0x534157L);
        for (int i = 0; i < 100_000; i++) {
            int max = random.nextInt(Integer.MAX_VALUE) + 1;
            compare(new State(random.nextInt(), random.nextLong(), random.nextInt()),
                    random.nextLong(), max, random.nextInt());
        }
        State high = new State(60, 100, 30);
        State lowered = SawFrequencyFunction.onRetryFailure(high, 20);
        check(lowered != high && lowered.fallbackInterval() == 20, "lower cap normalizes state");
        System.out.println("Saw frequency equivalence: " + checks + " checks passed");
    }

    private static void compare(State s, long now, int max, int current) {
        int clamped = Math.max(1, Math.min(max, s.fallbackInterval()));
        State retry = new State(TickIntervalMath.growByTenPercent(clamped, max), s.lastSuccessTick(), s.learnedPeriod());
        State output = oldOutput(s, now, max);
        State input = new State(SawFrequencyFunction.reduceAfterInput(current), output.lastSuccessTick(), output.learnedPeriod());
        check(retry.equals(SawFrequencyFunction.onRetryFailure(s, max)), "retry values");
        check(retry.equals(SawFrequencyFunction.onIdleProbe(s, max)), "idle values");
        check(output.equals(SawFrequencyFunction.onOutputSuccess(s, now, max)), "output values");
        State actual = SawFrequencyFunction.onInputArrival(s, now, max, current);
        check(input.equals(actual), "input values");
        check(SawFrequencyFunction.nextProbeInterval(input, now, max, 2)
                == SawFrequencyFunction.nextProbeInterval(actual, now, max, 2), "output schedule");
        check(SawFrequencyFunction.nextInputProbeInterval(input, now, max, 2)
                == SawFrequencyFunction.nextInputProbeInterval(actual, now, max, 2), "input schedule");
    }

    private static State oldOutput(State s, long now, int max) {
        int period = s.learnedPeriod();
        if (s.lastSuccessTick() != Long.MIN_VALUE && now > s.lastSuccessTick()) {
            int observed = clamp(now - s.lastSuccessTick(), max);
            period = period <= 0 ? observed : clamp(((long) period * 3 + observed) / 4, max);
        }
        return new State(1, now, period);
    }

    private static int clamp(long value, int max) { return (int) Math.max(1, Math.min((long) max, value)); }
    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
