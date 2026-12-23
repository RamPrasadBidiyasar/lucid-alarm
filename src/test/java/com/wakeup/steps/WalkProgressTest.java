package com.wakeup.steps;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WalkProgressTest {
    private static final long NOW = 1000000000L;

    @Test
    public void countsAsWalkingShortlyAfterAStep() {
        assertTrue(WalkProgress.walking(NOW - 9000, NOW));
        assertFalse(WalkProgress.walking(NOW - 10000, NOW));
    }

    @Test
    public void notWalkingBeforeTheFirstStep() {
        assertFalse(WalkProgress.walking(0, 5000));
    }

    @Test
    public void stepsSurviveAShortInterruption() {
        assertEquals(28, WalkProgress.carriedOver(28, NOW - 30000, NOW));
    }

    @Test
    public void stepsAreDroppedAfterALongBreak() {
        assertEquals(0, WalkProgress.carriedOver(28, NOW - WalkProgress.KEEP_MS, NOW));
    }

    @Test
    public void aClockChangeDropsTheSteps() {
        assertEquals(0, WalkProgress.carriedOver(28, NOW + 5000, NOW));
    }
}
