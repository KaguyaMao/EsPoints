package com.example.espoints.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PointsPresetLoaderTest {

    @Test
    void selectsOnlyMatchingModeAndIsSeedStable(@TempDir Path mapRoot) throws Exception {
        Path esConfig = mapRoot.resolve("EsConfig");
        Path points = mapRoot.resolve("Points");
        Files.createDirectories(esConfig);
        Files.createDirectories(points);
        Files.writeString(esConfig.resolve("game.json"), """
            {"game":{"objectiveMode":"RAAS"}}
            """, StandardCharsets.UTF_8);
        Files.writeString(points.resolve("only_aas.json"), """
            {"modes":["AAS"],"plannedPoints":[{"name":"A","batch":1,"pos1":[0,0,0],"pos2":[1,1,1]}]}
            """, StandardCharsets.UTF_8);
        Files.writeString(points.resolve("raas_a.json"), """
            {"modes":["RAAS"],"ticketBleedPerSecond":3,"plannedPoints":[{"name":"A","batch":1,"pos1":[0,0,0],"pos2":[1,1,1]}]}
            """, StandardCharsets.UTF_8);
        Files.writeString(points.resolve("raas_b.json"), """
            {"modes":["RAAS","AAS"],"ticketBleedPerSecond":7,"plannedPoints":[{"name":"A","batch":1,"pos1":[0,0,0],"pos2":[1,1,1]}]}
            """, StandardCharsets.UTF_8);

        assertEquals("RAAS", PointsPresetLoader.readConfiguredMode(esConfig));

        PointsPresetLoader.Selection first =
            PointsPresetLoader.select(esConfig, "RAAS", 42L);
        PointsPresetLoader.Selection again =
            PointsPresetLoader.select(esConfig, "RAAS", 42L);
        assertEquals(first.sourceName(), again.sourceName());
        assertTrue(first.sourceName().startsWith("raas_"));
        var sources = new java.util.HashSet<String>();
        var seeds = new java.util.Random(17);
        for (int i = 0; i < 32; i++) {
            sources.add(PointsPresetLoader.select(esConfig, "RAAS", seeds.nextLong()).sourceName());
        }
        assertEquals(java.util.Set.of("raas_a.json", "raas_b.json"), sources);
        assertTrue(first.json().contains("\"objectiveMode\":\"RAAS\""));
    }

    @Test
    void loadedFixedPresetUsesVotedModeAndRejectsMissingStage(@TempDir Path root) throws Exception {
        Path config = Files.createDirectories(root.resolve("EsConfig"));
        Path pool = Files.createDirectories(root.resolve("Points"));
        String fixed = """
            {"modes":["RAAS","AAS"],"raasFrontline":true,
             "plannedPoints":[{"name":"A","batch":1,"pos1":[0,0,0],"pos2":[4,4,4]},
                              {"name":"B","batch":2,"pos1":[8,0,0],"pos2":[12,4,4]}]}
            """;
        Files.writeString(pool.resolve("shared.json"), fixed);
        var manager = com.example.espoints.capturepoint.CapturePointManager.getInstance();
        try {
            for (String mode : java.util.List.of("RAAS", "AAS")) {
                var preset = PointsPresetLoader.select(config, mode, 17);
                var loaded = TeamfightJsonConfig.loadFrozenSnapshot("arena", preset.json(), 17);
                assertTrue(loaded.isSuccess(), loaded::getMessage);
                assertEquals(mode.equals("RAAS"), manager.isRaasFrontline());
                assertEquals(2, loaded.getTotalBatches());
            }
            var gap = TeamfightJsonConfig.loadFrozenSnapshot("arena", fixed.replace("\"batch\":2", "\"batch\":3"), 17);
            org.junit.jupiter.api.Assertions.assertFalse(gap.isSuccess());
        } finally {
            manager.clearPlannedCapturePoints();
            TeamfightJsonConfig.clearFrozenSnapshot();
        }
    }

    @Test
    void fallsBackToLegacyCapturePoints(@TempDir Path mapRoot) throws Exception {
        Path esConfig = mapRoot.resolve("EsConfig");
        Files.createDirectories(esConfig);
        Files.writeString(esConfig.resolve("CapturePoints.json"), """
            {"objectiveMode":"AAS","plannedPoints":[{"name":"A","batch":1,"pos1":[0,0,0],"pos2":[1,1,1]}]}
            """, StandardCharsets.UTF_8);

        PointsPresetLoader.Selection selection =
            PointsPresetLoader.select(esConfig, "AAS", 1L);
        assertEquals("CapturePoints.json", selection.sourceName());
    }

    @Test
    void selectsSeedPresetAndHonorsExplicitPresetAndLane(@TempDir Path mapRoot) throws Exception {
        Path esConfig = Files.createDirectories(mapRoot.resolve("EsConfig"));
        Path points = Files.createDirectories(mapRoot.resolve("Points"));
        Files.writeString(points.resolve("seed_skirmish.json"), """
            {
              "modes": ["SEED"],
              "spawnPoints": {
                "ATTACK": {"x": 20, "y": 64, "z": 0},
                "DEFEND": {"x": -20, "y": 64, "z": 0}
              },
              "raas": {
                "points": [
                  {"id":"mid","pos1":[0,60,0],"pos2":[8,70,8]},
                  {"id":"side","pos1":[16,60,0],"pos2":[24,70,8]}
                ],
                "lanes": [
                  {"id":"lane_a","stages":[["mid"]]},
                  {"id":"lane_b","stages":[["side"]]}
                ]
              }
            }
            """, StandardCharsets.UTF_8);
        Files.writeString(points.resolve("raas_other.json"), """
            {
              "modes": ["RAAS"],
              "plannedPoints": [{"name":"A","batch":1,"pos1":[0,0,0],"pos2":[4,4,4]}]
            }
            """, StandardCharsets.UTF_8);

        // SEED 池内选择仅命中 SEED 预设
        var auto = PointsPresetLoader.select(esConfig, "SEED", 99L);
        assertEquals("SEED", auto.mode());
        assertEquals("seed_skirmish.json", auto.sourceName());

        // 显式指定预设名（含/不含 .json）与指定路线
        var explicit = PointsPresetLoader.select(esConfig, "SEED", "seed_skirmish", 1L);
        assertEquals("SEED", explicit.mode());
        assertEquals("seed_skirmish.json", explicit.sourceName());

        var manager = com.example.espoints.capturepoint.CapturePointManager.getInstance();
        try {
            var loaded = TeamfightJsonConfig.loadFrozenSnapshot("arena", explicit.json(), 1L, "lane_b");
            assertTrue(loaded.isSuccess(), loaded::getMessage);
            assertTrue(manager.isRaasFrontline());
            assertEquals("lane_b", TeamfightJsonConfig.getLastSelectedLaneId());
            assertEquals(1, loaded.getPlannedPointCount());
        } finally {
            manager.clearPlannedCapturePoints();
            TeamfightJsonConfig.clearFrozenSnapshot();
        }

        // 拒绝路径穿越
        org.junit.jupiter.api.Assertions.assertThrows(java.io.IOException.class,
            () -> PointsPresetLoader.select(esConfig, "SEED", "../evil.json", 1L));
    }
}
