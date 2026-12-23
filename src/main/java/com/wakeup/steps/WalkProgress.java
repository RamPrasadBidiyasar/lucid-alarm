package com.wakeup.steps;

/** The two time rules that keep a walk going when a ring or a deadline arrives in the middle of it. */
public final class WalkProgress {
    /** You count as walking for this long after each step. */
    public static final long WALKING_MS = 10000;
    /** Steps survive a short interruption. After a longer break the walk starts again. */
    public static final long KEEP_MS = 2 * 60 * 1000L;

    private WalkProgress() {}

    public static boolean walking(long lastStepAt, long now) {
        return lastStepAt > 0 && now >= lastStepAt && now - lastStepAt < WALKING_MS;
    }

    /** Steps to start from when the walk screen opens again. */
    public static int carriedOver(int saved, long savedAt, long now) {
        return now >= savedAt && now - savedAt < KEEP_MS ? saved : 0;
    }
}
