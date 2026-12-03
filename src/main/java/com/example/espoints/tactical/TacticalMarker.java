package com.example.espoints.tactical;

import java.util.UUID;

/** 服务端生成、仅向同阵营同步的战术标点（含 3D 世界高度 y）。 */
public record TacticalMarker(
        UUID id,
        TacticalMarkerType type,
        double x,
        double y,
        double z,
        String team,
        UUID ownerId,
        String ownerName,
        long createdAtMillis,
        /** 放置者小队编号；无小队为 -1。 */
        int ownerSquadId,
        /** 放置时是否为指挥官。 */
        boolean ownerCommander, int slot, int displaySquad, double endX, double endZ, int targetSquad, java.util.List<StrokePoint> stroke
) {
    public static final int MAX_STROKE_POINTS = 256;
    public record StrokePoint(double x, double z) {}
    public TacticalMarker {
        stroke = java.util.List.copyOf(stroke);
        if (stroke.size() > MAX_STROKE_POINTS || (!stroke.isEmpty() && type != TacticalMarkerType.FREEHAND))
            throw new IllegalArgumentException("Invalid tactical marker stroke");
    }
    public TacticalMarker(UUID id, TacticalMarkerType type, double x, double y, double z, String team,
            UUID ownerId, String ownerName, long createdAtMillis, int squad, boolean commander,
            int slot, int displaySquad, double endX, double endZ, int targetSquad) {
        this(id,type,x,y,z,team,ownerId,ownerName,createdAtMillis,squad,commander,slot,displaySquad,
            endX,endZ,targetSquad,java.util.List.of());
    }
    public TacticalMarker(UUID id, TacticalMarkerType type, double x, double y, double z, String team,
            UUID ownerId, String ownerName, long createdAtMillis, int squad, boolean commander) {
        this(id,type,x,y,z,team,ownerId,ownerName,createdAtMillis,squad,commander,-1,squad,x,z,-1);
    }
    public int colorFor(int squad) {
        if (type == TacticalMarkerType.FREEHAND)
            return squad >= 0 && squad == ownerSquadId ? 0xFF70DE82 : 0xFF70B6FF;
        if (!type.squadOrder()) return type.getColor();
        if (squad != ownerSquadId) return 0xFF70B6FF;
        return switch(slot) { case 1 -> 0xFFC88AFF; case 2 -> 0xFF55DEEF; default -> 0xFF70DE82; };
    }
    public boolean linksTo(int squad, int fireteam) {
        return type.squadOrder() && squad >= 0 && squad == ownerSquadId && (slot == 0 || slot == fireteam);
    }
    public static final int NO_SQUAD = -1;

    /** 兼容旧构造：无 y / 小队信息。 */
    public TacticalMarker(UUID id, TacticalMarkerType type, double x, double z,
                          String team, UUID ownerId, String ownerName, long createdAtMillis) {
        this(id, type, x, 0.0D, z, team, ownerId, ownerName, createdAtMillis, NO_SQUAD, false, -1, -1, x, z, -1);
    }

    public TacticalMarker(UUID id, TacticalMarkerType type, double x, double z,
                          String team, UUID ownerId, String ownerName, long createdAtMillis,
                          int ownerSquadId, boolean ownerCommander) {
        this(id, type, x, 0.0D, z, team, ownerId, ownerName, createdAtMillis, ownerSquadId, ownerCommander, -1, ownerSquadId, x, z, -1);
    }
}
