package com.example.espoints.network;

import com.example.espoints.capturepoint.CapturePointManager;
import com.example.espoints.tile.TacticalMapTileService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.esradial.es.net.CodecBounds;

import java.util.function.Supplier;

/**
 * 客户端战术地图可见性订阅。
 *
 * <p>客户端在地图持续渲染时发送低频心跳。服务端严格校验归一化视口与分辨率上限，
 * 并在主线程更新订阅状态，防范视口放大攻击与 Netty IO 线程竞态。</p>
 */
public final class TacticalMapSubscriptionMessage {
    public static final int MAX_SCREEN_DIMENSION = 4096;

    private final boolean active;
    private final double minX;
    private final double minY;
    private final double maxX;
    private final double maxY;
    private final int screenWidth;
    private final int screenHeight;

    public TacticalMapSubscriptionMessage(boolean active) {
        this(active, 0.0D, 0.0D, 1.0D, 1.0D, 256, 256);
    }

    public TacticalMapSubscriptionMessage(boolean active,
                                          double minX, double minY,
                                          double maxX, double maxY,
                                          int screenWidth, int screenHeight) {
        this.active = active;
        double sx1 = clampNormalized(minX, 0.0D);
        double sy1 = clampNormalized(minY, 0.0D);
        double sx2 = clampNormalized(maxX, 1.0D);
        double sy2 = clampNormalized(maxY, 1.0D);
        this.minX = Math.min(sx1, sx2);
        this.minY = Math.min(sy1, sy2);
        this.maxX = Math.max(sx1, sx2);
        this.maxY = Math.max(sy1, sy2);
        this.screenWidth = Math.max(1, Math.min(MAX_SCREEN_DIMENSION, screenWidth));
        this.screenHeight = Math.max(1, Math.min(MAX_SCREEN_DIMENSION, screenHeight));
    }

    public double minX() { return minX; }
    public double minY() { return minY; }
    public double maxX() { return maxX; }
    public double maxY() { return maxY; }
    public int screenWidth() { return screenWidth; }
    public int screenHeight() { return screenHeight; }

    private static double clampNormalized(double value, double fallback) {
        if (!Double.isFinite(value)) {
            return fallback;
        }
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    public static void encode(TacticalMapSubscriptionMessage message, FriendlyByteBuf buffer) {
        buffer.writeBoolean(message.active);
        if (!message.active) {
            return;
        }
        buffer.writeDouble(message.minX);
        buffer.writeDouble(message.minY);
        buffer.writeDouble(message.maxX);
        buffer.writeDouble(message.maxY);
        buffer.writeVarInt(Math.max(1, Math.min(MAX_SCREEN_DIMENSION, message.screenWidth)));
        buffer.writeVarInt(Math.max(1, Math.min(MAX_SCREEN_DIMENSION, message.screenHeight)));
    }

    public static TacticalMapSubscriptionMessage decode(FriendlyByteBuf buffer) {
        boolean active = buffer.readBoolean();
        if (!active) {
            return new TacticalMapSubscriptionMessage(false);
        }
        double minX = CodecBounds.requireFiniteRange(buffer.readDouble(), -1.0D, 2.0D, "viewport.minX");
        double minY = CodecBounds.requireFiniteRange(buffer.readDouble(), -1.0D, 2.0D, "viewport.minY");
        double maxX = CodecBounds.requireFiniteRange(buffer.readDouble(), -1.0D, 2.0D, "viewport.maxX");
        double maxY = CodecBounds.requireFiniteRange(buffer.readDouble(), -1.0D, 2.0D, "viewport.maxY");
        int w = CodecBounds.requireViewportSize(buffer.readVarInt(), "viewport.width");
        int h = CodecBounds.requireViewportSize(buffer.readVarInt(), "viewport.height");
        if (w > MAX_SCREEN_DIMENSION || h > MAX_SCREEN_DIMENSION) {
            throw new IllegalArgumentException("viewport 分辨率超限: " + w + "x" + h);
        }
        return new TacticalMapSubscriptionMessage(true, minX, minY, maxX, maxY, w, h);
    }

    public static void handle(TacticalMapSubscriptionMessage message,
                              Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer sender = context.getSender();
        context.enqueueWork(() -> {
            if (sender != null && RequestRateLimiter.allow(
                    sender.getUUID(), "map_subscription",
                    System.currentTimeMillis(), 250L)) {
                CapturePointManager.getInstance().setTacticalMapSubscription(sender, message.active);
                if (message.active) {
                    SyncTacticalMapBackgroundMessage.sendDescriptorOnly(sender);
                    TacticalMapTileService.get().updatePlayerViewport(
                        sender.getUUID(),
                        message.minX, message.minY, message.maxX, message.maxY,
                        message.screenWidth, message.screenHeight);
                    TacticalMapTileService.get().enqueueViewport(sender.getUUID());
                } else {
                    TacticalMapTileService.get().removePlayer(sender.getUUID());
                }
            }
        });
        context.setPacketHandled(true);
    }
}
