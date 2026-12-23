package com.wakeup.steps;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StepRhythmTest {
    private long now;

    /** Feeds a 50 Hz bounce and returns the total counted. */
    private int move(StepRhythm r, double perSecond, double strength, int seconds) {
        int total = 0;
        for (int i = 0; i < seconds * 50; i++) {
            now += 20;
            total = r.add(9.8 + strength * Math.sin(2 * Math.PI * perSecond * now / 1000.0), now);
        }
        return total;
    }

    @Test
    public void countsSteadyWalking() {
        int steps = move(new StepRhythm(), 1.8, 3, 20);
        assertTrue("36 steps walked, counted " + steps, steps >= 32 && steps <= 37);
    }

    @Test
    public void countsSlowSleepyWalking() {
        int steps = move(new StepRhythm(), 1.2, 2, 30);
        assertTrue("36 steps walked, counted " + steps, steps >= 32 && steps <= 37);
    }

    @Test
    public void lyingStillCountsNothing() {
        assertEquals(0, move(new StepRhythm(), 0.25, 0.3, 60));
    }

    @Test
    public void aFewMovementsInBedCountNothing() {
        StepRhythm r = new StepRhythm();
        for (int i = 0; i < 10; i++) {
            move(r, 1.8, 3, 2);
            assertEquals(0, move(r, 1, 0, 3));
        }
    }

    @Test
    public void hardShakingCountsNothing() {
        assertEquals(0, move(new StepRhythm(), 2.5, 25, 20));
    }

    @Test
    public void fastShakingCountsNothing() {
        assertEquals(0, move(new StepRhythm(), 6, 12, 20));
    }

    @Test
    public void walkingAgainAfterAPauseKeepsTheTotal() {
        StepRhythm r = new StepRhythm();
        int first = move(r, 1.8, 3, 10);
        assertEquals(first, move(r, 1, 0, 5));
        assertTrue(move(r, 1.8, 3, 10) >= first + 14);
    }
}
