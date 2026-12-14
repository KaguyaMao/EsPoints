package com.example.espoints.tile;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TileNearestSelectionTest {

    @Test
    void picksTileClosestToViewportCenterWithoutKdTree() {
        TacticalMapPyramidLayout layout = new TacticalMapPyramidLayout(2048, 2048);
        long session = 42L;
        TacticalMapTileKey topLeft = new TacticalMapTileKey(session, 0, 0, 0);
        TacticalMapTileKey topRight = new TacticalMapTileKey(session, 0, 3, 0);
        TacticalMapTileKey bottomRight = new TacticalMapTileKey(session, 0, 3, 3);
        List<TacticalMapTileKey> candidates = List.of(topLeft, topRight, bottomRight);

        assertEquals(topLeft, TacticalMapTileService.pickNearestTile(candidates, layout, 0.1, 0.1));
        assertEquals(topRight, TacticalMapTileService.pickNearestTile(candidates, layout, 0.9, 0.1));
        assertEquals(bottomRight, TacticalMapTileService.pickNearestTile(candidates, layout, 0.85, 0.9));
        assertNull(TacticalMapTileService.pickNearestTile(List.of(), layout, 0.5, 0.5));
    }
}
