package com.example.espoints.capturepoint;

import com.example.espoints.capturepoint.CapturePoint.ObjectiveMarker;

final class ObjectiveMapRules {
    private ObjectiveMapRules() {}

    static boolean canInteract(boolean owned, int stage, int front) {
        return owned || stage == front;
    }

    static ObjectiveMarker limitRaasBadge(ObjectiveMarker marker, java.util.Set<ObjectiveMarker> displayed) {
        if ((marker == ObjectiveMarker.ATTACK || marker == ObjectiveMarker.DEFEND) && !displayed.add(marker)) {
            return ObjectiveMarker.ACTIVE_UNMARKED;
        }
        return marker;
    }

    static ObjectiveMarker marker(boolean raas, boolean attacker, int stage, int currentBatch,
                                  int attackFront, int defendFront, boolean owned, boolean neutral) {
        if (!raas) {
            boolean securedByAttacker = !neutral && (attacker == owned);
            if (stage != currentBatch || securedByAttacker) return ObjectiveMarker.LOCKED;
            return attacker ? ObjectiveMarker.ATTACK : ObjectiveMarker.DEFEND;
        }
        int front = attacker ? attackFront : defendFront;
        int enemyFront = attacker ? defendFront : attackFront;
        if (owned && stage == enemyFront) return ObjectiveMarker.DEFEND;
        if (stage == front && !owned) {
            return neutral ? ObjectiveMarker.ACTIVE_UNMARKED : ObjectiveMarker.ATTACK;
        }
        return ObjectiveMarker.LOCKED;
    }
}
