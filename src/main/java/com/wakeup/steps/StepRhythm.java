package com.wakeup.steps;

/**
 * Finds walking steps in raw accelerometer readings, for phones without a usable step sensor.
 * Only a steady walking rhythm counts: steps are credited after several even ones in a row, and
 * hard or fast shaking starts the run again.
 */
public final class StepRhythm {
    static final int WARM_UP = 8;

    private static final double PEAK = 0.6;          // m/s² above the running average
    private static final double RESET = -0.2;        // must dip below this before the next step
    private static final double SHAKE = 28;          // no walking step is this hard
    private static final long SHAKING_MS = 180;      // peaks this close together are a shake
    private static final long BOUNCE_MS = 280;       // a second bump inside the same step
    private static final long PAUSE_MS = 1500;

    private double smooth, average;
    private long lastSample = -1, lastStep = -1, lastGap;
    private boolean armed = true;
    private int run, steps;

    /** @return total steps so far, after one reading of acceleration strength in m/s² */
    public int add(double strength, long ms) {
        if (lastSample < 0) {
            smooth = average = strength;
            lastSample = ms;
            return steps;
        }
        double dt = Math.max(1, ms - lastSample);
        lastSample = ms;
        smooth += (strength - smooth) * dt / (dt + 80);
        average += (strength - average) * dt / (dt + 1500);

        if (strength > SHAKE) {
            run = 0;
            return steps;
        }
        double height = smooth - average;
        if (height < RESET) {
            armed = true;
        } else if (armed && height > PEAK) {
            armed = false;
            peak(ms);
        }
        return steps;
    }

    private void peak(long ms) {
        long gap = lastStep < 0 ? Long.MAX_VALUE : ms - lastStep;
        if (gap >= SHAKING_MS && gap < BOUNCE_MS) return;
        lastStep = ms;
        if (gap < SHAKING_MS) {
            run = 0;
            return;
        }
        if (gap > PAUSE_MS) {
            run = 1;
            lastGap = 0;
            return;
        }
        boolean even = lastGap == 0 || Math.abs(gap - lastGap) <= lastGap / 2;
        lastGap = gap;
        run = even ? run + 1 : 1;
        if (run == WARM_UP) steps += WARM_UP;
        else if (run > WARM_UP) steps++;
    }
}
