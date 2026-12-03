package com.example.espoints.tactical;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 客户端标点缓存：地图 HUD 与 3D 世界渲染共用。 */
public final class ClientTacticalMarkerState {

    private static final java.util.Map<UUID,Long> FLASH = new java.util.HashMap<>();
    public static long flashAge(UUID id,long now) {
        Long when=FLASH.get(id);
        return when==null?Long.MAX_VALUE:now-when;
    }
    private static List<TacticalMarker> markers = List.of();

    private ClientTacticalMarkerState() {
    }

    public static void setMarkers(List<TacticalMarker> next) {
        markers = next == null ? List.of() : List.copyOf(next);
        FLASH.keySet().retainAll(markers.stream().map(TacticalMarker::id).collect(java.util.stream.Collectors.toSet()));
    }

    public static void applyDelta(boolean clear, List<UUID> removals,
                                  List<TacticalMarker> additions) {
        ArrayList<TacticalMarker> next = clear
            ? new ArrayList<>()
            : new ArrayList<>(markers);
        if (clear) {
            FLASH.clear();
        }
        if (removals != null && !removals.isEmpty()) {
            for (UUID id : removals) {
                next.removeIf(marker -> marker.id().equals(id));
                FLASH.remove(id);
            }
        }
        if (additions != null) {
            for (TacticalMarker marker : additions) {
                boolean known=next.removeIf(existing -> existing.id().equals(marker.id()));
                next.add(marker);
                if (!known && !marker.type().drawing()) FLASH.put(marker.id(), System.currentTimeMillis());
            }
        }
        markers = List.copyOf(next);
    }

    public static List<TacticalMarker> getMarkers() {
        return markers;
    }

    public static void clear() {
        markers = List.of();
        FLASH.clear();
    }
}
