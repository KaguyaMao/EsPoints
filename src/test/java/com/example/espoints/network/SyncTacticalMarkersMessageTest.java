package com.example.espoints.network;

import com.example.espoints.tactical.TacticalMarker;
import com.example.espoints.tactical.TacticalMarkerManager;
import com.example.espoints.tactical.TacticalMarkerType;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import org.espetro.koth.MatchTeam;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SyncTacticalMarkersMessageTest {
    @Test
    void fullAllianceSnapshotKeepsEachMarkersFaction() {
        List<TacticalMarker> original = new ArrayList<>();
        UUID owner = UUID.randomUUID();
        for (MatchTeam team : List.of(MatchTeam.RED, MatchTeam.BLUE)) {
            for (int i = 0; i < TacticalMarkerManager.MAX_MARKERS_PER_TEAM; i++) {
                original.add(new TacticalMarker(UUID.randomUUID(), TacticalMarkerType.ATTACK_HERE,
                    i, 64, 0, team.id(), owner, "Player", System.currentTimeMillis(), -1, false));
            }
        }

        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            SyncTacticalMarkersMessage.encode(new SyncTacticalMarkersMessage(original), buffer);
            var decoded = SyncTacticalMarkersMessage.decode(buffer).markers();
            assertEquals(original.stream().map(TacticalMarker::id).toList(),
                decoded.stream().map(TacticalMarker::id).toList());
            assertEquals(original.stream().map(TacticalMarker::team).toList(),
                decoded.stream().map(TacticalMarker::team).toList());
            assertEquals(0, buffer.readableBytes());

            buffer.clear();
            buffer.writeVarInt(original.size() + 1);
            assertThrows(IllegalArgumentException.class, () -> SyncTacticalMarkersMessage.decode(buffer));
        } finally {
            buffer.release();
        }
    }
}
