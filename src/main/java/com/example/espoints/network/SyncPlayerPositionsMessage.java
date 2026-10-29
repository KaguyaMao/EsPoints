package com.example.espoints.network;

import com.example.espoints.client.ClientPlayerIdentityState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Compact 0.5-second position frame keyed by session-local unsigned shorts. */
public final class SyncPlayerPositionsMessage {
    public static final int MAX_PLAYERS = 256;
    private static final double FIXED_POINT_SCALE = 8.0D;

    private final long session;
    private final Map<Integer, PlayerPosition> positions;

    public SyncPlayerPositionsMessage(long session, Map<Integer, PlayerPosition> positions) {
        if (session <= 0L || positions == null || positions.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException("Invalid tactical position frame");
        }
        this.session = session;
        this.positions = Map.copyOf(positions);
    }

    public long session() {
        return session;
    }

    public Map<Integer, PlayerPosition> positions() {
        return positions;
    }

    public static final class PlayerPosition {
        public static final int NO_SQUAD = -1;
        private final double x;
        private final double y;
        private final double z;
        private final String name;
        private final String teamName;
        private final float yaw;
        private final int squadId;
        private final boolean squadLeader;
        private final boolean commander;
        /** 是否处于倒地待救援状态（服务端按实体表现判定；医疗兵地图据此换图标）。 */
        private final boolean downed;
        /** 小队显示序号（1、2、3…；-1 表示无）。 */
        private final int squadDisplayId;
        /** 火力组序号：A/B/C → 0/1/2（-1 表示未分配）。 */
        private final int fireteam;
        /** 职业图标短名（对应 assets/espetro/textures/gui/roles/&lt;slug&gt;.png），空串表示无。 */
        private final String classIcon;
        /** 职业 ID，空串表示无。 */
        private final String classId;

        public PlayerPosition(double x, double y, double z, String name, String teamName,
                              float yaw, int squadId, boolean squadLeader, boolean commander) {
            this(x, y, z, name, teamName, yaw, squadId, squadLeader, commander, false);
        }

        public PlayerPosition(double x, double y, double z, String name, String teamName,
                              float yaw, int squadId, boolean squadLeader, boolean commander,
                              boolean downed) {
            this(x, y, z, name, teamName, yaw, squadId, squadLeader, commander, downed,
                NO_SQUAD, -1, "", "");
        }

        public PlayerPosition(double x, double y, double z, String name, String teamName,
                              float yaw, int squadId, boolean squadLeader, boolean commander,
                              boolean downed, int squadDisplayId, int fireteam,
                              String classIcon, String classId) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.name = name == null ? "" : name;
            this.teamName = teamName == null ? "" : teamName;
            this.yaw = yaw;
            this.squadId = squadId;
            this.squadLeader = squadLeader;
            this.commander = commander;
            this.downed = downed;
            this.squadDisplayId = squadDisplayId;
            this.fireteam = fireteam;
            this.classIcon = classIcon == null ? "" : classIcon;
            this.classId = classId == null ? "" : classId;
        }

        public static PlayerPosition positionOnly(double x, double y, double z, float yaw) {
            return new PlayerPosition(x, y, z, "", "", yaw, NO_SQUAD, false, false, false);
        }

        public static PlayerPosition positionOnly(double x, double y, double z, float yaw,
                                                  boolean downed) {
            return new PlayerPosition(x, y, z, "", "", yaw, NO_SQUAD, false, false, downed);
        }

        public double getX() { return x; }
        public double getY() { return y; }
        public double getZ() { return z; }
        public String getName() { return name; }
        public String getTeamName() { return teamName; }
        public float getYaw() { return yaw; }
        public int getSquadId() { return squadId; }
        public boolean isSquadLeader() { return squadLeader; }
        public boolean isCommander() { return commander; }
        public boolean isDowned() { return downed; }
        public int getSquadDisplayId() { return squadDisplayId; }
        public int getFireteam() { return fireteam; }
        public String getClassIcon() { return classIcon; }
        public String getClassId() { return classId; }

        /** 复制坐标/朝向等位置字段，但换成身份表里的名字/队伍/班组信息（倒地标记原样保留）。 */
        public PlayerPosition withIdentity(String identityName, String identityTeam,
                                           int identitySquadId, boolean identitySquadLeader,
                                           boolean identityCommander) {
            return withIdentity(identityName, identityTeam, identitySquadId,
                identitySquadLeader, identityCommander, NO_SQUAD, -1, "", "");
        }

