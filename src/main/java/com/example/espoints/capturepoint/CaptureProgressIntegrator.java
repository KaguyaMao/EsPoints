package com.example.espoints.capturepoint;

/**
 * Integrates capture progress from elapsed game ticks.
 *
 * <p>The legacy rule advanced five percentage points every forty ticks. Keeping
 * the value as a double avoids making a shorter configured sampling interval
 * accelerate the game or lose fractional progress.</p>
 */
public final class CaptureProgressIntegrator {
    public static final double LEGACY_PROGRESS_PER_40_TICKS = 5.0D;
    private static final double PROGRESS_PER_TICK =
        LEGACY_PROGRESS_PER_40_TICKS / 40.0D;

    private CaptureProgressIntegrator() {
    }

    static int multiplier(int advantage) {
        return advantage == 0 ? 0 : Math.min(4, 1 + advantage / 4);
    }

    public static double advance(double current, int signedRate, int elapsedTicks) {
        if (!Double.isFinite(current)) {
            throw new IllegalArgumentException("Capture progress must be finite");
        }
        if (signedRate < -4 || signedRate > 4 || elapsedTicks < 0) {
            throw new IllegalArgumentException("Invalid capture integration input");
        }
        return clamp(current + signedRate * PROGRESS_PER_TICK * elapsedTicks);
    }

    public static int display(double preciseProgress) {
        return (int) Math.floor(clamp(preciseProgress) + 1.0E-9D);
    }

    public static double clamp(double progress) {
        return Math.max(0.0D, Math.min(100.0D, progress));
    }
}
