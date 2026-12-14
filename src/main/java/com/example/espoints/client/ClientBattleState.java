package com.example.espoints.client;

import com.example.espoints.capturepoint.CapturePoint;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Client-only logical state. It deliberately never consults whether the JVM
 * also hosts an integrated server, so singleplayer and dedicated clients use
 * identical packet-driven behavior.
 */
public final class ClientBattleState {
    private static final ClientBattleState INSTANCE = new ClientBattleState();

    private final Map<String, CapturePoint> capturePoints = new LinkedHashMap<>();
    private boolean operationModeRunning;
    private int currentBatch = 1;
    private int totalBatches;
    private String endBehavior = "terminate";
    private Map<String, String> teamRoles = Map.of();
    private Map<String, Integer> reinforcements = Map.of();
    private Map<String, Integer> initialReinforcements = Map.of();

    private ClientBattleState() {
    }

    public static ClientBattleState get() {
        return INSTANCE;
    }

    public synchronized List<CapturePoint> replaceCapturePoints(
            List<CapturePoint.SerializableCapturePoint> snapshots) {
        Map<String, CapturePoint> next = new LinkedHashMap<>();
        for (CapturePoint.SerializableCapturePoint snapshot : snapshots) {
            CapturePoint point = capturePoints.get(snapshot.name);
            if (point == null
                || point.getBatch() != snapshot.batch
                || !point.getPos1().equals(snapshot.pos1)
                || !point.getPos2().equals(snapshot.pos2)) {
                point = new CapturePoint(
                    snapshot.name, snapshot.pos1, snapshot.pos2, snapshot.batch);
            }
            point.restoreFromSerializable(snapshot);
            next.put(snapshot.name, point);
        }
        capturePoints.clear();
        capturePoints.putAll(next);
        return orderedPoints();
    }

    public synchronized List<CapturePoint> points() {
        return orderedPoints();
    }

    public synchronized CapturePoint point(String name) {
        return capturePoints.get(name);
    }

    public synchronized CapturePoint pointContaining(Player player) {
        if (player == null) {
            return null;
        }
        BlockPos pos = player.blockPosition();
        boolean raas = com.example.espoints.api.ESPointsAPI.isRaasFrontline();
        for (CapturePoint point : capturePoints.values()) {
            if (!point.isPositionInside(pos)) {
                continue;
            }
            if (isPointHudVisible(operationModeRunning, currentBatch, point.getBatch(), raas,
                    point.getProgress(), point.getState() != com.example.espoints.capturepoint.CaptureState.CAPTURED)) {
                return point;
            }
        }
        return null;
    }

    /**
     * 判定玩家站立据点是否应显示右上角占点 HUD（纯逻辑，供单元测试验证）。
     *
     * <p>修复 RAAS 2+ 阶段时双方前线批次不等于 {@code currentBatch} 导致 HUD 消失的问题：
     * RAAS 下服务端已按阵营迷雾过滤，客户端收到的点均允许显示；AAS 下允许当前及已推进批次，
     * 或任何处于争夺/非满进度状态的据点。</p>
     */
    public static boolean isPointHudVisible(boolean operationRunning, int currentBatch,
                                            int pointBatch, boolean raasMode,
                                            int progress, boolean notFullyCaptured) {
        if (!operationRunning || raasMode) {
            return true;
        }
        if (pointBatch <= currentBatch) {
            return true;
        }
        return notFullyCaptured || (progress > 0 && progress < 100);
    }

    public synchronized void applyOperation(
            boolean running,
            int batch,
            int batches,
            String behavior,
            Map<String, String> roles,
            Map<String, Integer> current,
            Map<String, Integer> initial) {
        operationModeRunning = running;
        currentBatch = Math.max(1, batch);
        totalBatches = Math.max(0, batches);
        endBehavior = behavior == null ? "terminate" : behavior;
        teamRoles = Map.copyOf(roles);
        reinforcements = Map.copyOf(current);
        initialReinforcements = Map.copyOf(initial);
    }

    public synchronized String attackerTeam() {
        return teamForRole("attacker");
    }

    public synchronized String defenderTeam() {
        return teamForRole("defender");
    }

    public synchronized int reinforcements(String team) {
        return reinforcements.getOrDefault(team, 0);
    }

    public synchronized int initialReinforcements(String team) {
        return initialReinforcements.getOrDefault(team, 0);
    }

    public synchronized int currentBatch() {
        return currentBatch;
    }

    public synchronized int totalBatches() {
        return totalBatches;
    }

    public synchronized void clear() {
        capturePoints.clear();
        operationModeRunning = false;
        currentBatch = 1;
        totalBatches = 0;
        endBehavior = "terminate";
        teamRoles = Map.of();
        reinforcements = Map.of();
        initialReinforcements = Map.of();
    }

    private String teamForRole(String expectedRole) {
        return teamRoles.entrySet().stream()
            .filter(entry -> expectedRole.equals(
                entry.getValue() == null ? "" : entry.getValue().toLowerCase(Locale.ROOT)))
            .map(Map.Entry::getKey)
            .sorted()
            .findFirst()
            .orElse(null);
    }

    private List<CapturePoint> orderedPoints() {
        List<CapturePoint> result = new ArrayList<>(capturePoints.values());
        result.sort(Comparator.comparingInt(CapturePoint::getBatch)
            .thenComparing(CapturePoint::getName));
        return List.copyOf(result);
    }
}
