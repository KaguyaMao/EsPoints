package com.example.espoints.capturepoint;

/** Ticket values for the two kinds of RAAS capture, shared by both teams. */
public record RaasCaptureRewards(int neutral, int enemy) {
    public static RaasCaptureRewards fromAttackReward(int attackReward) {
        return new RaasCaptureRewards(attackReward / 2, attackReward);
    }
}