        public PlayerPosition withIdentity(String identityName, String identityTeam,
                                           int identitySquadId, boolean identitySquadLeader,
                                           boolean identityCommander, int identitySquadDisplayId,
                                           int identityFireteam, String identityClassIcon,
                                           String identityClassId) {
            return new PlayerPosition(x, y, z, identityName, identityTeam, yaw,
                identitySquadId, identitySquadLeader, identityCommander, downed,
                identitySquadDisplayId, identityFireteam, identityClassIcon, identityClassId);
        }
    }

    public static void encode(SyncPlayerPositionsMessage message, FriendlyByteBuf buf) {
        buf.writeVarLong(message.session);
        buf.writeVarInt(message.positions.size());
        for (Map.Entry<Integer, PlayerPosition> entry : message.positions.entrySet()) {
            int shortId = entry.getKey();
            if (shortId <= 0 || shortId > 0xffff) {
                throw new IllegalArgumentException("Invalid tactical player id: " + shortId);
            }
            PlayerPosition position = entry.getValue();
            buf.writeShort(shortId);
            buf.writeInt(toFixed(position.x));
            buf.writeInt(toFixed(position.z));
            buf.writeByte(toPackedYaw(position.yaw));
            buf.writeBoolean(position.downed);
        }
    }

    public static SyncPlayerPositionsMessage decode(FriendlyByteBuf buf) {
        long session = buf.readVarLong();
        if (session <= 0L) {
            throw new IllegalArgumentException("Invalid tactical position session");
        }
        int size = PacketValidation.checkedCount(
            buf.readVarInt(), MAX_PLAYERS, "player position");
        Map<Integer, PlayerPosition> positions = new HashMap<>(size);
        for (int index = 0; index < size; index++) {
            int shortId = buf.readUnsignedShort();
            if (shortId == 0 || positions.containsKey(shortId)) {
                throw new IllegalArgumentException("Invalid/duplicate tactical player id: " + shortId);
            }
            double x = fromFixed(buf.readInt());
            double z = fromFixed(buf.readInt());
            float yaw = fromPackedYaw(buf.readUnsignedByte());
            boolean downed = buf.readBoolean();
            positions.put(shortId, PlayerPosition.positionOnly(x, 0.0D, z, yaw, downed));
        }
        return new SyncPlayerPositionsMessage(session, positions);
    }

    public static void handle(SyncPlayerPositionsMessage message,
                              Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (!context.getDirection().getReceptionSide().isClient()) {
                return;
            }
            Map<UUID, PlayerPosition> resolved =
                ClientPlayerIdentityState.get().resolve(message.session, message.positions);
            if (resolved != null) {
                com.example.espoints.hud.TacticalMapHUD.getInstance()
                    .syncPlayerPositionsFromServer(resolved);
            }
        });
        context.setPacketHandled(true);
    }

    public static void sendToPlayers(
            java.util.Collection<? extends ServerPlayer> players,
            long session,
            Map<Integer, PlayerPosition> positions) {
        if (players == null || players.isEmpty()) {
            return;
        }
        SyncPlayerPositionsMessage message =
            new SyncPlayerPositionsMessage(session, positions);
        for (ServerPlayer player : players) {
            NetworkHandler.INSTANCE.send(
                PacketDistributor.PLAYER.with(() -> player), message);
        }
    }

    public static int toFixed(double coordinate) {
        if (!Double.isFinite(coordinate)
            || coordinate < Integer.MIN_VALUE / FIXED_POINT_SCALE
            || coordinate > Integer.MAX_VALUE / FIXED_POINT_SCALE) {
            throw new IllegalArgumentException("Invalid tactical coordinate: " + coordinate);
        }
        return (int) Math.round(coordinate * FIXED_POINT_SCALE);
    }

    public static double fromFixed(int fixed) {
        return fixed / FIXED_POINT_SCALE;
    }

    public static int toPackedYaw(float yaw) {
        return Mth.floor(Mth.wrapDegrees(yaw) * 256.0F / 360.0F) & 0xff;
    }

    public static float fromPackedYaw(int packed) {
        return Mth.wrapDegrees((packed & 0xff) * 360.0F / 256.0F);
    }
}
