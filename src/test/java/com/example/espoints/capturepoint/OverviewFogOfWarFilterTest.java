package com.example.espoints.capturepoint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverviewFogOfWarFilterTest {

    @Test
    void filtersRegularPlayersDuringOperationModeAndAllowsOperatorsOrSpectators() {
        assertTrue(CapturePointManager.shouldFilterOverviewFogOfWar(true, false, false),
            "行动模式中普通玩家请求据点总览必须经过战争迷雾过滤");
        assertFalse(CapturePointManager.shouldFilterOverviewFogOfWar(true, true, false),
            "管理员 OP 可查看完整据点总览");
        assertFalse(CapturePointManager.shouldFilterOverviewFogOfWar(true, false, true),
            "旁观者可查看完整据点总览");
        assertFalse(CapturePointManager.shouldFilterOverviewFogOfWar(false, false, false),
            "非行动模式无需战争迷雾过滤");
    }
}
