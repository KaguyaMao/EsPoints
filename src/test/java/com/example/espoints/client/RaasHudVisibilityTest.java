package com.example.espoints.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RaasHudVisibilityTest {

    @Test
    void showsRaasStageTwoPlusPointsRegardlessOfCurrentBatch() {
        assertTrue(ClientBattleState.isPointHudVisible(true, 1, 2, true, 0, true),
            "RAAS 2+ 阶段点位必须正常显示占点 HUD");
        assertTrue(ClientBattleState.isPointHudVisible(true, 1, 4, true, 100, false),
            "RAAS 下已占领前线点位也应显示 HUD");
    }

    @Test
    void aasHidesLockedFutureBatchButShowsCurrentAndContestedPoints() {
        assertTrue(ClientBattleState.isPointHudVisible(true, 2, 2, false, 100, false));
        assertTrue(ClientBattleState.isPointHudVisible(true, 2, 1, false, 100, false));
        assertFalse(ClientBattleState.isPointHudVisible(true, 2, 3, false, 100, false),
            "AAS 未解锁的未来守方满进度据点不应提前显示 HUD");
        assertTrue(ClientBattleState.isPointHudVisible(true, 2, 3, false, 50, true),
            "处于争夺或非满进度状态时应显示 HUD");
    }
}
