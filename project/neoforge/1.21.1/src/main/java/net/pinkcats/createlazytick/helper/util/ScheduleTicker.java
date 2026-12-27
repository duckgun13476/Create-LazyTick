package net.pinkcats.createlazytick.helper.util;

import java.util.concurrent.ThreadLocalRandom;

public class ScheduleTicker {

    private final int triggerInterval;
    private final Runnable targetFunction;
    private int counter;

    public ScheduleTicker(int triggerInterval, Runnable targetFunction) {
        if (triggerInterval <= 0) {
            throw new IllegalArgumentException("Trigger interval must be a positive integer, current value: " + triggerInterval);
        }
        if (targetFunction == null) {
            throw new IllegalArgumentException("Target function cannot be null");
        }
        this.triggerInterval = triggerInterval;
        this.targetFunction = targetFunction;
        this.counter = ThreadLocalRandom.current().nextInt(triggerInterval);
    }

    public void RandomTick() {
        if (++counter >= triggerInterval) {
            counter = 0;
            targetFunction.run();
        }
    }
}
