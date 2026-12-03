package com.example.espoints.network;

import com.example.espoints.tactical.TacticalMarkerManager;
import com.example.espoints.tactical.TacticalMarkerType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 客户端放置请求。
 * 地图点击可传 y=玩家高度；世界 raycast 传真实 hit y。
 * 权限、阵营、范围均由服务端重新校验。
 */
public class PlaceTacticalMarkerMessage {
    private final int typeId;
    private final double x;
    private final double y;
    private final double z;
    private double endX, endZ;
    private int targetSquad;
    private java.util.List<com.example.espoints.tactical.TacticalMarker.StrokePoint> stroke = java.util.List.of();

    public PlaceTacticalMarkerMessage(java.util.List<com.example.espoints.tactical.TacticalMarker.StrokePoint> points) {
        this(TacticalMarkerType.FREEHAND, points.get(0).x(), points.get(0).z());
        this.stroke = java.util.List.copyOf(points);
    }

    public PlaceTacticalMarkerMessage(TacticalMarkerType type, double x, double z) {
        this(type.ordinal(), x, Double.NaN, z);
    }

    public PlaceTacticalMarkerMessage(TacticalMarkerType type, double x, double y, double z) {
        this(type.ordinal(), x, y, z);
    }

    public PlaceTacticalMarkerMessage(TacticalMarkerType type, double x, double z, double endX, double endZ, int target) {
        this(type,x,z);
        this.endX=endX; this.endZ=endZ; this.targetSquad=target;
    }

    private PlaceTacticalMarkerMessage(int typeId, double x, double y, double z) {
        this.typeId = typeId;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static void encode(PlaceTacticalMarkerMessage message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.typeId);
        buf.writeDouble(message.x);
        buf.writeDouble(message.y);
        buf.writeDouble(message.z);
        if (message.typeId == TacticalMarkerType.FREEHAND.ordinal()) {
            MarkerStrokeCodec.write(buf, message.stroke);
        } else if (TacticalMarkerType.fromNetworkId(message.typeId).drawing()) {
            buf.writeDouble(message.endX); buf.writeDouble(message.endZ); buf.writeVarInt(message.targetSquad);
        }
    }

    public static PlaceTacticalMarkerMessage decode(FriendlyByteBuf buf) {
        int typeId = buf.readVarInt();
        double x = PacketValidation.checkedCoordinate(buf.readDouble(), "x");
        double y = PacketValidation.checkedOptionalY(buf.readDouble());
        double z = PacketValidation.checkedCoordinate(buf.readDouble(), "z");
        if (TacticalMarkerType.fromNetworkId(typeId) == null) {
            throw new IllegalArgumentException("Invalid tactical marker type");
        }
        var type = TacticalMarkerType.fromNetworkId(typeId);
        if (type == TacticalMarkerType.FREEHAND) return new PlaceTacticalMarkerMessage(MarkerStrokeCodec.read(buf));
        return type.drawing() ? new PlaceTacticalMarkerMessage(type,x,z,
            PacketValidation.checkedCoordinate(buf.readDouble(),"end x"), PacketValidation.checkedCoordinate(buf.readDouble(),"end z"),
            buf.readVarInt()) : new PlaceTacticalMarkerMessage(typeId, x, y, z);
    }

    public static void handle(PlaceTacticalMarkerMessage message,
                              Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer sender = context.getSender();
        context.enqueueWork(() -> {
            if (sender == null) {
                return;
            }
            TacticalMarkerType type = TacticalMarkerType.fromNetworkId(message.typeId);
            if (type == TacticalMarkerType.FREEHAND) {
                TacticalMarkerManager.drawFreehand(sender,message.stroke);
            } else if (type.drawing()) {
                TacticalMarkerManager.draw(sender,type,message.x,message.z,message.endX,message.endZ,message.targetSquad);
            } else if (Double.isNaN(message.y)) {
                TacticalMarkerManager.place(sender, type, message.x, message.z);
            } else {
                TacticalMarkerManager.placeFromView(
                    sender, type, message.x, message.y, message.z);
            }
        });
        context.setPacketHandled(true);
    }
}
