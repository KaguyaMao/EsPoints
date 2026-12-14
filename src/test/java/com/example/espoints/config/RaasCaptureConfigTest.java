package com.example.espoints.config;

import com.example.espoints.capturepoint.RaasCaptureRewards;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RaasCaptureConfigTest {
    @Test
    void rewardsFollowAttackStandardAndEachExplicitValueOverridesOnlyItsOwnKind() {
        var root = new JsonObject();
        assertEquals(new RaasCaptureRewards(100, 200), TeamfightJsonConfig.parseCaptureRewards(root));
        root.addProperty("captureReinforcement", 75);
        assertEquals(new RaasCaptureRewards(37, 75), TeamfightJsonConfig.parseCaptureRewards(root));
        root.addProperty("attackCaptureReinforcement", 30);
        assertEquals(new RaasCaptureRewards(15, 30), TeamfightJsonConfig.parseCaptureRewards(root));
        root.addProperty("neutralCaptureReinforcement", 0);
        assertEquals(new RaasCaptureRewards(0, 30), TeamfightJsonConfig.parseCaptureRewards(root));
        root.addProperty("enemyCaptureReinforcement", 120);
        assertEquals(new RaasCaptureRewards(0, 120), TeamfightJsonConfig.parseCaptureRewards(root));
        root.addProperty("neutralCaptureReinforcement", -1);
        assertThrows(JsonParseException.class, () -> TeamfightJsonConfig.parseCaptureRewards(root));
        root.addProperty("neutralCaptureReinforcement", 0.5);
        assertThrows(JsonParseException.class, () -> TeamfightJsonConfig.parseCaptureRewards(root));
    }
}
