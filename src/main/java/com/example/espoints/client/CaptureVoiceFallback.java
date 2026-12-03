package com.example.espoints.client;

import com.example.espoints.capturepoint.CapturePoint;
import com.example.espoints.capturepoint.CaptureState;
import com.example.espoints.util.EspetroTeamBridge;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Method;
import java.util.List;

public final class CaptureVoiceFallback {
    private CaptureVoiceFallback() {}

    public static void observe(ClientBattleState state, List<CapturePoint.SerializableCapturePoint> snapshots) {
        var player = Minecraft.getInstance().player;
        if (player == null || Bridge.QUEUE == null) return;
        String team = EspetroTeamBridge.getPlayerTeam(player);
        if (team == null) return;

        for (var snapshot : snapshots) {
            CapturePoint old = state.point(snapshot.name);
            if (old == null || old.getBatch() != snapshot.batch
                    || !old.getPos1().equals(snapshot.pos1) || !old.getPos2().equals(snapshot.pos2)) {
                continue;
            }
            String previous = EspetroTeamBridge.canonicalizeTeamName(old.getOwnerTeam());
            String current = EspetroTeamBridge.canonicalizeTeamName(snapshot.ownerTeam());
            String cue = null;
            if (current != null && !current.equals(previous)) {
                cue = team.equals(current) ? "CAPTURED" : "LOST";
            } else if (previous != null && current == null) {
                cue = team.equals(previous) ? "LOSING_POINT" : "CAPTURING_POINT";
            } else if (old.getState() == CaptureState.NEUTRAL
                    && (snapshot.state == CaptureState.CAPTURING_FLAG
                        || snapshot.state == CaptureState.CAPTURING_CONTESTED)
                    && EspetroTeamBridge.isSameTeam(team, snapshot.captorName)) {
                cue = "CAPTURING_POINT";
            }
            if (cue != null) {
                try {
                    Bridge.QUEUE.invoke(null, cue);
                } catch (ReflectiveOperationException exception) {
                    com.example.espoints.util.ModLogger.warn("Unable to queue capture voice: " + exception);
                }
            }
        }
    }

    private static class Bridge {
        static final Method QUEUE = lookup();

        private static Method lookup() {
            try {
                return Class.forName("org.espetro.client.audio.ClientFormationAudioManager")
                    .getMethod("queueCaptureFallback", String.class);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return null;
            }
        }
    }
}
