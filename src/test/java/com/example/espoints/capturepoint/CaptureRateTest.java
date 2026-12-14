package com.example.espoints.capturepoint;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static com.example.espoints.capturepoint.CapturePoint.ObjectiveMarker.*;
import static org.junit.jupiter.api.Assertions.*;

class CaptureRateTest {
    private static CapturePoint point() {
        return new CapturePoint("A", BlockPos.ZERO, new BlockPos(4, 4, 4));
    }

    @ParameterizedTest
    @CsvSource({"0,0", "1,1", "3,1", "4,2", "7,2", "8,3", "11,3", "12,4", "20,4"})
    void headcountDifferenceSetsProgressAndReplicatedArrows(int difference, int rate) {
        for (String team : new String[]{"ATTACK", "DEFEND"}) {
            String other = team.equals("ATTACK") ? "DEFEND" : "ATTACK";
            var counts = Map.of(team, difference + 3, other, 3);
            var flag = point();
            flag.updateFromCounts(counts, 40);
            assertEquals(5 * rate, flag.getProgress());
            assertEquals(rate, flag.getProgressArrows());
            flag.setState(CaptureState.CAPTURED);
            flag.setCaptorName(other);
            flag.setProgress(100);
            flag.updateFromCounts(counts, 40);
            assertEquals(100 - 5 * rate, flag.getProgress());
            assertEquals(-rate, flag.getProgressArrows());
            for (var marker : new CapturePoint.ObjectiveMarker[]{ATTACK, DEFEND, LOCKED}) {
                var buf = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    flag.toSerializable().withMapPresentation("", marker).toNetwork(buf);
                    var client = point();
                    client.restoreFromSerializable(CapturePoint.SerializableCapturePoint.fromNetwork(buf));
                    assertEquals(marker, client.getObjectiveMarker());
                    assertEquals(marker == LOCKED ? 0 : -rate, client.getProgressArrows());
                } finally {
                    buf.release();
                }
            }
        }
    }

    @Test
    void changingMajorityClampsAtEndpointsWithoutUndercountingArrows() {
        var flag = point();
        var attack = Map.of("ATTACK", 15, "DEFEND", 3);
        var defend = Map.of("DEFEND", 11, "ATTACK", 3);
        flag.updateFromCounts(attack, 198);
        assertEquals(99, flag.getProgress());
        flag.updateFromCounts(attack, 40);
        assertEquals(100, flag.getProgress());
        assertEquals(4, flag.getProgressArrows());
        flag.updateFromCounts(attack, 40);
        assertEquals(0, flag.getProgressArrows());
        flag.updateFromCounts(defend, 40);
        assertEquals(85, flag.getProgress());
        flag.updateFromCounts(Map.of("ATTACK", 2, "DEFEND", 2), 40);
        assertEquals(85, flag.getProgress());
        assertEquals(0, flag.getProgressArrows());
        flag.updateFromCounts(Map.of("ATTACK", 5, "DEFEND", 1), 40);
        assertEquals(95, flag.getProgress());
        assertEquals(2, flag.getProgressArrows());
        flag.updateFromCounts(defend, 280);
        assertEquals(CaptureState.NEUTRAL, flag.getState());
        assertEquals(-3, flag.getProgressArrows());
        flag.updateFromCounts(defend, 40);
        assertEquals(15, flag.getProgress());
        assertEquals(3, flag.getProgressArrows());
    }
}
