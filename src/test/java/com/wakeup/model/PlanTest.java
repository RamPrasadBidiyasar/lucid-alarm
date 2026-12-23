package com.wakeup.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public class PlanTest {

    @Test
    public void newRoutinesNeedWalkingAndMixMissions() {
        Plan p = new Plan();
        assertEquals(Plan.CONFIRM_WALK, p.confirm);
        assertEquals(Plan.MISSION_MIXED, p.mission);
        assertFalse(p.confirmsInBed());
    }

    @Test
    public void mixedMissionsNeverRepeatOnTheNextRing() {
        Plan p = new Plan();
        for (long day = 20000; day < 20060; day++) {
            Set<String> seen = new HashSet<String>();
            for (int ring = 1; ring < 37; ring++) {
                assertNotEquals(p.missionFor(day, ring), p.missionFor(day, ring + 1));
                seen.add(p.missionFor(day, ring));
            }
            assertEquals(3, seen.size());
        }
    }

    @Test
    public void theFirstRingVariesFromDayToDay() {
        Set<String> first = new HashSet<String>();
        for (long day = 20000; day < 20020; day++) first.add(new Plan().missionFor(day, 1));
        assertEquals(3, first.size());
    }

    @Test
    public void aChosenMissionIsKept() {
        Plan p = new Plan();
        p.mission = Plan.MISSION_SHAKE;
        assertEquals(Plan.MISSION_SHAKE, p.missionFor(20000, 4));
    }

    @Test
    public void phraseAndHoldAreEasyInBed() {
        Plan p = new Plan();
        p.confirm = Plan.CONFIRM_HOLD;
        assertTrue(p.confirmsInBed());
        p.confirm = Plan.CONFIRM_PHRASE;
        assertTrue(p.confirmsInBed());
        p.confirm = Plan.CONFIRM_QR;
        assertFalse(p.confirmsInBed());
    }
}
