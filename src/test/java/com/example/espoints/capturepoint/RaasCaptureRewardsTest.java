package com.example.espoints.capturepoint;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RaasCaptureRewardsTest {
    @Test
    void tracksLastCompletedOwnershipThroughWhiteFlagAndAcrossMultipleRecaptures() {
        var rewards = new RaasCaptureRewards(0, 67);
        for (String first : new String[]{"ATTACK", "DEFEND"}) {
            String enemy = first.equals("ATTACK") ? "DEFEND" : "ATTACK";
            var point = new CapturePoint("A", BlockPos.ZERO, new BlockPos(1, 1, 1));
            assertEquals(0, point.recordRaasCapture(first, rewards));
            point.setState(CaptureState.NEUTRAL);
            assertEquals(0, point.recordRaasCapture(first, rewards));
            point.setState(CaptureState.NEUTRAL);
            assertEquals(67, point.recordRaasCapture(enemy, rewards));
            assertEquals(67, point.recordRaasCapture(first, rewards));
            var nextRound = new CapturePoint("A", BlockPos.ZERO, new BlockPos(1, 1, 1));
            assertEquals(12, nextRound.recordRaasCapture(enemy, new RaasCaptureRewards(12, 67)));
        }
    }
}
