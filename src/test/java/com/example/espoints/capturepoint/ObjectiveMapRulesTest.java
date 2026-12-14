package com.example.espoints.capturepoint;

import org.junit.jupiter.api.Test;

import static com.example.espoints.capturepoint.CapturePoint.ObjectiveMarker.*;
import static com.example.espoints.capturepoint.ObjectiveMapRules.*;
import static org.junit.jupiter.api.Assertions.*;

class ObjectiveMapRulesTest {
    @Test
    void onlyOpposingFlagsOnTheContactLineHaveBadges() {
        for (boolean attacker : new boolean[]{true, false}) {
            int front = attacker ? 3 : 2;
            int enemyFront = attacker ? 2 : 3;
            assertEquals(ATTACK, marker(true, attacker, front, 1, 3, 2, false, false));
            assertEquals(DEFEND, marker(true, attacker, enemyFront, 1, 3, 2, true, false));
            assertEquals(LOCKED, marker(true, attacker, 1, 1, 3, 2, true, false));
            assertEquals(LOCKED, marker(true, attacker, 4, 1, 3, 2, false, false));
        }
    }

    @Test
    void frontlineWhiteFlagsRemainCapturableAndDiscoveredRearFlagsAreLocked() {
        assertEquals(ACTIVE_UNMARKED, marker(true, true, 1, 1, 1, 4, false, true));
        assertEquals(ACTIVE_UNMARKED, marker(true, false, 4, 1, 1, 4, false, true));
        assertEquals(LOCKED, marker(true, true, 4, 1, 1, 4, false, true));
        assertEquals(LOCKED, marker(true, true, 1, 1, 2, 4, true, false));
        for (boolean attacker : new boolean[]{true, false}) {
            assertEquals(DEFEND, marker(true, attacker, 2, 1, 2, 2, true, false));
            assertEquals(ACTIVE_UNMARKED, marker(true, attacker, 2, 1, 2, 2, false, true));
        }
        assertEquals(LOCKED, marker(true, true, 2, 1, 2, 4, true, false));
        assertFalse(canInteract(false, 4, 2));
        assertTrue(canInteract(false, 2, 2));
    }

    @Test
    void discoveryIsPrivateAndSurvivesRetreatUntilRoundReset() {
        var fog = new RaasDiscovery();
        fog.reset(5);
        assertTrue(fog.visible("ATTACK", 1));
        assertTrue(fog.visible("DEFEND", 5));
        assertFalse(fog.visible("ATTACK", 2));
        assertFalse(fog.visible("DEFEND", 4));
        fog.observe(3, 3);
        assertTrue(fog.visible("ATTACK", 3));
        assertTrue(fog.visible("DEFEND", 3));
        assertFalse(fog.visible("ATTACK", 4));
        assertFalse(fog.visible("DEFEND", 2));
        fog.observe(4, 2);
        fog.observe(2, 4);
        assertTrue(fog.visible("ATTACK", 4));
        assertTrue(fog.visible("DEFEND", 2));
        assertFalse(fog.visible("ATTACK", 5));
        assertFalse(fog.visible("DEFEND", 1));
        assertFalse(fog.visible(null, 3));
        assertFalse(fog.bothKnowAllStages());
        fog.reset(5);
        assertFalse(fog.visible("ATTACK", 4));
        assertFalse(fog.visible("DEFEND", 2));
        fog.reset(1);
        assertTrue(fog.bothKnowAllStages());
        fog.reset(0);
        assertFalse(fog.visible("ATTACK", 1));
    }

    @Test
    void parallelObjectivesShareOneSwordAndOneShieldButKeepTheirHud() {
        var displayed = java.util.EnumSet.noneOf(com.example.espoints.capturepoint.CapturePoint.ObjectiveMarker.class);
        assertEquals(ACTIVE_UNMARKED, limitRaasBadge(ACTIVE_UNMARKED, displayed));
        assertEquals(ATTACK, limitRaasBadge(ATTACK, displayed));
        assertEquals(ACTIVE_UNMARKED, limitRaasBadge(ATTACK, displayed));
        assertEquals(DEFEND, limitRaasBadge(DEFEND, displayed));
        assertEquals(ACTIVE_UNMARKED, limitRaasBadge(DEFEND, displayed));
    }

    @Test
    void aasSecuredObjectiveLocksForBothTeamsEvenWhileItsBatchIsActive() {
        assertEquals(LOCKED, marker(false, true, 1, 1, 0, 0, true, false));
        assertEquals(LOCKED, marker(false, false, 1, 1, 0, 0, false, false));
        assertEquals(ATTACK, marker(false, true, 1, 1, 0, 0, false, false));
        assertEquals(DEFEND, marker(false, false, 1, 1, 0, 0, true, false));
        assertEquals(LOCKED, marker(false, false, 2, 1, 0, 0, true, false));
    }
}
