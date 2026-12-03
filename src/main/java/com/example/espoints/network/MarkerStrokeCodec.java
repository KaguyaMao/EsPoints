package com.example.espoints.network;

import com.example.espoints.tactical.TacticalMarker;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

final class MarkerStrokeCodec {
    private MarkerStrokeCodec() {}

    static void write(FriendlyByteBuf buffer, List<TacticalMarker.StrokePoint> points) {
        if (points.size() < 2 || points.size() > TacticalMarker.MAX_STROKE_POINTS)
            throw new IllegalArgumentException("Invalid freehand point count");
        buffer.writeVarInt(points.size());
        for (var point : points) {
            buffer.writeDouble(point.x());
            buffer.writeDouble(point.z());
        }
    }

    static List<TacticalMarker.StrokePoint> read(FriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        if (size < 2 || size > TacticalMarker.MAX_STROKE_POINTS)
            throw new IllegalArgumentException("Invalid freehand point count");
        var points = new ArrayList<TacticalMarker.StrokePoint>(size);
        for (int i=0; i<size; i++)
            points.add(new TacticalMarker.StrokePoint(PacketValidation.checkedCoordinate(buffer.readDouble(),"stroke x"),
                PacketValidation.checkedCoordinate(buffer.readDouble(),"stroke z")));
        return List.copyOf(points);
    }
}
