package com.example.espoints.capturepoint;

/** Stages are contiguous; a team's discovery boundary only advances during a round. */
final class RaasDiscovery {
    private int stages;
    private int attackLimit;
    private int defendLimit;

    void reset(int stageCount) {
        stages = stageCount;
        attackLimit = 1;
        defendLimit = stages;
    }

    void observe(int attackFront, int defendFront) {
        attackLimit = Math.max(attackLimit, attackFront);
        defendLimit = Math.min(defendLimit, defendFront);
    }

    boolean visible(String team, int stage) {
        if (stage < 1 || stage > stages) return false;
        return ("ATTACK".equals(team) && stage <= attackLimit)
            || ("DEFEND".equals(team) && stage >= defendLimit);
    }

    boolean bothKnowAllStages() {
        return stages > 0 && attackLimit >= stages && defendLimit <= 1;
    }
}
