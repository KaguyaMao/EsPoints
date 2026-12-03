package com.example.espoints.tile;

/**
 * Chooses texture sampling from LOD role and actual screen/source scale.
 *
 * Map enlargement always keeps source pixels sharp, including the preview LOD.</p>
 */
public final class TacticalMapTextureFilterPolicy {
    private TacticalMapTextureFilterPolicy() {
    }

    public static boolean useLinearFiltering(int level, int maximumLevel) {
        if (level < 0 || maximumLevel < 0 || level > maximumLevel) {
            throw new IllegalArgumentException("Invalid tactical map LOD");
        }
        return false;
    }

    public static boolean useLinearFiltering(
            int level, int maximumLevel, double scaleX, double scaleY) {
        useLinearFiltering(level, maximumLevel);
        if (!Double.isFinite(scaleX) || !Double.isFinite(scaleY)
            || scaleX <= 0.0D || scaleY <= 0.0D) {
            throw new IllegalArgumentException("Invalid tactical map texture scale");
        }
        return false;
    }
}
