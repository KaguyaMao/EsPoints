package com.example.espoints.hud;

import com.example.espoints.ESPointsMod;
import com.example.espoints.capturepoint.CapturePoint;
import com.example.espoints.client.ClientBattleState;
import com.example.espoints.client.ClientTacticalMapTileCache;
import com.example.espoints.client.ClientPlayerIdentityState;
import com.example.espoints.capturepoint.DisplayState;
import com.example.espoints.config.TacticalMapConfig;
import com.example.espoints.config.TacticalMapJsonConfig;
import com.example.espoints.network.SyncBastionsMessage;
import com.example.espoints.network.NetworkHandler;
import com.example.espoints.network.PlaceTacticalMarkerMessage;
import com.example.espoints.network.RemoveTacticalMarkerMessage;
import com.example.espoints.network.RequestTacticalMarkersMessage;
import com.example.espoints.network.SelectArtilleryBarrageTargetMessage;
import com.example.espoints.network.SelectArtillerySupportTargetMessage;
import com.example.espoints.network.TacticalMapSubscriptionMessage;
import com.example.espoints.tactical.MapIconResolver;
import com.example.espoints.tactical.TacticalMarker;
import com.example.espoints.tactical.TacticalMarkerType;
import com.example.espoints.tile.TacticalMapPyramidLayout;
import com.example.espoints.tile.TacticalMapLodPlanner;
import com.example.espoints.tile.TacticalMapLayerPicker;
import com.example.espoints.tile.TacticalMapTileScreenMath;
import com.example.espoints.tile.TacticalMapCircleMesh;
import com.example.espoints.tile.TacticalMapLabelLayout;
import com.example.espoints.tile.TacticalMapStaticProjection;
import com.example.espoints.tile.TacticalMapViewportQuantizer;
import com.example.espoints.util.EspetroTeamBridge;
import com.example.espoints.util.ModLogger;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 战术地图HUD类，通过V键打开，显示玩家周围更大范围的据点信息
 */
public class TacticalMapHUD implements IGuiOverlay {
    private static final double ZOOM_FACTOR = 1.25D;
    private static final int MAP_TITLE_HEIGHT = 20;
    private static final int EMBEDDED_MAP_TITLE_HEIGHT = 14;
    private static final float EMBEDDED_TEXT_SCALE = 0.68F;
    private static final ResourceLocation VANILLA_MAP_ICONS =
        ResourceLocation.withDefaultNamespace("textures/map/map_icons.png");
    private static final ResourceLocation SQUAD_HAB_ICON =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/squad/hab.png");
    private static final ResourceLocation SQUAD_RADIO_ICON =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/squad/radio.png");
    private static final ResourceLocation SQUAD_RALLY_ICON =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/squad/rally.png");
    private static final ResourceLocation MAP_SOLDIER =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/soldier.png");
    private static final ResourceLocation MAP_EN_SOLDIER =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/en_soldier.png");
    private static final ResourceLocation MAP_TANK =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/tank.png");
    private static final ResourceLocation MAP_HELI =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/heli.png");
    private static final ResourceLocation MAP_EN_HELI =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/en_heli.png");
    private static final ResourceLocation MAP_TRUCK =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/truck.png");
    private static final ResourceLocation MAP_IFV =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/map_ifv.png");
    private static final ResourceLocation MAP_FOB =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/fob.png");
    private static final ResourceLocation MAP_EN_FOB =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/en_fob.png");
    private static final ResourceLocation MAP_RADIO =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/radio.png");
    private static final ResourceLocation MAP_HAB =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/hab.png");
    private static final ResourceLocation MAP_HAB_ACTIVATED =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/hab_activated.png");
    private static final ResourceLocation MAP_MAINSPAWN =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/mainspawn.png");
    private static final ResourceLocation MAP_MARK_ATTACK =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/mark_attack.png");
    private static final ResourceLocation MAP_MARK_DEFEND =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/mark_defend.png");
    private static final ResourceLocation MAP_RALLY =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/rally.png");
    private static final ResourceLocation MAP_EN_RALLY =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/en_rally.png");
    private static final ResourceLocation MAP_ACP =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/acp.png");
    private static final ResourceLocation MAP_EN_ACP =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/en_acp.png");
    private static final ResourceLocation MAP_VEHICLE_SUPPLY =
        ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID, "textures/gui/map/vehicle_supply.png");
    private static final int COLOR_FRIENDLY_WHITE = 0xFFFFFFFF;
    private static final int COLOR_ENEMY_RED = 0xFFFF5555;
    /** 职业图标短名 → 纹理路径的解析缓存（缺失记为空，避免每帧查资源包）。 */
    private static final Map<String, Optional<ResourceLocation>> CLASS_ICON_CACHE =
        new ConcurrentHashMap<>();
    private static final int MAP_BACKGROUND_FALLBACK_COLOR = 0xAA1D211B;
    // 所有地图标志使用最大显示范围时的固定像素尺寸，不再随缩放变化。
    private static final int LOCAL_PLAYER_MARKER_SIZE = 7;
    private static final int TEAMMATE_MARKER_SIZE = 6;
    /** 医疗兵视角：倒地队友的地图图标（256×256 源图）与上方闪烁的求援图标。 */
    private static final ResourceLocation MAP_DOWNED_ICON = ResourceLocation.fromNamespaceAndPath(
        ESPointsMod.MOD_ID, "textures/gui/map/incap2_256_256.png");
    private static final ResourceLocation MAP_DOWNED_REQUEST = ResourceLocation.fromNamespaceAndPath(
        ESPointsMod.MOD_ID, "textures/gui/map/request_incap_2.png");
    /** 与地图载具图标同尺寸（8×8 像素）。 */
    private static final int DOWNED_MAP_ICON_SIZE = 8;
    private static final long DOWNED_MAP_BLINK_MS = 400L;
    private static final int CAPTURE_POINT_MARKER_SIZE = 3;
    private static final int BASTION_MARKER_SIZE = 12;
    private static final int VEHICLE_SUPPLY_STATION_MARKER_SIZE = 6;
    /** 固定武器图标尺寸（略大于补给站，低于兵站）。 */
    private static final int FIXED_WEAPON_MARKER_SIZE = 7;
    private static final int BASE_MARKER_SIZE = 7;
    // 与主基地/兵站同量级（blit 时 half = size/2，约 10–12 像素）。
    private static final int TACTICAL_MARKER_SIZE = 10;
    private static final int SAME_BATCH_ROUTE_COLOR = 0xCCFFD166;
    private static final int SELECTED_DEPLOYMENT_FRAME_SIZE = 15;
    private static final int SELECTED_DEPLOYMENT_FRAME_MAX_SIZE = 24;
    private static final long SELECTED_DEPLOYMENT_ANIMATION_MS = 180L;
    private static final double SELECTED_DEPLOYMENT_MATCH_DISTANCE_SQUARED = 8.0D * 8.0D;
    // 与服务端约 5tick(250ms) 同步对齐；略留缓冲避免早到终点后冻结。
    private static final long MIN_PLAYER_INTERPOLATION_MS = 50L;
    private static final long MAX_PLAYER_INTERPOLATION_MS = 500L;
    private static final long PLAYER_INTERPOLATION_BUFFER_MS = 50L;
    private static final long MAX_PLAYER_EXTRAPOLATION_MS = 250L;
    private static final double PLAYER_TELEPORT_DISTANCE_SQUARED = 256.0D * 256.0D;
    private static final long SUBSCRIPTION_HEARTBEAT_INTERVAL_MS = 4_000L;
    private double lastViewMinX;
    private double lastViewMinY = 0.0D;
    private double lastViewMaxX = 1.0D;
    private double lastViewMaxY = 1.0D;
    private int lastViewScreenWidth = 256;
    private int lastViewScreenHeight = 256;
    private static final int[] ROUTE_COLORS = {
            0xFFFF5555,
            0xFF55FF55,
            0xFF5599FF,
            0xFFFFFF55,
            0xFFFF55FF,
            0xFF55FFFF,
            0xFFFFAA55
    };
    
    private boolean isMapVisible = false; // 地图是否可见
    /** 小地图开关动画：0.2 秒，从屏幕左缘滑入 / 向左滑出。 */
    private static final long MAP_SLIDE_MS = 200L;
    private long mapSlideStartMs;
    private boolean mapSlideTargetVisible;
    private double visibleWorldSpan = -1.0D;
    /** 缩放目标跨度：visibleWorldSpan 每帧向它插值，做出丝滑的放大/缩小过渡。 */
    private double targetWorldSpan = -1.0D;
    /** 插值速度（每帧逼近目标的比例）。 */
    private static final double ZOOM_SMOOTHING = 0.25D;
    private List<CapturePoint> allPoints = List.of();
    private List<SyncBastionsMessage.BastionInfo> visibleBastions = List.of();
    private List<SyncBastionsMessage.BaseInfo> visibleBases = List.of();
    private List<SyncBastionsMessage.VehicleSupplyStationInfo> visibleVehicleSupplyStations = List.of();
    private List<SyncBastionsMessage.FixedWeaponInfo> visibleFixedWeapons = List.of();
    private List<TacticalMarker> visibleTacticalMarkers = List.of();
    private com.example.espoints.network.SyncFriendlyVehiclesMessage friendlyVehicleFrame;
    private long lastFriendlyVehicleFrame;
    public void syncFriendlyVehicles(com.example.espoints.network.SyncFriendlyVehiclesMessage message) {
        friendlyVehicleFrame = message; lastFriendlyVehicleFrame = System.currentTimeMillis();
    }
    private void renderFriendlyVehicles(GuiGraphics graphics, MapViewport viewport, String team) {
        var mc = Minecraft.getInstance();
        if (friendlyVehicleFrame == null || mc.level == null || mc.player == null
            || System.currentTimeMillis() - lastFriendlyVehicleFrame > 2500
            || !mc.level.dimension().location().toString().equals(friendlyVehicleFrame.dimension())
            || !EspetroTeamBridge.isSameTeam(team, friendlyVehicleFrame.team())) return;
        for (var vehicle : friendlyVehicleFrame.vehicles()) {
            if (!viewport.containsWorld(vehicle.x(), vehicle.z())) continue;
            double x = viewport.screenXd(vehicle.x()), y = viewport.screenYd(vehicle.z());
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(x, y, 0);
                graphics.pose().mulPose(Axis.ZP.rotationDegrees(vehicle.yaw() + 180));
                // 载具图标缩到原来的 1/4（12 → 3）
                blitMapIcon(graphics, 0, 0, 3,
                    com.example.espoints.tactical.FriendlyVehicleIcons.texture(vehicle.type(), vehicle.mapIcon()),
                    vehicle.loaded() ? COLOR_FRIENDLY_WHITE : 0x99FFFFFF);
            } finally { graphics.pose().popPose(); }
            if (markerHoverEnabled && Math.hypot(markerHoverMouseX - x, markerHoverMouseY - y) < 5) {
                String details = vehicle.name() + " · " + (vehicle.loaded()
                    ? vehicle.passengers() == 0 ? "无人乘坐" : "乘员 " + vehicle.passengers() : "最后已知位置");
                if (vehicle.squadId() >= 0) details += " · 小队 " + vehicle.squadId();
                graphics.drawString(mc.font, details, (int)x + 10, (int)y - 5, COLOR_FRIENDLY_WHITE, true);
            }
        }
    }
    
    // 存储从服务端同步的玩家位置
    private final Map<UUID, com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition> syncedPlayerPositions = new HashMap<>();
    private final Map<UUID, SmoothedPlayerMarker> smoothedPlayerMarkers = new HashMap<>();
    private final Map<UUID, Integer> cachedPlayerColors = new HashMap<>();
    private long cachedPlayerIdentityRevision = Long.MIN_VALUE;
    
    // 摄影机晃动相关变量
    private float prevYaw = 0.0f;
    private float prevPitch = 0.0f;
    private float smoothShakeX = 0.0f;
    private float smoothShakeY = 0.0f;
    private static final float SMOOTH_FACTOR = 0.1f; // 平滑因子，数值越小晃动越平滑
    private static final int SHAKE_INTENSITY = 3; // 晃动强度

    private boolean draggingMap = false;
    private double dragStartMouseX;
    private double dragStartMouseY;
    private double dragStartCenterX;
    private double dragStartCenterZ;
    private double draggedCenterX;
    private double draggedCenterZ;
    private boolean customMapCenter = false;

    private int lastEmbeddedMapLeft = Integer.MIN_VALUE;
    private int lastEmbeddedMapTop = Integer.MIN_VALUE;
    private int lastEmbeddedMapWidth;
    private int lastEmbeddedMapHeight;
    private Object lastEmbeddedMapScreen;
    private long lastEmbeddedMapRenderMs;
    /** 实际渲染内容矩形的纵横比（高/宽，已剔除顶部标题区），保证 scaleX==scaleZ 无变形。 */
    private double contentAspectK = -1.0D;
    private boolean compactEmbeddedRendering;
    private int lastRecenterButtonLeft = Integer.MIN_VALUE;
    private int lastRecenterButtonTop = Integer.MIN_VALUE;
    private int lastRecenterButtonWidth;
    private int lastRecenterButtonHeight;
    private MapViewport lastInteractiveViewport;
    private Object lastMarkerRequestScreen;
    private final com.example.espoints.client.TacticalMapMarkerWheel markerWheel = new com.example.espoints.client.TacticalMapMarkerWheel();
    private double pendingMarkerWorldX;
    private double pendingMarkerWorldZ;
    private boolean artillerySelectionMode;
    private boolean suppressMapDragUntilRelease;
    private HoveredMapMarker hoveredMapMarker;
    private double hoveredMapMarkerDistanceSquared = Double.MAX_VALUE;
    private double markerHoverMouseX;
    private double markerHoverMouseY;
    private boolean markerHoverEnabled;
    private boolean hasSelectedDeploymentPoint;
    private double selectedDeploymentX;
    private double selectedDeploymentZ;
    private long selectedDeploymentAnimationStartedAt;
    private long lastSubscriptionHeartbeatMs;
    private final TacticalMapLodPlanner mapLodPlanner = new TacticalMapLodPlanner();
    private final TacticalMapLabelLayout mapLabelLayout = new TacticalMapLabelLayout();
    private final TacticalMapStaticProjection staticProjection = new TacticalMapStaticProjection();
    private long staticMapRevision;
    private Object lastLabelFrameKey;
    private long lastLabelLayoutMs;
    
    public TacticalMapHUD() {
        // 注册事件监听器
        MinecraftForge.EVENT_BUS.register(this);
    }

    public void syncVisibleCapturePointsFromServer(List<CapturePoint> syncedPoints) {
        List<CapturePoint> next = List.copyOf(syncedPoints);
        if (!this.allPoints.equals(next)) {
            this.allPoints = next;
            staticMapRevision++;
        }
    }

    public void syncBastionsFromServer(List<SyncBastionsMessage.BastionInfo> bastions) {
        this.visibleBastions = List.copyOf(bastions);
        this.visibleBases = List.of();
        this.visibleVehicleSupplyStations = List.of();
        this.visibleFixedWeapons = List.of();
        staticMapRevision++;
    }

    public void syncBastionsFromServer(List<SyncBastionsMessage.BastionInfo> bastions,
                                       List<SyncBastionsMessage.BaseInfo> bases) {
        syncBastionsFromServer(bastions, bases, List.of());
    }

    public void syncBastionsFromServer(List<SyncBastionsMessage.BastionInfo> bastions,
                                       List<SyncBastionsMessage.BaseInfo> bases,
                                       List<SyncBastionsMessage.VehicleSupplyStationInfo> vehicleSupplyStations) {
        syncBastionsFromServer(bastions, bases, vehicleSupplyStations, List.of());
    }

    public void syncBastionsFromServer(List<SyncBastionsMessage.BastionInfo> bastions,
                                       List<SyncBastionsMessage.BaseInfo> bases,
                                       List<SyncBastionsMessage.VehicleSupplyStationInfo> vehicleSupplyStations,
                                       List<SyncBastionsMessage.FixedWeaponInfo> fixedWeapons) {
        this.visibleBastions = List.copyOf(bastions);
        this.visibleBases = List.copyOf(bases);
        this.visibleVehicleSupplyStations = vehicleSupplyStations == null
            ? List.of()
            : List.copyOf(vehicleSupplyStations);
        this.visibleFixedWeapons = fixedWeapons == null ? List.of() : List.copyOf(fixedWeapons);
        staticMapRevision++;
    }

    public void syncTacticalMarkersFromServer(List<TacticalMarker> markers) {
        this.visibleTacticalMarkers = markers == null ? List.of() : List.copyOf(markers);
        staticMapRevision++;
    }
    
    /**
     * 切换地图显示/隐藏状态
     */
    public void toggleMapVisibility() {
        isMapVisible = !isMapVisible;
        mapSlideStartMs = System.currentTimeMillis();
        mapSlideTargetVisible = isMapVisible;
        draggingMap = false;

        Minecraft mc = Minecraft.getInstance();
        if (isMapVisible) {
            TacticalMapJsonConfig config = TacticalMapJsonConfig.getInstance();
            resetVisibleSpan(config);
            customMapCenter = false;
            ensureTacticalMapSubscription();
        } else {
            ClientTacticalMapTileCache.get().suspendRequests();
            sendTacticalMapSubscription(false);
        }
    }
    
    /**
     * 切换地图显示模式
     */
    public void cycleDisplayMode() {
        // 地图现在只有一种显示形态，保留方法避免旧按键调用报错。
    }
    
    /**
     * 获取当前显示模式
     */
    public MapDisplayMode getDisplayMode() {
        return MapDisplayMode.TOGGLE_KEY;
    }
    
    /**
     * 获取地图是否可见（按键唤出模式下）
     */
    /** 立刻关闭 V 键小地图（J 菜单打开时由 Espetro 调用）。 */
    public void hideMinimap() {
        if (!isMapVisible) {
            return;
        }
        isMapVisible = false;
        mapSlideStartMs = System.currentTimeMillis();
        mapSlideTargetVisible = false;
    }

    public boolean isMapVisible() {
        return isMapVisible;
    }

    public void increaseRenderRange() {
        TacticalMapJsonConfig config = TacticalMapJsonConfig.getInstance();
        TacticalMapJsonConfig.TacticalMapBounds bounds = getCurrentBounds(config);
        ensureVisibleSpan(config, bounds);
        // 缩小（看全图）最多到「整图可见」跨度，不再受 bounds.size() 限制。
        targetWorldSpan = Math.min(wholeMapSpan(bounds), currentTargetSpan() * ZOOM_FACTOR);
        preserveCustomViewportCenter(bounds);
    }

    public void decreaseRenderRange() {
        TacticalMapJsonConfig config = TacticalMapJsonConfig.getInstance();
        TacticalMapJsonConfig.TacticalMapBounds bounds = getCurrentBounds(config);
        ensureVisibleSpan(config, bounds);
        targetWorldSpan = Math.max(config.getMinimumRange(bounds), currentTargetSpan() / ZOOM_FACTOR);
        preserveCustomViewportCenter(bounds);
    }

    /** 当前缩放目标（未经插值的期望跨度）。 */
    private double currentTargetSpan() {
        return targetWorldSpan > 0.0D && !Double.isNaN(targetWorldSpan) ? targetWorldSpan : visibleWorldSpan;
    }

    /** 每帧把 visibleWorldSpan 向目标逼近，形成放大/缩小的平滑过渡。 */
    private void stepZoomAnimation() {
        if (targetWorldSpan <= 0.0D || Double.isNaN(targetWorldSpan)) { targetWorldSpan = visibleWorldSpan; return; }
        double diff = targetWorldSpan - visibleWorldSpan;
        if (Math.abs(diff) <= Math.max(0.5D, targetWorldSpan * 0.0015D)) { visibleWorldSpan = targetWorldSpan; return; }
        visibleWorldSpan += diff * ZOOM_SMOOTHING;
    }

    public void zoomFromMouseWheel(double delta) {
        if (delta > 0.0D) {
            decreaseRenderRange();
        } else if (delta < 0.0D) {
            increaseRenderRange();
        }
    }

    public void recenterOnPlayer() {
        TacticalMapJsonConfig config = TacticalMapJsonConfig.getInstance();
        TacticalMapJsonConfig.TacticalMapBounds bounds = getCurrentBounds(config);
        ensureVisibleSpan(config, bounds);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            double[] clamped = clampViewportCenter(player.getX(), player.getZ(), visibleWorldSpan, bounds);
            draggedCenterX = clamped[0];
            draggedCenterZ = clamped[1];
        }
        draggingMap = false;
        customMapCenter = false;
    }

    public void onTacticalMapConfigSynced() {
        TacticalMapJsonConfig config = TacticalMapJsonConfig.getInstance();
        resetVisibleSpan(config);
        draggingMap = false;
        customMapCenter = false;
    }

    public void clearServerSyncedBackgroundState() {
        markerWheel.close();
        friendlyVehicleFrame = null;
        lastFriendlyVehicleFrame = 0L;
        isMapVisible = false;
        mapSlideStartMs = 0L;
        mapSlideTargetVisible = false;
        visibleWorldSpan = -1.0D;
        targetWorldSpan = -1.0D;
        draggingMap = false;
        customMapCenter = false;
        lastSubscriptionHeartbeatMs = 0L;
        syncedPlayerPositions.clear();
        smoothedPlayerMarkers.clear();
        cachedPlayerColors.clear();
        cachedPlayerIdentityRevision = Long.MIN_VALUE;
        visibleBastions = List.of();
        visibleBases = List.of();
        visibleVehicleSupplyStations = List.of();
        visibleFixedWeapons = List.of();
        visibleTacticalMarkers = List.of();
        allPoints = List.of();
        ClientTacticalMapTileCache.get().clear();
        mapLodPlanner.reset();
        mapLabelLayout.reset();
        staticMapRevision++;
    }

    private void ensureTacticalMapSubscription() {
        long now = System.currentTimeMillis();
        if (lastSubscriptionHeartbeatMs > 0L
                && now - lastSubscriptionHeartbeatMs < SUBSCRIPTION_HEARTBEAT_INTERVAL_MS) {
            return;
        }
        sendTacticalMapSubscription(true);
    }

    private void sendTacticalMapSubscription(boolean active) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() == null || minecraft.player == null) {
            if (!active) {
                lastSubscriptionHeartbeatMs = 0L;
            }
            return;
        }
        if (active) {
            NetworkHandler.INSTANCE.sendToServer(new TacticalMapSubscriptionMessage(
                true, lastViewMinX, lastViewMinY, lastViewMaxX, lastViewMaxY,
                lastViewScreenWidth, lastViewScreenHeight));
        } else {
            NetworkHandler.INSTANCE.sendToServer(new TacticalMapSubscriptionMessage(false));
        }
        lastSubscriptionHeartbeatMs = active ? System.currentTimeMillis() : 0L;
    }

    /** 由 Espetro 部署界面通过反射设置当前选中的部署点。 */
    public void setSelectedDeploymentPoint(double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) {
            clearSelectedDeploymentPoint();
            return;
        }
        if (!hasSelectedDeploymentPoint
                || Math.abs(selectedDeploymentX - x) > 0.01D
                || Math.abs(selectedDeploymentZ - z) > 0.01D) {
            selectedDeploymentAnimationStartedAt = System.currentTimeMillis();
        }
        selectedDeploymentX = x;
        selectedDeploymentZ = z;
        hasSelectedDeploymentPoint = true;
    }

    public void clearSelectedDeploymentPoint() {
        hasSelectedDeploymentPoint = false;
    }
    
    /**
     * 渲染HUD界面
     * @param gui Forge GUI对象
     * @param guiGraphics GUI图形对象
     * @param partialTick 部分刻度
     * @param screenWidth 屏幕宽度
     * @param screenHeight 屏幕高度
     */
    /** 小地图滑动偏移：0=就位，+(到屏幕右缘的距离+12)= 完全滑出到屏幕右侧之外。 */
    private double mapSlideOffset(int mapLeft, int mapWidth, int screenWidth) {
        double full = Math.max(1.0D, screenWidth - mapLeft + 12.0D);
        if (mapSlideStartMs <= 0L) return isMapVisible ? 0.0D : full;
        double t = Math.min(1.0D, (System.currentTimeMillis() - mapSlideStartMs) / (double) MAP_SLIDE_MS);
        double u = 1.0D - t;
        double e = 1.0D - u * u * u;   // easeOutCubic
        return mapSlideTargetVisible ? full * (1.0D - e) : full * e;
    }

    /** 隐藏且动画已结束 —— 不再绘制。 */
    private boolean mapFullyHidden() {
        return !isMapVisible
            && (mapSlideStartMs <= 0L || System.currentTimeMillis() - mapSlideStartMs >= MAP_SLIDE_MS);
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics guiGraphics, float partialTick, int screenWidth, int screenHeight) {
        renderMinimapHud(guiGraphics, partialTick, screenWidth, screenHeight);
    }

    /**
     * V 键小地图置顶绘制。
     *
     * <p>层级语义（Forge 1.20.1）：{@code RenderGuiEvent.Post} 是在 {@code ForgeGui} 画完全部
     * {@code IGuiOverlay}（含其它模组的叠加层）之后才 post 的，而 Forge 事件总线的
     * {@code priority} 数值越大越<strong>先</strong>执行，所以「最后画 = 最上层」要用
     * {@link EventPriority#LOWEST}（最低优先级），而不是 HIGHEST。Espetro 自己的 HUD
     * （补给 / 工事 / 教程等）就是在 {@code RenderGuiEvent.Post} 的默认优先级上绘制的，
     * 只有 LOWEST 才能稳定盖在它们之上。</p>
     *
     * <p>只影响 V 键小地图：J 菜单里的内嵌大地图由 Screen 内部调用
     * {@link #renderEmbeddedMap} 绘制，层级仍由 Screen 自己决定，不经过这里。</p>
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRenderMinimapTopmost(RenderGuiEvent.Post event) {
        GuiGraphics guiGraphics = event.getGuiGraphics();
        renderMinimapHud(guiGraphics, event.getPartialTick(),
            guiGraphics.guiWidth(), guiGraphics.guiHeight());
    }

    /** 小地图绘制主体：IGuiOverlay 入口与置顶的 Post 回调共用这一份实现。 */
    private void renderMinimapHud(GuiGraphics guiGraphics, float partialTick, int screenWidth, int screenHeight) {
        if (mapFullyHidden()) {
            return;
        }
        stepZoomAnimation();
        ensureTacticalMapSubscription();
        
        int margin = 8;
        int mapWidth = Mth.clamp((int)(screenWidth * 0.32), 220, 420);
        int mapHeight = Mth.clamp((int)(screenHeight * 0.34), 160, 300);
        int mapLeft = screenWidth - mapWidth - margin;
        int mapTop = margin;
        // 无标题/底部操作提示；缩放改由滚轮控制（见 onHudMouseScrolled）
        int slideX = (int) Math.round(mapSlideOffset(mapLeft, mapWidth, screenWidth));
        renderMapArea(guiGraphics, mapLeft + slideX, mapTop, mapWidth, mapHeight,
            "", false, false, partialTick);

        // 坐标尺压在全部地图内容之上的"最后一环"。
        // AUI(ApricityUI) 的图片/字体绘制是「先入队、后出图」：FontDrawer/ImageDrawer 只是把四边形
        // 塞进全局 TextureRenderQueue，真正上屏要等某个 AUI 文档绘制结束时的
        // Base.commitDraws() -> ImageDrawer.flushBatch()（实测 apricityui 1.2.6：ImageDrawer 内部仅
        // 在 drawComplexBackground / drawTiledPart / drawPlaceholder 里 flush，字体路径没有）。
        // V 键小地图没有 Screen、也没有 AUI 文档，下一次提交只会发生在「下一帧 HUD 阶段的 AUI 叠加层」
        // （AUI 的 Client.drawOverlay 挂 RenderGuiEvent.Post，默认 NORMAL 优先级 —— 早于本 HUD 的
        // LOWEST），于是刻度即使调用顺序在最后，也会被推迟到"当帧地图内容之前"上屏、再被地图内容盖住。
        // 这里在小地图整块画完后立刻主动 flush 一次，刻度就在本帧本位置真正出图，位于全部地图内容之上；
        // 仍然是同一次 HUD 绘制流程，没有新增事件订阅、也没有新增叠加层。
        // J 菜单大地图不走这里（它的刻度由屏幕内 AUI 文档自身的提交刷出，本来就在地图内容之后）。
        flushDeferredMapText();

        // 地图下方注释：当前地图网格坐标 + 缩放说明
        int annoLeft = mapLeft + slideX;
        int annoY = mapTop + mapHeight + 2;
        guiGraphics.fill(annoLeft, annoY, annoLeft + mapWidth, annoY + 1, 0x80FFFFFF);
        drawMapText(guiGraphics, currentGridLabel() + "  ctrl+滚轮缩放地图",
            annoLeft, annoY + 3, 0xFFEAFBF7);
        // 同一行最右侧：己方票数（固定「进攻方/防守方:攻/守」顺序），右对齐贴住小地图右缘。
        drawTroopCountRightAligned(guiGraphics, annoLeft, annoY + 3, mapWidth);
    }

    /** AUI 延迟队列刷新失败只提示一次，避免每帧刷日志（也绝不让 HUD 因它崩掉）。 */
    private static boolean deferredTextFlushFailed;

    /**
     * 立刻把 AUI 已入队的图片/文字刷上屏 —— 也就是坐标尺刻度的真正出图点。
     * <p>见 {@link #renderMinimapHud} 中的说明：AUI 只在文档提交时 flush，而 V 小地图没有文档。</p>
     */
    private static void flushDeferredMapText() {
        if (deferredTextFlushFailed) {
            return;
        }
        try {
            com.sighs.apricityui.render.ImageDrawer.flushBatch();
        } catch (Throwable error) {
            deferredTextFlushFailed = true;
            ModLogger.error("刷新 AUI 延迟绘制队列失败，坐标尺可能被地图内容盖住", error);
        }
    }

    /** 注释行最右侧的票数文本：右对齐贴住小地图右缘，颜色比左侧说明略淡。 */
    private void drawTroopCountRightAligned(GuiGraphics guiGraphics, int annoLeft, int textY, int mapWidth) {
        String troopCountLine = EspetroTeamBridge.getTroopCountLine();
        if (troopCountLine == null || troopCountLine.isEmpty()) {
            return;
        }
        float scale = getMapTextScale();
        int textWidth = Math.round(Minecraft.getInstance().font.width(troopCountLine) * scale);
        drawMapText(guiGraphics, troopCountLine, annoLeft + mapWidth - textWidth, textY, 0xFFAFC3C7);
    }

    /** 玩家所在地图网格坐标，例如 (F,1,1,1)。 */
    private String currentGridLabel() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return "(-)";
        }
        try {
            com.example.espoints.config.TacticalMapJsonConfig.TacticalMapBounds bounds =
                com.example.espoints.config.TacticalMapJsonConfig.getInstance().getBounds();
            com.example.espoints.tactical.TacticalMapGrid grid =
                new com.example.espoints.tactical.TacticalMapGrid(
                    bounds.minX, bounds.minZ, bounds.maxX, bounds.maxZ);
            return grid.address(minecraft.player.getX(), minecraft.player.getZ())
                .map(com.example.espoints.tactical.TacticalMapGrid.Address::label)
                .orElse("(-)");
        } catch (RuntimeException error) {
            return "(-)";
        }
    }

    public void renderEmbeddedMap(GuiGraphics guiGraphics, int mapLeft, int mapTop, int mapWidth, int mapHeight, float partialTick) {
        stepZoomAnimation();
        ensureTacticalMapSubscription();
        Minecraft minecraft = Minecraft.getInstance();
        Object currentScreen = minecraft.screen;
        if (currentScreen != lastEmbeddedMapScreen) {
            markerWheel.close();
            lastInteractiveViewport = null;
        }
        if (currentScreen != null && currentScreen != lastMarkerRequestScreen
                && minecraft.getConnection() != null) {
            NetworkHandler.INSTANCE.sendToServer(new RequestTacticalMarkersMessage());
            lastMarkerRequestScreen = currentScreen;
        }
        lastEmbeddedMapLeft = mapLeft;
        lastEmbeddedMapTop = mapTop;
        lastEmbeddedMapWidth = mapWidth;
        lastEmbeddedMapHeight = mapHeight;
        lastEmbeddedMapScreen = currentScreen;
        lastEmbeddedMapRenderMs = System.currentTimeMillis();
        // 兜底：只要地图宿主界面不是当前界面、或选点已超时，就结束选点模式。
        // 否则残留的模式会把右键一直当成开炮（表现为"菜单点不动"），
        // 而且往往要等到误放一发炮击后才恢复。
        if (artillerySelectionMode
                && (currentScreen == null
                    || artillerySelectionStartedMs <= 0L
                    || System.currentTimeMillis() - artillerySelectionStartedMs > ARTILLERY_SELECTION_TIMEOUT_MS)) {
            endArtillerySelection();
        }
        // 徐进弹幕：拖动时预览直线（红色）
        if (artilleryLineDragging && lastInteractiveViewport != null) {
            double sx = lastInteractiveViewport.screenXd(artilleryLineStartX);
            double sy = lastInteractiveViewport.screenYd(artilleryLineStartZ);
            double ex = lastInteractiveViewport.screenXd(artilleryLineEndX);
            double ey = lastInteractiveViewport.screenYd(artilleryLineEndZ);
            for (int step = 0; step <= 64; step++) {
                double t = step / 64.0D;
                int px = (int) Math.round(sx + (ex - sx) * t);
                int py = (int) Math.round(sy + (ey - sy) * t);
                guiGraphics.fill(px, py, px + 2, py + 2, 0xFFE04040);
            }
        }
        compactEmbeddedRendering = true;
        try {
            renderMapArea(guiGraphics, mapLeft, mapTop, mapWidth, mapHeight,
                "战术地图 " + getRangeText() + " 鼠标滚轮缩放", true, partialTick);
        } finally {
            compactEmbeddedRendering = false;
        }
    }

    /** 火炮选点模式：point = 右键点选；line = 按住右键画线（徐进弹幕）。 */
    private String artilleryTargetMode = "point";

    /** 选点模式最长存活时间（超过即自动取消）。 */
    private static final long ARTILLERY_SELECTION_TIMEOUT_MS = 30_000L;

    /** 徐进弹幕：是否正在按住右键拖线，以及直线的起点/当前点（世界坐标）。 */
    private boolean artilleryLineDragging;
    private double artilleryLineStartX;
    private double artilleryLineStartZ;
    private double artilleryLineEndX;
    private double artilleryLineEndZ;

    /** 选点模式开始时间：用于超时自动结束，避免模式跨局残留。 */
    private long artillerySelectionStartedMs;

    public void beginArtillerySelection() {
        beginArtillerySelection("point");
    }

    public void beginArtillerySelection(String mode) {
        artillerySelectionMode = true;
        artillerySelectionStartedMs = System.currentTimeMillis();
        artilleryTargetMode = "line".equalsIgnoreCase(mode) ? "line" : "point";
        markerWheel.close();
        suppressMapDragUntilRelease = false;
    }

    public String artilleryTargetMode() {
        return artilleryTargetMode;
    }

    /** 选点模式的兜底收尾：换界面、断线、超时都会走到这里。 */
    public void endArtillerySelection() {
        artillerySelectionMode = false;
        artillerySelectionStartedMs = 0L;
        artilleryLineDragging = false;
        markerWheel.close();
        suppressMapDragUntilRelease = false;
        draggingMap = false;
        lastInteractiveViewport = null;
        clearRecenterButton();
    }

    public void renderArtillerySelectionMap(GuiGraphics guiGraphics, int mapLeft, int mapTop,
                                            int mapWidth, int mapHeight, float partialTick) {
        ensureTacticalMapSubscription();
        Minecraft minecraft = Minecraft.getInstance();
        Object currentScreen = minecraft.screen;
        if (currentScreen != lastEmbeddedMapScreen) {
            markerWheel.close();
            lastInteractiveViewport = null;
        }
        if (currentScreen != null && currentScreen != lastMarkerRequestScreen
                && minecraft.getConnection() != null) {
            NetworkHandler.INSTANCE.sendToServer(new RequestTacticalMarkersMessage());
            lastMarkerRequestScreen = currentScreen;
        }
        lastEmbeddedMapLeft = mapLeft;
        lastEmbeddedMapTop = mapTop;
        lastEmbeddedMapWidth = mapWidth;
        lastEmbeddedMapHeight = mapHeight;
        lastEmbeddedMapScreen = currentScreen;
        lastEmbeddedMapRenderMs = System.currentTimeMillis();
        renderMapArea(guiGraphics, mapLeft, mapTop, mapWidth, mapHeight,
            "", true, false, partialTick);
    }

    public boolean zoomArtillerySelectionMap(double mouseX, double mouseY, double scrollDelta) {
        if (!artillerySelectionMode || !isInsideLastEmbeddedMap(mouseX, mouseY)) {
            return false;
        }
        zoomFromMouseWheel(scrollDelta);
        return true;
    }

    public boolean submitArtillerySelectionTarget(double mouseX, double mouseY) {
        if (!artillerySelectionMode
                || !isInsideLastEmbeddedMap(mouseX, mouseY)
                || lastInteractiveViewport == null
                || !lastInteractiveViewport.containsScreen(mouseX, mouseY)) {
            return false;
        }

        double worldX = lastInteractiveViewport.worldX(mouseX);
        double worldZ = lastInteractiveViewport.worldZ(mouseY);
        NetworkHandler.INSTANCE.sendToServer(new SelectArtillerySupportTargetMessage(worldX, worldZ));
        endArtillerySelection();
        Minecraft.getInstance().setScreen(null);
        return true;
    }

    /**
     * V 键右侧小地图打开且无界面时：滚轮缩放地图，并吞掉事件以免切换快捷栏。
     * 关闭地图后不处理，滚轮恢复正常。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onHudMouseScrolled(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.options.hideGui) {
            return;
        }
        if (!isMapVisible) {
            return;
        }
        // 只有按住 Ctrl 时滚轮才缩放地图；否则放行，交给原版滚轮切换物品。
        if (!net.minecraft.client.gui.screens.Screen.hasControlDown()) {
            return;
        }
        zoomFromMouseWheel(event.getScrollDelta());
        event.setCanceled(true);
    }

    /** 部署面板等内嵌战术地图：指针在地图内时滚轮缩放。 */
    @SubscribeEvent
    public void onScreenMouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        if (markerWheel.active()) { event.setCanceled(true); return; }
        if (isInsideLastEmbeddedMap(event.getMouseX(), event.getMouseY())) {
            zoomFromMouseWheel(event.getScrollDelta());
            event.setCanceled(true);
        }
    }

    /** 徐进弹幕：拖动过程中实时更新直线终点。 */
    @SubscribeEvent
    public void onScreenMouseDragged(net.minecraftforge.client.event.ScreenEvent.MouseDragged.Pre event) {
        if (!artilleryLineDragging || lastInteractiveViewport == null) {
            return;
        }
        if (!lastInteractiveViewport.containsScreen(event.getMouseX(), event.getMouseY())) {
            return;
        }
        artilleryLineEndX = lastInteractiveViewport.worldX(event.getMouseX());
        artilleryLineEndZ = lastInteractiveViewport.worldZ(event.getMouseY());
        event.setCanceled(true);
    }

    /** 地图宿主界面（J 菜单）关闭时结束选点；关掉别的界面不影响。 */
    @SubscribeEvent
    public void onScreenClosing(net.minecraftforge.client.event.ScreenEvent.Closing event) {
        if (artillerySelectionMode && event.getScreen() == lastEmbeddedMapScreen) {
            endArtillerySelection();
        }
    }

    /** 断线 / 退出世界时结束选点，避免跨重连残留到下一局。 */
    @SubscribeEvent
    public void onLoggingOut(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        if (artillerySelectionMode) {
            endArtillerySelection();
        }
    }

    @SubscribeEvent
    public void onScreenMouseClicked(ScreenEvent.MouseButtonPressed.Pre event) {
        if (markerWheel.mouse(event.getButton(), true)) { event.setCanceled(true); return; }
        boolean insideEmbeddedMap = isInsideLastEmbeddedMap(event.getMouseX(), event.getMouseY());
        if (!insideEmbeddedMap) return;

        if (artillerySelectionMode
                && artillerySelectionStartedMs > 0L
                && System.currentTimeMillis() - artillerySelectionStartedMs > ARTILLERY_SELECTION_TIMEOUT_MS) {
            // 超时：本次点击不再当作炮击选点，随后按普通交互处理。
            endArtillerySelection();
        }
        if (artillerySelectionMode && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            // 同一个火炮技能：按下先进入拖线状态，松手时若几乎没移动就按定点炮击处理，
            // 拖动距离足够就按徐进弹幕提交整条直线。
            if (insideEmbeddedMap && lastInteractiveViewport != null
                    && lastInteractiveViewport.containsScreen(event.getMouseX(), event.getMouseY())) {
                artilleryLineDragging = true;
                artilleryLineStartX = lastInteractiveViewport.worldX(event.getMouseX());
                artilleryLineStartZ = lastInteractiveViewport.worldZ(event.getMouseY());
                artilleryLineEndX = artilleryLineStartX;
                artilleryLineEndZ = artilleryLineStartZ;
                suppressMapDragUntilRelease = true;
            }
            event.setCanceled(true);
            return;
        }

        if (artillerySelectionMode && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (insideEmbeddedMap
                    && lastInteractiveViewport != null
                    && lastInteractiveViewport.containsScreen(event.getMouseX(), event.getMouseY())) {
                double worldX = lastInteractiveViewport.worldX(event.getMouseX());
                double worldZ = lastInteractiveViewport.worldZ(event.getMouseY());
                NetworkHandler.INSTANCE.sendToServer(new SelectArtillerySupportTargetMessage(worldX, worldZ));
                // 关键：提交后立刻退出选点模式，否则之后每次在地图上右键都会再次开炮，
                // 而且 artillerySelectionMode 会把地图右键菜单（标点轮盘）一直挡掉。
                endArtillerySelection();
                Minecraft.getInstance().setScreen(null);
            }
            event.setCanceled(true);
            return;
        }

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && isInsideLastRecenterButton(event.getMouseX(), event.getMouseY())) {
            recenterOnPlayer();
            event.setCanceled(true);
            return;
        }

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && !artillerySelectionMode
                && lastInteractiveViewport != null
                && lastInteractiveViewport.containsScreen(event.getMouseX(), event.getMouseY())) {
            TacticalMarker clickedMarker = findTacticalMarkerAt(event.getMouseX(), event.getMouseY());
            if (clickedMarker != null) {
                LocalPlayer player = Minecraft.getInstance().player;
                if (player != null && player.getUUID().equals(clickedMarker.ownerId())) {
                    NetworkHandler.INSTANCE.sendToServer(
                        new RemoveTacticalMarkerMessage(clickedMarker.id()));
                } else if (player != null) {
                    player.displayClientMessage(Component.literal("§c只能取消自己放置的战术标点。"), true);
                }
                suppressMapDragUntilRelease = true;
                draggingMap = false;
                event.setCanceled(true);
                return;
            }
        }

        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT
                && !artillerySelectionMode
                && lastInteractiveViewport != null
                && lastInteractiveViewport.containsScreen(event.getMouseX(), event.getMouseY())) {
            pendingMarkerWorldX = lastInteractiveViewport.worldX(event.getMouseX());
            pendingMarkerWorldZ = lastInteractiveViewport.worldZ(event.getMouseY());
            openMarkerMenu();
            event.setCanceled(true);
        }
    }

    private void renderMapArea(GuiGraphics guiGraphics, int mapLeft, int mapTop, int mapWidth, int mapHeight,
                               String title, boolean allowMouseDrag, float partialTick) {
        renderMapArea(guiGraphics, mapLeft, mapTop, mapWidth, mapHeight,
            title, allowMouseDrag, true, partialTick);
    }

    private void renderMapArea(GuiGraphics guiGraphics, int mapLeft, int mapTop, int mapWidth, int mapHeight,
                               String title, boolean allowMouseDrag, boolean showInteractionChrome,
                               float partialTick) {
        if (mapWidth <= 0 || mapHeight <= 0) {
            return;
        }

        // 渲染地图背景（半透明）
        int bgColor = 0xCC202020;
        guiGraphics.fill(mapLeft, mapTop, mapLeft + mapWidth, mapTop + mapHeight, bgColor);
        
        // 渲染地图边框
        int borderColor = 0xFF000000;
        guiGraphics.fill(mapLeft, mapTop, mapLeft + mapWidth, mapTop + 1, borderColor);
        guiGraphics.fill(mapLeft, mapTop, mapLeft + 1, mapTop + mapHeight, borderColor);
        guiGraphics.fill(mapLeft + mapWidth - 1, mapTop, mapLeft + mapWidth, mapTop + mapHeight, borderColor);
        guiGraphics.fill(mapLeft, mapTop + mapHeight - 1, mapLeft + mapWidth, mapTop + mapHeight, borderColor);
        
        if (showInteractionChrome && title != null && !title.isBlank()) {
            drawMapText(guiGraphics, title, mapLeft + 4,
                mapTop + (compactEmbeddedRendering ? 3 : 5), 0xFFFFFF);
        }

        if (allowMouseDrag && showInteractionChrome) {
            renderRecenterButton(guiGraphics, mapLeft, mapTop, mapWidth);
        } else {
            clearRecenterButton();
        }
        
        // 渲染鸟瞰图，包含玩家位置
        renderBirdsEyeView(guiGraphics, mapLeft, mapTop, mapWidth, mapHeight,
            allowMouseDrag, showInteractionChrome, partialTick);
    }

    @SubscribeEvent
    public void tickMapWheel(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) markerWheel.tick();
    }
    @SubscribeEvent
    public void renderMapWheel(ScreenEvent.Render.Post event) { markerWheel.render(event.getGuiGraphics()); }
    @SubscribeEvent
    public void releaseMapWheel(ScreenEvent.MouseButtonReleased.Pre event) {
        if (artilleryLineDragging && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            artilleryLineDragging = false;
            double dx = artilleryLineEndX - artilleryLineStartX;
            double dz = artilleryLineEndZ - artilleryLineStartZ;
            if (dx * dx + dz * dz >= 4.0D) {
                NetworkHandler.INSTANCE.sendToServer(new SelectArtilleryBarrageTargetMessage(
                    artilleryLineStartX, artilleryLineStartZ, artilleryLineEndX, artilleryLineEndZ));
            } else {
                NetworkHandler.INSTANCE.sendToServer(new SelectArtillerySupportTargetMessage(
                    artilleryLineStartX, artilleryLineStartZ));
            }
            endArtillerySelection();
            Minecraft.getInstance().setScreen(null);
            event.setCanceled(true);
            return;
        }
        if (markerWheel.mouse(event.getButton(), false)) event.setCanceled(true);
    }
    @SubscribeEvent
    public void keyMapWheel(ScreenEvent.KeyPressed.Pre event) {
        if (markerWheel.key(event.getKeyCode())) event.setCanceled(true);
    }
    private void openMarkerMenu() {
        draggingMap = false; suppressMapDragUntilRelease = true;
        markerWheel.open(pendingMarkerWorldX, pendingMarkerWorldZ);
    }

    private TacticalMarker findTacticalMarkerAt(double mouseX, double mouseY) {
        if (lastInteractiveViewport == null) {
            return null;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        String localTeam = EspetroTeamBridge.getPlayerTeam(player);
        TacticalMarker nearest = null;
        double nearestDistanceSquared = 7.0D * 7.0D;
        for (TacticalMarker marker : visibleTacticalMarkers) {
            if (!EspetroTeamBridge.canShareMapClient(localTeam, marker.team())
                    || getTacticalMarkerOpacity(marker) <= 0.0F
                    || !lastInteractiveViewport.containsWorld(marker.x(), marker.z())) {
                continue;
            }
            double dx = mouseX - lastInteractiveViewport.screenXd(marker.x());
            double dy = mouseY - lastInteractiveViewport.screenYd(marker.z());
            double distanceSquared = dx * dx + dy * dy;
            if (distanceSquared <= nearestDistanceSquared) {
                nearest = marker;
                nearestDistanceSquared = distanceSquared;
            }
        }
        return nearest;
    }

    private void renderRecenterButton(GuiGraphics guiGraphics, int mapLeft, int mapTop, int mapWidth) {
        String label = "归中";
        float textScale = getMapTextScale();
        int labelWidth = Math.round(Minecraft.getInstance().font.width(label) * textScale);
        int buttonWidth = compactEmbeddedRendering
            ? Math.max(25, labelWidth + 7)
            : Math.max(34, labelWidth + 12);
        int buttonHeight = compactEmbeddedRendering ? 10 : 14;
        int buttonLeft = mapLeft + mapWidth - buttonWidth - (compactEmbeddedRendering ? 4 : 6);
        int buttonTop = mapTop + (compactEmbeddedRendering ? 2 : 4);

        lastRecenterButtonLeft = buttonLeft;
        lastRecenterButtonTop = buttonTop;
        lastRecenterButtonWidth = buttonWidth;
        lastRecenterButtonHeight = buttonHeight;

        guiGraphics.fill(buttonLeft, buttonTop, buttonLeft + buttonWidth, buttonTop + buttonHeight, 0xAA101010);
        guiGraphics.renderOutline(buttonLeft, buttonTop, buttonWidth, buttonHeight, 0xAAE6E06A);
        int textHeight = Math.max(1,
            Math.round(Minecraft.getInstance().font.lineHeight * textScale));
        drawMapText(guiGraphics, label,
            buttonLeft + Math.max(0, (buttonWidth - labelWidth) / 2),
            buttonTop + Math.max(0, (buttonHeight - textHeight) / 2),
            0xFFFFFF55);
    }

    private void clearRecenterButton() {
        lastRecenterButtonLeft = Integer.MIN_VALUE;
        lastRecenterButtonTop = Integer.MIN_VALUE;
        lastRecenterButtonWidth = 0;
        lastRecenterButtonHeight = 0;
    }
    
    /**
     * 渲染行动模式兵力显示
     * @param guiGraphics GUI图形对象
     * @param mapLeft 地图左上角X坐标
     * @param mapTop 地图左上角Y坐标
     * @param mapWidth 地图宽度
     * @param mapHeight 地图高度
     * @param isMiniMap 是否是迷你地图
     */
    private void renderReinforcementsDisplay(GuiGraphics guiGraphics, int mapLeft, int mapTop, int mapWidth, int mapHeight, boolean isMiniMap) {
        ClientBattleState manager = ClientBattleState.get();
        
        // 获取攻防双方队伍名称
        String attackerTeam = manager.attackerTeam();
        String defenderTeam = manager.defenderTeam();
        
        if (attackerTeam == null || defenderTeam == null) {
            return; // 队伍未设置完整，不显示
        }
        
        // 获取双方兵力
        int attackerReinforcements = manager.reinforcements(attackerTeam);
        int defenderReinforcements = manager.reinforcements(defenderTeam);
        
        // 计算进度条位置和尺寸
        int barHeight = 10;
        int barTop = isMiniMap ? mapTop + 5 : mapTop + 20; // 迷你地图上显示在顶部，完整地图显示在标题下方
        int barLeft = mapLeft + 5;
        int barRight = mapLeft + mapWidth - 5;
        int barWidth = barRight - barLeft;
        int halfBarWidth = barWidth / 2;
        
        // 从配置中获取颜色代码
        String defenderHexColor = com.example.espoints.config.TacticalMapConfig.defenderProgressBarColor.get();
        String attackerHexColor = com.example.espoints.config.TacticalMapConfig.attackerProgressBarColor.get();
        
        // 将颜色代码转换为整数颜色值
        int defenderColor = com.example.espoints.util.ModLogger.hexToColor(defenderHexColor, 0xFF0055FF); // 默认蓝色
        int attackerColor = com.example.espoints.util.ModLogger.hexToColor(attackerHexColor, 0xFFFF5500); // 默认红色
        
        // 渲染守方进度条
        int defenderInitialReinforcements = manager.initialReinforcements(defenderTeam);
        int defenderBarWidth = 0;
        if (defenderInitialReinforcements > 0) {
            defenderBarWidth = (int)((double)defenderReinforcements / defenderInitialReinforcements * halfBarWidth);
        }
        guiGraphics.fill(barLeft, barTop, barLeft + halfBarWidth, barTop + barHeight, 0x44000000); // 背景
        guiGraphics.fill(barLeft, barTop, barLeft + defenderBarWidth, barTop + barHeight, defenderColor); // 进度条
        
        // 渲染攻方进度条
        int attackerInitialReinforcements = manager.initialReinforcements(attackerTeam);
        int attackerBarWidth = 0;
        if (attackerInitialReinforcements > 0) {
            attackerBarWidth = (int)((double)attackerReinforcements / attackerInitialReinforcements * halfBarWidth);
        }
        int attackerBarLeft = barLeft + halfBarWidth;
        guiGraphics.fill(attackerBarLeft, barTop, attackerBarLeft + halfBarWidth, barTop + barHeight, 0x44000000); // 背景
        guiGraphics.fill(attackerBarLeft + halfBarWidth - attackerBarWidth, barTop, attackerBarLeft + halfBarWidth, barTop + barHeight, attackerColor); // 进度条
        
        // 绘制队伍名称和兵力数量
        Minecraft minecraft = Minecraft.getInstance();
        
        // 计算文字位置：迷你地图上显示在进度条上方，完整地图上显示在下方
        int textY = isMiniMap ? barTop - 10 : barTop + barHeight + 2;
        
        // 守方信息（左对齐）
        String defenderText = defenderTeam + ": " + defenderReinforcements;
        guiGraphics.drawString(
            minecraft.font,
            defenderText,
            barLeft,
            textY,
            0xFFFFFF,
            false
        );
        
        // 攻方信息（右对齐）
        String attackerText = attackerTeam + ": " + attackerReinforcements;
        guiGraphics.drawString(
            minecraft.font,
            attackerText,
            barRight - minecraft.font.width(attackerText),
            textY,
            0xFFFFFF,
            false
        );
    }
    
    /**
     * 从服务端同步玩家位置
     * @param playerPositions 玩家位置映射
     */
    public void syncPlayerPositionsFromServer(Map<UUID, com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition> playerPositions) {
        this.syncedPlayerPositions.keySet().retainAll(playerPositions.keySet());
        this.smoothedPlayerMarkers.keySet().retainAll(playerPositions.keySet());
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition> entry
                : playerPositions.entrySet()) {
            com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition position = entry.getValue();
            com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition mergedPosition =
                position;
            this.syncedPlayerPositions.put(entry.getKey(), mergedPosition);
            this.smoothedPlayerMarkers.compute(entry.getKey(), (uuid, marker) -> {
                if (marker == null) {
                    return new SmoothedPlayerMarker(mergedPosition, now);
                }
                marker.updateTarget(mergedPosition, now);
                return marker;
            });
        }
    }
    
    /**
     * 在地图上渲染其他玩家位置
     * @param guiGraphics GUI图形对象
     * @param localPlayer 本地玩家
     * @param playerMapX 玩家在地图上的X坐标
     * @param playerMapY 玩家在地图上的Y坐标
     * @param mapLeft 地图左上角X坐标
     * @param mapTop 地图左上角Y坐标
     * @param mapWidth 地图宽度
     * @param mapHeight 地图高度
     */
    /** 兜底识别：服务端倒地标记缺失时，用本地实体状态（存活+隐形+趴下）判断倒地队友 */
    private boolean isDownedLocally(UUID playerUUID) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return false;
        net.minecraft.world.entity.player.Player p = minecraft.level.getPlayerByUUID(playerUUID);
        return p != null && p.isAlive() && p.isInvisible()
            && p.getPose() == net.minecraft.world.entity.Pose.SWIMMING;
    }

    private void renderOtherPlayersOnMap(GuiGraphics guiGraphics, LocalPlayer localPlayer, MapViewport viewport,
                                         float partialTick) {
        // 使用配置类检查是否显示玩家位置
        boolean showPlayerLocations = com.example.espoints.config.MapPlayerDisplayConfig.getInstance().isShowPlayerLocations();
        
        if (!showPlayerLocations) {
            // 配置不允许显示，不渲染其他玩家位置
            return;
        }

        String localTeam = EspetroTeamBridge.getPlayerTeam(localPlayer);
        long renderTime = System.currentTimeMillis();
        refreshPlayerIdentityCache();
        
        // 遍历从服务端同步的玩家位置
        for (Map.Entry<UUID, com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition> entry : syncedPlayerPositions.entrySet()) {
            UUID playerUUID = entry.getKey();
            com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition pos = entry.getValue();
            
            // 跳过本地玩家
            if (playerUUID.equals(localPlayer.getUUID())) {
                continue;
            }
            
            // 获取其他玩家坐标
            SmoothedPlayerMarker smoothedMarker = smoothedPlayerMarkers.get(playerUUID);
            if (smoothedMarker != null) {
                smoothedMarker.sample(renderTime);
            }
            double otherPlayerX = smoothedMarker == null ? pos.getX() : smoothedMarker.renderX;
            double otherPlayerZ = smoothedMarker == null ? pos.getZ() : smoothedMarker.renderZ;
            float otherPlayerYaw = smoothedMarker == null ? pos.getYaw() : smoothedMarker.renderYaw;

            if (!viewport.containsWorld(otherPlayerX, otherPlayerZ)) {
                continue;
            }
            
            if (!EspetroTeamBridge.canShareMapClient(localTeam, pos.getTeamName())) {
                continue;
            }

            // 医疗兵视角：倒地队友不画普通玩家图标，改为伤员图标 + 上方闪烁的求援图标
            if ((pos.isDowned() || isDownedLocally(playerUUID)) && org.espetro.client.ClientMedicState.isMedic()) {
                double downedX = viewport.screenXd(otherPlayerX);
                double downedY = viewport.screenYd(otherPlayerZ);
                renderDownedTeammateOnMap(guiGraphics, downedX, downedY);
                considerMarkerHover(downedX, downedY, DOWNED_MAP_ICON_SIZE,
                    otherPlayerX, otherPlayerZ, playerUUID);
                continue;
            }

            double mapPosX = viewport.screenXd(otherPlayerX);
            double mapPosY = viewport.screenYd(otherPlayerZ);
            // 指挥官金 / 本队队长紫 / 本队蓝 / 同阵营其它白
            int teammateColor = cachedPlayerColors.computeIfAbsent(playerUUID, ignored ->
                EspetroTeamBridge.getMapPlayerColor(
                    pos.getName(), pos.getSquadId(),
                    pos.isSquadLeader(), pos.isCommander()));
            renderMapPlayerIcon(guiGraphics, mapPosX, mapPosY, otherPlayerYaw,
                TEAMMATE_MARKER_SIZE, kothPlayerColor(pos.getTeamName(), teammateColor));
            considerMarkerHover(mapPosX, mapPosY, TEAMMATE_MARKER_SIZE,
                otherPlayerX, otherPlayerZ, playerUUID);
        }
        
        // 如果没有同步到玩家位置，尝试直接获取本地玩家列表作为备选方案
        if (syncedPlayerPositions.isEmpty()) {
            // 使用配置类检查是否显示玩家位置
            showPlayerLocations = com.example.espoints.config.MapPlayerDisplayConfig.getInstance().isShowPlayerLocations();
            if (!showPlayerLocations) {
                // 配置不允许显示，不渲染其他玩家位置
                return;
            }
            
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null) {
                for (net.minecraft.world.entity.player.Player otherPlayer : minecraft.level.players()) {
                    if (otherPlayer == localPlayer) {
                        continue;
                    }
                    if (!EspetroTeamBridge.isPlayerVisibleOnTacticalMap(otherPlayer)) {
                        continue;
                    }

                    Entity otherBody = getMapRenderBody(otherPlayer);
                    double otherPlayerX = Mth.lerp(partialTick, otherBody.xo, otherBody.getX());
                    double otherPlayerZ = Mth.lerp(partialTick, otherBody.zo, otherBody.getZ());
                    if (!viewport.containsWorld(otherPlayerX, otherPlayerZ)) {
                        continue;
                    }

                    if (!EspetroTeamBridge.canShareMapClient(localTeam, EspetroTeamBridge.getPlayerTeam(otherPlayer))) {
                        continue;
                    }

                    // 医疗兵：倒地队友换成伤员图标（本地兜底分支同样处理）
                    if (otherPlayer.getPose() == net.minecraft.world.entity.Pose.SWIMMING
                            && org.espetro.client.ClientMedicState.isMedic()) {
                        renderDownedTeammateOnMap(guiGraphics,
                            viewport.screenXd(otherPlayerX), viewport.screenYd(otherPlayerZ));
                        continue;
                    }

                    double mapPosX = viewport.screenXd(otherPlayerX);
                    double mapPosY = viewport.screenYd(otherPlayerZ);
                    int teammateColor = EspetroTeamBridge.getMapPlayerColor(otherPlayer.getName().getString());
                    renderMapPlayerIcon(guiGraphics, mapPosX, mapPosY,
                        Mth.rotLerp(partialTick, otherPlayer.yRotO, otherPlayer.getYRot()),
                        TEAMMATE_MARKER_SIZE, teammateColor);
                    considerMarkerHover(mapPosX, mapPosY, TEAMMATE_MARKER_SIZE,
                        otherPlayerX, otherPlayerZ, otherPlayer.getUUID());
                }
            }
        }
    }

    private void refreshPlayerIdentityCache() {
        long revision = ClientPlayerIdentityState.get().revision();
        if (revision != cachedPlayerIdentityRevision) {
            cachedPlayerColors.clear();
            cachedPlayerIdentityRevision = revision;
        }
    }
    
    /**
     * 渲染鸟瞰图
     * @param guiGraphics GUI图形对象
     * @param mapLeft 地图左上角X坐标
     * @param mapTop 地图左上角Y坐标
     * @param mapWidth 地图宽度
     * @param mapHeight 地图高度
     * @param alpha 透明度
     */
    /** 火炮覆盖区配色。 */
    private static final int ARTILLERY_FILL = 0x66E04040;
    private static final int ARTILLERY_BORDER = 0xFFE04040;

    /**
     * 绘制本方可见的火炮覆盖区。
     * 定点炮击 = 圆（半径 90 格）；徐进弹幕 = 长方形（宽 = 覆盖直径）。
     */
    private void renderArtilleryZones(GuiGraphics graphics, MapViewport viewport,
                                      int mapLeft, int mapTop, int mapWidth, int mapHeight) {
        java.util.List<com.example.espoints.tactical.ArtilleryZoneState.Zone> zones =
            com.example.espoints.tactical.ArtilleryZoneState.activeForCurrentDimension();
        if (zones.isEmpty() || viewport == null) {
            return;
        }
        int clipL = mapLeft;
        int clipT = mapTop;
        int clipR = mapLeft + mapWidth;
        int clipB = mapTop + mapHeight;
        for (com.example.espoints.tactical.ArtilleryZoneState.Zone zone : zones) {
            if ("line".equals(zone.kind())) {
                drawBarrageRect(graphics, viewport, zone, clipL, clipT, clipR, clipB);
            } else {
                drawArtilleryCircle(graphics, viewport, zone, clipL, clipT, clipR, clipB);
            }
        }
    }

    /** 圆：扫描线填充 + 红色描边 + 中心火炮图标。 */
    private void drawArtilleryCircle(GuiGraphics graphics, MapViewport viewport,
                                     com.example.espoints.tactical.ArtilleryZoneState.Zone zone,
                                     int clipL, int clipT, int clipR, int clipB) {
        double centerX = viewport.screenXd(zone.x());
        double centerY = viewport.screenYd(zone.z());
        double radiusPixels = Math.abs(viewport.screenXd(zone.x() + zone.radius()) - centerX);
        if (radiusPixels < 1.0D) {
            radiusPixels = Math.abs(viewport.screenYd(zone.z() + zone.radius()) - centerY);
        }
        radiusPixels = Math.max(2.0D, radiusPixels);

        int segments = 48;
        double[] xs = new double[segments];
        double[] ys = new double[segments];
        for (int i = 0; i < segments; i++) {
            double angle = Math.PI * 2.0D * i / segments;
            xs[i] = centerX + Math.cos(angle) * radiusPixels;
            ys[i] = centerY + Math.sin(angle) * radiusPixels;
        }
        fillConvexPolygon(graphics, xs, ys, ARTILLERY_FILL, clipL, clipT, clipR, clipB);
        for (int i = 0; i < segments; i++) {
            int j = (i + 1) % segments;
            drawZoneLine(graphics, xs[i], ys[i], xs[j], ys[j], ARTILLERY_BORDER, clipL, clipT, clipR, clipB);
        }
        if (zone.icon() != null) {
            int size = 4;   // 图标为原来的 1/4
            graphics.blit(zone.icon(),
                (int) Math.round(centerX) - size / 2, (int) Math.round(centerY) - size / 2,
                0, 0, size, size, size, size);
        }
    }

    /** 长方形：以直线为轴线、两侧各扩 radius，得到覆盖走廊。 */
    private void drawBarrageRect(GuiGraphics graphics, MapViewport viewport,
                                 com.example.espoints.tactical.ArtilleryZoneState.Zone zone,
                                 int clipL, int clipT, int clipR, int clipB) {
        double x1 = viewport.screenXd(zone.x());
        double y1 = viewport.screenYd(zone.z());
        double x2 = viewport.screenXd(zone.endX());
        double y2 = viewport.screenYd(zone.endZ());
        double dx = x2 - x1;
        double dy = y2 - y1;
        double length = Math.sqrt(dx * dx + dy * dy);
        if (length < 0.001D) {
            return;
        }
        // 覆盖宽度在屏幕上的像素：用世界半径换算
        double radiusPixels = Math.abs(viewport.screenXd(zone.x() + zone.radius()) - x1);
        if (radiusPixels < 1.0D) {
            radiusPixels = Math.abs(viewport.screenYd(zone.z() + zone.radius()) - y1);
        }
        radiusPixels = Math.max(2.0D, radiusPixels);
        double nx = -dy / length * radiusPixels;
        double ny = dx / length * radiusPixels;

        double[] xs = { x1 + nx, x2 + nx, x2 - nx, x1 - nx };
        double[] ys = { y1 + ny, y2 + ny, y2 - ny, y1 - ny };
        fillConvexPolygon(graphics, xs, ys, ARTILLERY_FILL, clipL, clipT, clipR, clipB);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            drawZoneLine(graphics, xs[i], ys[i], xs[j], ys[j], ARTILLERY_BORDER, clipL, clipT, clipR, clipB);
        }
    }

    /** 凸多边形扫描线填充（圆用 48 边形近似，长方形直接用四角）。 */
    private static void fillConvexPolygon(GuiGraphics graphics, double[] xs, double[] ys, int color,
                                          int clipL, int clipT, int clipR, int clipB) {
        int n = xs.length;
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (double y : ys) {
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        int from = (int) Math.max(Math.floor(minY), clipT);
        int to = (int) Math.min(Math.ceil(maxY), clipB);
        for (int y = from; y < to; y++) {
            double scanY = y + 0.5D;
            double left = Double.MAX_VALUE;
            double right = -Double.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                double ay = ys[i];
                double by = ys[j];
                if ((scanY < Math.min(ay, by)) || (scanY >= Math.max(ay, by))) {
                    continue;
                }
                double t = (scanY - ay) / (by - ay);
                double cross = xs[i] + (xs[j] - xs[i]) * t;
                left = Math.min(left, cross);
                right = Math.max(right, cross);
            }
            if (right <= left) {
                continue;
            }
            int x1 = (int) Math.max(Math.floor(left), clipL);
            int x2 = (int) Math.min(Math.ceil(right), clipR);
            if (x2 > x1) {
                graphics.fill(x1, y, x2, y + 1, color);
            }
        }
    }

    /** 区域描边：用一串小矩形近似线段。 */
    private static void drawZoneLine(GuiGraphics graphics, double x1, double y1, double x2, double y2,
                                     int color, int clipL, int clipT, int clipR, int clipB) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double length = Math.sqrt(dx * dx + dy * dy);
        int steps = (int) Math.max(1.0D, Math.ceil(length));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            int px = (int) Math.round(x1 + dx * t);
            int py = (int) Math.round(y1 + dy * t);
            if (px < clipL || px >= clipR || py < clipT || py >= clipB) {
                continue;
            }
            graphics.fill(px, py, px + 1, py + 1, color);   // 细描边：只画 1 像素
        }
    }

    private void renderBirdsEyeView(GuiGraphics guiGraphics, int mapLeft, int mapTop, int mapWidth, int mapHeight,
                                    boolean allowMouseDrag, boolean showInteractionChrome, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;

        TacticalMapJsonConfig config = TacticalMapJsonConfig.getInstance();
        TacticalMapJsonConfig.TacticalMapBounds bounds = config.getBounds();
        ensureVisibleSpan(config, bounds);

        // 乘车时用根载具插值坐标，避免乘客每 tick 贴座位导致 prevPos 不可靠而抽动。
        Entity localBody = getMapRenderBody(player);
        double playerRenderX = Mth.lerp(partialTick, localBody.xo, localBody.getX());
        double playerRenderZ = Mth.lerp(partialTick, localBody.zo, localBody.getZ());
        float playerRenderYaw = Mth.rotLerp(partialTick, player.yRotO, player.getYRot());

        MapViewport content = createViewport(config, bounds, playerRenderX, playerRenderZ,
            mapLeft, mapTop, mapWidth, mapHeight, getMapTitleHeight(showInteractionChrome));
        if (allowMouseDrag) {
            handleMapDrag(content, bounds);
            content = createViewport(config, bounds, playerRenderX, playerRenderZ,
                mapLeft, mapTop, mapWidth, mapHeight, getMapTitleHeight(showInteractionChrome));
            lastInteractiveViewport = content;
        } else {
            draggingMap = false;
            customMapCenter = false;
            lastInteractiveViewport = null;
        }

        beginMarkerHover(allowMouseDrag && showInteractionChrome, content);

        Object overlayKey = labelFrameKey(content, config);
        mapLabelLayout.begin(overlayKey,
            new TacticalMapLabelLayout.Bounds(
                content.left, content.top, content.right(), content.bottom()));
        staticProjection.begin(overlayKey);

        guiGraphics.enableScissor(content.left, content.top, content.right(), content.bottom());
        renderMapBackground(guiGraphics, content);
        var grid = new com.example.espoints.tactical.TacticalMapGrid(bounds.minX, bounds.minZ, bounds.maxX, bounds.maxZ);
        var gridView = new TacticalMapGridRenderer.View(content.left, content.top, content.width, content.height,
            content.viewMinX, content.viewMinZ, content.scaleX, content.scaleZ);
        var gridHover = markerHoverEnabled
            ? grid.address(gridView.worldX(markerHoverMouseX), gridView.worldZ(markerHoverMouseY)).orElse(null) : null;
        if (config.showGrid) TacticalMapGridRenderer.drawGrid(guiGraphics, grid, gridView, gridHover);

        String localTeam = EspetroTeamBridge.getPlayerTeam(player);

        var koth = org.espetro.client.gui.KothClient.state();
        if (koth != null) {
            renderKothTargets(guiGraphics, content, koth, player.level().dimension().location().toString(), true);
        } else {
            // 图标旁名称会挡住底图，产品要求不再绘制。
            renderBasesOnMap(guiGraphics, content, player, false, localTeam);

            renderFobRadiiOnMap(guiGraphics, content, localTeam);

            renderCapturePointsOnMap(guiGraphics, content, player, true);
            // 火炮覆盖区（红边 + 红色半透明底；圆中心画火炮图标）—— 小地图与 J 菜单大地图共用此处
            renderArtilleryZones(guiGraphics, content, mapLeft, mapTop, mapWidth, mapHeight);

            // 渲染己方兵站
            renderBastionsOnMap(guiGraphics, content, player, false, localTeam);

            renderVehicleSupplyStationsOnMap(guiGraphics, content, false, localTeam);
            // 固定武器与其它地图内容同一批绘制（在 drawRuler 之前），层级与既有图标一致。
            renderFixedWeaponsOnMap(guiGraphics, content, localTeam);
            renderFriendlyVehicles(guiGraphics, content, localTeam);

        }

        if (koth == null || koth.deployed()) {
            renderTacticalMarkersOnMap(guiGraphics, content, false, localTeam);
            renderOtherPlayersOnMap(guiGraphics, player, content, partialTick);
        }

        // 玩家在载具上时由载具图标代表，不再单独画玩家图标
        if (player.getVehicle() == null
                && EspetroTeamBridge.isPlayerVisibleOnTacticalMap(player)
                && content.containsWorld(playerRenderX, playerRenderZ)) {
            renderMapPlayerIcon(guiGraphics, content.screenXd(playerRenderX), content.screenYd(playerRenderZ),
                playerRenderYaw, LOCAL_PLAYER_MARKER_SIZE,
                COLOR_FRIENDLY_WHITE);
            considerMarkerHover(content.screenXd(playerRenderX), content.screenYd(playerRenderZ),
                LOCAL_PLAYER_MARKER_SIZE, playerRenderX, playerRenderZ);
        }

        renderSelectedDeploymentFrame(guiGraphics, content);

        // 坐标尺是本地图绘制流程里最后画的一层（仍是同一次 scissor / 同一 pose），所以压在
        // 据点 / 玩家 / 载具 / 标记 / 火炮覆盖区等全部地图内容之上，不会互相闪烁。
        // 小地图（content.top == mapTop）与 J 菜单大地图（content.top == mapTop + 标题带）
        // 共用 renderBirdsEyeView 这一处，因此两张图的「尺子 + 地图」层级关系完全一致；
        // 这里没有新建叠加层，也没有新增事件订阅。
        if (config.showGrid && !markerWheel.active()) {
            TacticalMapGridRenderer.drawRuler(guiGraphics, grid, gridView);
        }

        // 右键菜单（标点轮盘）打开时不画悬停数字/提示框：它们会盖住菜单，且此时也不需要坐标。
        if (config.showGrid && !markerWheel.active()) {
            PlayerHoverTag hoverTag = hoveredPlayerTag();
            TacticalMapGridRenderer.drawChrome(guiGraphics, grid, gridView, gridHover, markerHoverMouseX, markerHoverMouseY,
                hoveredMapMarker == null ? null : "标记 X: " + hoveredMapMarker.x + "  Z: " + hoveredMapMarker.z,
                showInteractionChrome,
                hoverTag == null ? null : hoverTag.prefix() + hoverTag.name(),
                hoverTag == null ? null : hoverTag.icon());
        }
        guiGraphics.disableScissor();
        guiGraphics.renderOutline(content.left, content.top, content.width, content.height, 0xCC000000);
        if (showInteractionChrome && !config.showGrid) {
            renderHoveredMarkerCoordinates(guiGraphics, content);
        }
    }

    /** Draws the actual KOTH map symbols with local sample coordinates and an empty base map. */
    public void renderKothPreview(GuiGraphics graphics, int x, int y, int width, int height,
                                  org.espetro.network.KothStatePacket state) {
        if (width < 1 || height < 1) return;
        var bounds = TacticalMapJsonConfig.getInstance().getBounds();
        var view = new MapViewport(x, y, width, height, 0, 0, 512, 512, bounds);
        graphics.enableScissor(x, y, x + width, y + height);
        try {
            graphics.fill(x, y, x + width, y + height, 0xFF17272B);
            var grid = new com.example.espoints.tactical.TacticalMapGrid(-256, -256, 256, 256);
            var gridView = new TacticalMapGridRenderer.View(x, y, width, height, -256, -256, view.scaleX, view.scaleZ);
            TacticalMapGridRenderer.drawGrid(graphics, grid, gridView, null);
            if (state != null && state.mapTargets() != null) {
                renderKothTargets(graphics, view, state, state.mapTargets().dimension(), false);
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private void renderKothTargets(GuiGraphics g, MapViewport view, org.espetro.network.KothStatePacket state,
                                   String dimension, boolean hover) {
        var targets = state.mapTargets();
        if (targets == null || !targets.dimension().equals(dimension)
                || state.stage() == org.espetro.koth.KothMatch.Stage.ROUND_END) return;
        var zone = targets.zone();
        double left = view.screenXd(zone.minX());
        double right = view.screenXd(zone.maxX() + 1d);
        double top = view.screenYd(zone.minZ());
        double bottom = view.screenYd(zone.maxZ() + 1d);
        if (right > view.left && left < view.right() && bottom > view.top && top < view.bottom()) {
            int x = (int) Math.max(view.left, Math.floor(left));
            int y = (int) Math.max(view.top, Math.floor(top));
            g.fill(x, y, (int) Math.min(view.right(), Math.ceil(right)),
                    (int) Math.min(view.bottom(), Math.ceil(bottom)), 0x2039D7EA);
            drawClippedLine(g, left, top, right, top, 0xB839D7EA, view);
            drawClippedLine(g, right, top, right, bottom, 0xB839D7EA, view);
            drawClippedLine(g, right, bottom, left, bottom, 0xB839D7EA, view);
            drawClippedLine(g, left, bottom, left, top, 0xB839D7EA, view);
            g.drawString(Minecraft.getInstance().font, "控制区", x + 4, y + 4, 0xFF71E2EB);
        }

        if (state.stage() == org.espetro.koth.KothMatch.Stage.STAGE1 && state.hotZone() != null) {
            var hot = state.hotZone();
            var center = org.espetro.client.gui.KothClient.hotCenter(state);
            renderWorldCircle(g, view, center.x, center.z, targets.hotRadius(), 0xFFF9CB63);
            if (hot.mapLine() && hot.target() != null) {
                double x = view.screenXd(center.x);
                double y = view.screenYd(center.z);
                double dx = view.screenXd(hot.target().x) - x;
                double dy = view.screenYd(hot.target().z) - y;
                double length = Math.hypot(dx, dy);
                double step = Math.max(Math.max(5, length / 384), (hot.dash() + hot.gap()) * view.scaleX);
                for (double start = 0; start < length; start += step) {
                    double a = start / length;
                    double b = Math.min(length, start + step * hot.dash() / (hot.dash() + hot.gap())) / length;
                    drawClippedLine(g, x + dx * a, y + dy * a, x + dx * b, y + dy * b, 0xFFF9CB63, view);
                }
            }
        }
        for (var base : targets.bases()) {
            if (!view.containsWorld(base.x(), base.z())) continue;
            double x = view.screenXd(base.x());
            double y = view.screenYd(base.z());
            blitMapIcon(g, x, y, BASE_MARKER_SIZE, MAP_MAINSPAWN, kothColor(base.team()));
            if (hover) considerMarkerHover(x, y, BASE_MARKER_SIZE, base.x(), base.z());
        }
        for (var tower : targets.towers()) {
            if (!view.containsWorld(tower.x(), tower.z())) continue;
            var status = state.towers().stream().filter(t -> t.id().equals(tower.id())).findFirst().orElse(null);
            int color = status == null ? COLOR_FRIENDLY_WHITE : kothColor(status.owner());
            double x = view.screenXd(tower.x());
            double y = view.screenYd(tower.z());
            blitMapIcon(g, x, y, 12, MAP_RADIO, color);
            g.drawString(Minecraft.getInstance().font, tower.id(), (int) x + 8, (int) y - 4, color);
            if (hover) considerMarkerHover(x, y, 12, tower.x(), tower.z());
        }
        if (state.stage() == org.espetro.koth.KothMatch.Stage.STAGE2 && state.coreMax() > 0
                && view.containsWorld(targets.coreX(), targets.coreZ())) {
            int x = (int) Math.round(view.screenXd(targets.coreX()));
            int y = (int) Math.round(view.screenYd(targets.coreZ()));
            int color = kothColor(state.defender());
            g.drawString(Minecraft.getInstance().font, "◆ 核心 " + state.coreHp() + "/" + state.coreMax(), x, y, color);
            if (hover) considerMarkerHover(x, y, 12, targets.coreX(), targets.coreZ());
        }
    }

    private static int kothColor(int team) {
        var teams = org.espetro.koth.MatchTeam.ALL;
        return team < 0 || team >= teams.length ? COLOR_FRIENDLY_WHITE : 0xFF000000 | teams[team].rgb();
    }

    private static int kothPlayerColor(String team, int fallback) {
        var faction = org.espetro.koth.MatchTeam.byId(team);
        return faction == null ? fallback : kothColor(faction.ordinal());
    }

    private void renderBasesOnMap(GuiGraphics guiGraphics, MapViewport viewport, LocalPlayer player,
                                  boolean showLabels, String localTeam) {
        if (visibleBases.isEmpty()) {
            return;
        }

        for (SyncBastionsMessage.BaseInfo base : visibleBases) {
            if (!isVisibleTeamMarker(localTeam, base.getTeam())) {
                continue;
            }

            BlockPos pos = base.getPos();
            if (!viewport.containsWorld(pos.getX(), pos.getZ())) {
                continue;
            }

            TacticalMapStaticProjection.ScreenPoint projected = staticProjection.point(
                "base:" + base.getTeam() + ":" + pos.asLong(),
                viewport.screenXd(pos.getX()), viewport.screenYd(pos.getZ()));
            double mapPosX = projected.x();
            double mapPosY = projected.y();
            int size = Math.round(BASE_MARKER_SIZE * getSelectedDeploymentScale(pos.getX(), pos.getZ()));
            int baseColor = getBastionColor(localTeam, base.getTeam());
            renderBaseMarker(guiGraphics, mapPosX, mapPosY, size, baseColor, base.getYaw());
            considerMarkerHover(mapPosX, mapPosY, size, pos.getX(), pos.getZ());

            if (!showLabels) {
                continue;
            }

            String name = base.getName() == null || base.getName().isEmpty() ? "主基地" : base.getName();
            renderMapLabel(guiGraphics, "base:" + base.getTeam() + ":" + pos.asLong(),
                2, name, mapPosX, mapPosY, size + 3, -size / 2, 0xFFFFFF);

        }
    }

    private void renderBastionsOnMap(GuiGraphics guiGraphics, MapViewport viewport, LocalPlayer player,
                                     boolean showLabels, String localTeam) {
        if (visibleBastions.isEmpty()) {
            return;
        }

        for (SyncBastionsMessage.BastionInfo bastion : visibleBastions) {
            if (!isVisibleTeamMarker(localTeam, bastion.getTeam())) {
                continue;
            }

            BlockPos pos = bastion.getPos();
            if (!viewport.containsWorld(pos.getX(), pos.getZ())) {
                continue;
            }

            TacticalMapStaticProjection.ScreenPoint projected = staticProjection.point(
                "bastion:" + bastion.getTeam() + ":" + pos.asLong(),
                viewport.screenXd(pos.getX()), viewport.screenYd(pos.getZ()));
            double mapPosX = projected.x();
            double mapPosY = projected.y();
            int size = Math.round(BASTION_MARKER_SIZE * getSelectedDeploymentScale(pos.getX(), pos.getZ()));
            int bastionColor = getBastionColor(localTeam, bastion.getTeam());
            renderBastionMarker(guiGraphics, mapPosX, mapPosY, size, bastionColor, bastion);
            considerMarkerHover(mapPosX, mapPosY, size, pos.getX(), pos.getZ());

            if (!showLabels) {
                continue;
            }

            String fallback = bastion.isRally() ? "Rally"
                : (bastion.isHab() ? "HAB" : (bastion.isRadio() ? "Radio" : "FOB"));
            String name = bastion.getName() == null || bastion.getName().isEmpty() ? fallback : bastion.getName();
            if (bastion.isRally()) {
                name += " · " + bastion.getNextWaveSeconds() + "s";
            } else if (bastion.isRadio()) {
                name += " · 建材 " + bastion.getConstruction() + " / 弹药 " + bastion.getAmmunition();
            } else if (bastion.isHab()) {
                if (!bastion.isOperational()) {
                    name += " · 不可用";
                }
            } else {
                name += " · 建材 " + bastion.getConstruction() + " / 弹药 " + bastion.getAmmunition();
                if (!bastion.isOperational()) {
                    name += " · HAB不可用";
                }
            }
            renderMapLabel(guiGraphics, "bastion:" + bastion.getTeam() + ":" + pos.asLong(),
                3, name, mapPosX, mapPosY, size + 3, -size / 2, 0xFFFFFF);

        }
    }

    private void renderVehicleSupplyStationsOnMap(GuiGraphics guiGraphics, MapViewport viewport,
                                                  boolean showLabels, String localTeam) {
        if (visibleVehicleSupplyStations.isEmpty()) {
            return;
        }

        for (SyncBastionsMessage.VehicleSupplyStationInfo station : visibleVehicleSupplyStations) {
            if (!isVisibleTeamMarker(localTeam, station.getTeam())) {
                continue;
            }

            BlockPos pos = station.getPos();
            if (!viewport.containsWorld(pos.getX(), pos.getZ())) {
                continue;
            }

            TacticalMapStaticProjection.ScreenPoint projected = staticProjection.point(
                "station:" + station.getTeam() + ":" + pos.asLong(),
                viewport.screenXd(pos.getX()), viewport.screenYd(pos.getZ()));
            double mapPosX = projected.x();
            double mapPosY = projected.y();
            int size = Math.round(VEHICLE_SUPPLY_STATION_MARKER_SIZE
                * getSelectedDeploymentScale(pos.getX(), pos.getZ()));
            int color = getVehicleSupplyStationColor(localTeam, station.getTeam());
            renderVehicleSupplyStationMarker(guiGraphics, mapPosX, mapPosY, size, color);
            considerMarkerHover(mapPosX, mapPosY, size, pos.getX(), pos.getZ());

            if (!showLabels) {
                continue;
            }

            String name = station.getName() == null || station.getName().isEmpty()
                ? "载具补给站"
                : station.getName();
            renderMapLabel(guiGraphics, "station:" + station.getTeam() + ":" + pos.asLong(),
                3, name, mapPosX, mapPosY, size + 4, -size / 2, 0xFFFFFF);
        }
    }

    /**
     * 绘制固定武器。图标优先用编制 {@code map_icon}（走 {@link MapIconResolver} 的
     * 白名单/存在性校验），缺省或非法时按 {@code weaponTypeId} 走默认映射。
     */
    private void renderFixedWeaponsOnMap(GuiGraphics guiGraphics, MapViewport viewport,
                                         String localTeam) {
        if (visibleFixedWeapons.isEmpty()) {
            return;
        }

        for (SyncBastionsMessage.FixedWeaponInfo weapon : visibleFixedWeapons) {
            if (!isVisibleTeamMarker(localTeam, weapon.getTeam())) {
                continue;
            }

            BlockPos pos = weapon.getPos();
            if (!viewport.containsWorld(pos.getX(), pos.getZ())) {
                continue;
            }

            TacticalMapStaticProjection.ScreenPoint projected = staticProjection.point(
                "fixedweapon:" + weapon.getId() + ":" + pos.asLong(),
                viewport.screenXd(pos.getX()), viewport.screenYd(pos.getZ()));
            double mapPosX = projected.x();
            double mapPosY = projected.y();
            int size = Math.round(FIXED_WEAPON_MARKER_SIZE
                * getSelectedDeploymentScale(pos.getX(), pos.getZ()));
            blitMapIcon(guiGraphics, mapPosX, mapPosY, size,
                fixedWeaponIcon(weapon), COLOR_FRIENDLY_WHITE);
            considerMarkerHover(mapPosX, mapPosY, size, pos.getX(), pos.getZ());

            if (markerHoverEnabled
                && Math.hypot(markerHoverMouseX - mapPosX, markerHoverMouseY - mapPosY) < 5) {
                Minecraft minecraft = Minecraft.getInstance();
                String name = fixedWeaponDisplayName(weapon.getWeaponTypeId());
                String details = name + " · " + weapon.getTeam();
                guiGraphics.drawString(minecraft.font, details,
                    (int) mapPosX + 10, (int) mapPosY - 5, COLOR_FRIENDLY_WHITE, true);
            }
        }
    }

    /**
     * 固定武器图标解析：配置图标 → 武器类型默认图标 → 工事兜底图标。
     * 解析结果全部走 {@link MapIconResolver} 的存在性缓存，逐帧不查资源包。
     */
    private static ResourceLocation fixedWeaponIcon(SyncBastionsMessage.FixedWeaponInfo weapon) {
        String fallback = defaultFixedWeaponIcon(weapon.getWeaponTypeId());
        ResourceLocation resolved = MapIconResolver.resolve(
            weapon.getMapIcon(), fallback, "deployable_fob.png");
        return resolved == null
            ? ResourceLocation.fromNamespaceAndPath(ESPointsMod.MOD_ID,
                MapIconResolver.ICON_DIR + "deployable_fob.png")
            : resolved;
    }

    /**
     * {@code weaponTypeId}（= 工事定义 id，如 {@code espetro:hmg} / {@code espetro:at_gun}）
     * 到默认图标文件名的映射；未命中返回工事兜底图标。
     */
    private static String defaultFixedWeaponIcon(String weaponTypeId) {
        String type = weaponTypeId == null ? "" : weaponTypeId.toLowerCase(Locale.ROOT);
        if (hasKeyword(type, "anti_tank_gun", "antitankgun", "at_gun", "atgun", "tow")) {
            return "deployable_anti_tank_gun.png";
        }
        if (hasKeyword(type, "anti_tank", "antitank", "atgm", "hj", "javelin")) {
            return "deployable_anti_tank.png";
        }
        if (hasKeyword(type, "antiair", "anti_air", "aa_gun", "aagun", "aa")) {
            return "deployable_antiairgun.png";
        }
        if (hasKeyword(type, "rocket", "ub32", "mlrs", "hellcannon")) {
            return "deployable_ub32rockets.png";
        }
        if (hasKeyword(type, "mortar")) return "deployable_mortars.png";
        if (hasKeyword(type, "gmg", "grenade", "ags")) return "deployable_gmg.png";
        if (hasKeyword(type, "hmg", "mg", "machinegun")) return "deployable_hmg.png";
        if (hasKeyword(type, "ammo")) return "deployable_ammocrate.png";
        if (hasKeyword(type, "repair", "service")) return "deployable_repairstation.png";
        return "deployable_fob.png";
    }

    private static boolean hasKeyword(String type, String... fragments) {
        for (String fragment : fragments) {
            if (type.contains(fragment)) return true;
        }
        return false;
    }

    /** 悬浮提示里显示的武器名：去掉命名空间，保留原文便于对上编制 id。 */
    private static String fixedWeaponDisplayName(String weaponTypeId) {
        if (weaponTypeId == null || weaponTypeId.isBlank()) {
            return "固定武器";
        }
        int separator = weaponTypeId.indexOf(':');
        return separator >= 0 && separator + 1 < weaponTypeId.length()
            ? weaponTypeId.substring(separator + 1)
            : weaponTypeId;
    }

    private void renderFobRadiiOnMap(GuiGraphics guiGraphics, MapViewport viewport, String localTeam) {
        for (SyncBastionsMessage.BastionInfo bastion : visibleBastions) {
            // 仅 Radio（及旧 FOB）画建造/排斥圈；HAB/Rally 不画
            if (bastion.isRally() || bastion.isHab()
                || !isVisibleTeamMarker(localTeam, bastion.getTeam())) {
                continue;
            }
            if (!bastion.isRadio() && bastion.getBuildRadius() <= 0.0
                && bastion.getExclusionRadius() <= 0.0) {
                continue;
            }
            BlockPos pos = bastion.getPos();
            if (bastion.getExclusionRadius() > 0.0) {
                renderWorldCircle(guiGraphics, viewport, pos.getX(), pos.getZ(),
                    bastion.getExclusionRadius(), 0x553F444A);
            }
            if (bastion.getBuildRadius() > 0.0) {
                renderWorldCircle(guiGraphics, viewport, pos.getX(), pos.getZ(),
                    bastion.getBuildRadius(), 0x9955AFFF);
            }
        }
    }

    private void renderWorldCircle(GuiGraphics guiGraphics, MapViewport viewport,
                                   double centerX, double centerZ, double radius, int color) {
        double pixelRadius = Math.max(radius * viewport.scaleX, radius * viewport.scaleZ);
        int segments = TacticalMapCircleMesh.segments(pixelRadius);
        double[] unit = TacticalMapCircleMesh.vertices(segments);
        double previousX = viewport.screenXd(centerX + unit[0] * radius);
        double previousY = viewport.screenYd(centerZ + unit[1] * radius);
        for (int index = 1; index <= segments; index++) {
            double currentX = viewport.screenXd(centerX + unit[index * 2] * radius);
            double currentY = viewport.screenYd(centerZ + unit[index * 2 + 1] * radius);
            drawClippedLine(guiGraphics, previousX, previousY, currentX, currentY, color, viewport);
            previousX = currentX;
            previousY = currentY;
        }
    }

    private void renderBastionMarker(GuiGraphics guiGraphics, double x, double y, int size, int color,
                                     SyncBastionsMessage.BastionInfo bastion) {
        boolean enemy = isEnemyTint(color);
        ResourceLocation icon;
        if (bastion.isRally()) {
            icon = enemy ? MAP_EN_RALLY : MAP_RALLY;
        } else if (bastion.isHab()) {
            BlockPos pos = bastion.getPos();
            boolean selected = hasSelectedDeploymentPoint
                && matchesSelectedDeployment(pos.getX(), pos.getZ());
            icon = selected ? MAP_HAB_ACTIVATED : MAP_HAB;
        } else if (bastion.isRadio()) {
            icon = enemy ? MAP_EN_FOB : MAP_RADIO;
        } else {
            icon = enemy ? MAP_EN_FOB : MAP_FOB;
        }
        // HAB/Radio 贴图自带造型，己方用白色调制避免染色糊成一团
        int drawColor = enemy ? color : COLOR_FRIENDLY_WHITE;
        blitMapIcon(guiGraphics, x, y, size, icon, drawColor);
    }

    private boolean matchesSelectedDeployment(double worldX, double worldZ) {
        if (!hasSelectedDeploymentPoint) {
            return false;
        }
        double dx = selectedDeploymentX - worldX;
        double dz = selectedDeploymentZ - worldZ;
        return dx * dx + dz * dz <= SELECTED_DEPLOYMENT_MATCH_DISTANCE_SQUARED;
    }

    private static boolean isEnemyTint(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return r > 180 && g < 120 && b < 120;
    }

    private void blitMapIcon(GuiGraphics guiGraphics, double x, double y, int size,
                             ResourceLocation icon, int color) {
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0.0D);
        try {
            int half = Math.max(4, size / 2);
            float red = ((color >> 16) & 0xFF) / 255.0F;
            float green = ((color >> 8) & 0xFF) / 255.0F;
            float blue = (color & 0xFF) / 255.0F;
            float alpha = ((color >>> 24) & 0xFF) / 255.0F;
            if (alpha <= 0.01F) {
                alpha = 1.0F;
            }
            RenderSystem.setShaderColor(red, green, blue, alpha);
            int draw = half * 2;
            // 地图贴图统一按 128×128 源采样（旧 64 贴图会被拉伸，可接受）
            guiGraphics.blit(icon, -half, -half, draw, draw,
                0.0F, 0.0F, 128, 128, 128, 128);
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            guiGraphics.pose().popPose();
        }
    }

    /**
     * 医疗兵专属：把倒地队友画成伤员图标，并在其上方按 400ms 间隔闪烁求援图标。
     * 尺寸与地图载具图标一致（8×8），颜色不走队伍着色，保持原图形。
     */
    private void renderDownedTeammateOnMap(GuiGraphics guiGraphics, double x, double y) {
        int size = DOWNED_MAP_ICON_SIZE;
        int half = size / 2;
        int drawX = (int) Math.round(x) - half;
        int drawY = (int) Math.round(y) - half;
        guiGraphics.blit(MAP_DOWNED_ICON, drawX, drawY, 0.0F, 0.0F,
            size, size, 256, 256);
        if ((System.currentTimeMillis() / DOWNED_MAP_BLINK_MS) % 2L == 0L) {
            guiGraphics.blit(MAP_DOWNED_REQUEST, drawX, drawY - size,
                0.0F, 0.0F, size, size, 128, 128);
        }
    }

    private void renderVehicleSupplyStationMarker(GuiGraphics guiGraphics, double x, double y, int size, int color) {
        // 己方载具补给站使用专用扳手图标；敌方不在 isVisibleTeamMarker 中显示时不会走到这里。
        ResourceLocation icon = isEnemyTint(color) ? MAP_EN_ACP : MAP_VEHICLE_SUPPLY;
        int drawColor = isEnemyTint(color) ? color : COLOR_FRIENDLY_WHITE;
        blitMapIcon(guiGraphics, x, y, Math.max(size, 8), icon, drawColor);
    }

    private void renderBaseMarker(GuiGraphics guiGraphics, double x, double y, int size, int color, float yaw) {
        boolean enemy = isEnemyTint(color);
        ResourceLocation icon = enemy ? MAP_EN_FOB : MAP_MAINSPAWN;
        blitMapIcon(guiGraphics, x, y, Math.max(size, 10), icon, enemy ? color : COLOR_FRIENDLY_WHITE);
    }

    private void renderBaseMarkerAtOrigin(GuiGraphics guiGraphics, int size, int color, float yaw) {
        int half = Math.max(4, size / 2);
        int inner = Math.max(2, half / 2);
        guiGraphics.fill(-half, -half, half + 1, half + 1, 0xDD101010);
        guiGraphics.fill(-half + 1, -half + 1, half, half, color);
        guiGraphics.fill(-inner, -inner, inner + 1, inner + 1, 0xEE101010);

        double radians = Math.toRadians(yaw);
        int tipX = -(int) Math.round(Math.sin(radians) * half);
        int tipY = (int) Math.round(Math.cos(radians) * half);
        int pointerHalf = Math.max(1, size / 8);
        guiGraphics.fill(tipX - pointerHalf, tipY - pointerHalf, tipX + pointerHalf + 1, tipY + pointerHalf + 1, 0xFFFFFFFF);
    }

    private void renderPointMarker(GuiGraphics guiGraphics, double x, double y, int size, int color) {
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0.0D);
        try {
            renderPointMarkerAtOrigin(guiGraphics, size, color);
        } finally {
            guiGraphics.pose().popPose();
        }
    }

    private void renderPointMarkerAtOrigin(GuiGraphics guiGraphics, int size, int color) {
        int half = Math.max(1, size / 2);
        guiGraphics.fill(-half, -half, half + 1, half + 1, 0xDD101010);
        guiGraphics.fill(-half + 1, -half + 1, half, half, color);
    }

    private void renderMapLabel(GuiGraphics guiGraphics, String id, int priority,
                                String text, double x, double y,
                                int offsetX, int offsetY, int color) {
        if (id == null || !id.startsWith("capture:") || text == null || text.isBlank()) {
            return;
        }
        var font = Minecraft.getInstance().font;
        float scale = getMapTextScale();
        String abbreviated = abbreviateMapLabel(text);
        int fullWidth = Math.max(1, Math.round(font.width(text) * scale));
        int abbreviatedWidth = Math.max(1, Math.round(font.width(abbreviated) * scale));
        int height = Math.max(1, Math.round(font.lineHeight * scale));
        TacticalMapLabelLayout.Placement placement = mapLabelLayout.place(
            id, priority, (int) Math.round(x), (int) Math.round(y),
            offsetX, offsetY, fullWidth, abbreviatedWidth, height);
        if (placement.mode() == TacticalMapLabelLayout.Mode.ICON_ONLY) {
            return;
        }
        String drawn = placement.mode() == TacticalMapLabelLayout.Mode.ABBREVIATED
            ? abbreviated : text;
        drawMapText(guiGraphics, drawn, placement.x(), placement.y(), color);
    }

    private static String abbreviateMapLabel(String text) {
        if (text == null || text.length() <= 10) {
            return text == null ? "" : text;
        }
        return text.substring(0, 9) + "…";
    }

    private int getMapTitleHeight(boolean showInteractionChrome) {
        if (!showInteractionChrome) {
            return 0;
        }
        return compactEmbeddedRendering ? EMBEDDED_MAP_TITLE_HEIGHT : MAP_TITLE_HEIGHT;
    }

    private float getMapTextScale() {
        return compactEmbeddedRendering ? EMBEDDED_TEXT_SCALE : 1.0F;
    }

    private void drawMapText(GuiGraphics guiGraphics, String text, int x, int y, int color) {
        float scale = getMapTextScale();
        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(scale, scale, 1.0F);
        guiGraphics.drawString(
            Minecraft.getInstance().font,
            text,
            Math.round(x / scale),
            Math.round(y / scale),
            color,
            false
        );
        guiGraphics.pose().popPose();
    }

    private int getTeamRelativeColor(String localTeam, String markerTeam) {
        String canonical = EspetroTeamBridge.canonicalizeTeamName(markerTeam);
        if (canonical == null || EspetroTeamBridge.isSameTeam(localTeam, markerTeam)) {
            return COLOR_FRIENDLY_WHITE;
        }
        return COLOR_ENEMY_RED;
    }

    private int getBastionColor(String team) {
        return COLOR_FRIENDLY_WHITE;
    }

    private int getBastionColor(String localTeam, String markerTeam) {
        return getTeamRelativeColor(localTeam, markerTeam);
    }

    private int getVehicleSupplyStationColor(String team) {
        return COLOR_FRIENDLY_WHITE;
    }

    private int getVehicleSupplyStationColor(String localTeam, String markerTeam) {
        return getTeamRelativeColor(localTeam, markerTeam);
    }

    private void renderTacticalMarkersOnMap(GuiGraphics guiGraphics, MapViewport viewport,
                                            boolean showLabels, String localTeam) {
        for (TacticalMarker marker : visibleTacticalMarkers) {
            if (!EspetroTeamBridge.canShareMapClient(localTeam, marker.team())) {
                continue;
            }
            float opacity = getTacticalMarkerOpacity(marker);
            if (opacity <= 0.0F) {
                continue;
            }
            if (!viewport.containsWorld(marker.x(), marker.z())) {
                continue;
            }
            double mapX = viewport.screenXd(marker.x());
            double mapY = viewport.screenYd(marker.z());
            // 敌方单位：贴图已是红色，用白色 tint 避免叠色发暗；指令标用类型色
            int baseColor = switch (marker.type()) {
                case ATTACK_HERE -> TacticalMarkerType.ATTACK_HERE.getColor();
                case DEFEND_HERE -> TacticalMarkerType.DEFEND_HERE.getColor();
                case ENEMY_INFANTRY, ENEMY_TANK, ENEMY_IFV,
                     ENEMY_LIGHT_VEHICLE, ENEMY_HELICOPTER -> COLOR_FRIENDLY_WHITE;
                default -> com.example.espoints.tactical.TacticalMarkerIcons.isEnemyUnit(marker.type())
                    ? COLOR_FRIENDLY_WHITE : marker.type().getColor();
            };
            int fadedColor = withOpacity(baseColor, opacity);
            renderTacticalMarkerIcon(guiGraphics, mapX, mapY, marker.type(), fadedColor);
            considerMarkerHover(mapX, mapY, TACTICAL_MARKER_SIZE, marker.x(), marker.z());
            renderTacticalMarkerAnnotation(guiGraphics, marker, mapX, mapY, fadedColor, opacity);
        }
    }

    private void renderTacticalMarkerAnnotation(GuiGraphics guiGraphics, TacticalMarker marker,
                                                double mapX, double mapY, int fadedColor, float opacity) {
        TacticalMarkerType type = marker.type();
        if (type != TacticalMarkerType.ATTACK_HERE && type != TacticalMarkerType.DEFEND_HERE) {
            return;
        }
        int offset = TACTICAL_MARKER_SIZE / 2 + 3;
        if (marker.ownerCommander()) {
            int gold = withOpacity(0xFFFFC766, opacity);
            int r = Math.max(1, Math.round(1.5F * getMapTextScale()));
            int cx = (int) Math.round(mapX + offset);
            int cy = (int) Math.round(mapY - 1);
            guiGraphics.fill(cx - r, cy - r, cx + r + 1, cy + r + 1, gold);
            return;
        }
        if (marker.ownerSquadId() > 0) {
            renderMapLabel(guiGraphics, "tactical:" + marker.id(), 4,
                String.valueOf(marker.ownerSquadId()), mapX, mapY,
                offset, -3, fadedColor);
        }
    }

    private float getTacticalMarkerOpacity(TacticalMarker marker) {
        if (marker.type().isPersistentUntilRemoved()) {
            return 1.0F;
        }
        TacticalMapJsonConfig config = TacticalMapJsonConfig.getInstance();
        long duration = config.getTacticalMarkerDurationMillis();
        long remaining = duration - Math.max(0L, System.currentTimeMillis() - marker.createdAtMillis());
        if (remaining <= 0L) {
            return 0.0F;
        }
        long fadeDuration = config.getTacticalMarkerFadeMillis();
        // 与 3D 一致：仅在最后 fade 秒淡出，之前保持满不透明
        if (remaining >= fadeDuration) {
            return 1.0F;
        }
        return Mth.clamp(remaining / (float) Math.max(1L, fadeDuration), 0.0F, 1.0F);
    }

    private int withOpacity(int color, float opacity) {
        int originalAlpha = (color >>> 24) & 0xFF;
        int alpha = Mth.clamp(Math.round(originalAlpha * opacity), 0, 255);
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
    
    /**
     * 在地图上渲染据点
     * @param guiGraphics GUI图形对象
     * @param playerMapX 玩家在地图上的X坐标
     * @param playerMapY 玩家在地图上的Y坐标
     * @param mapLeft 地图左上角X坐标
     * @param mapTop 地图左上角Y坐标
     * @param mapWidth 地图宽度
     * @param mapHeight 地图高度
     * @param alpha 透明度
     * @param player 本地玩家
     */
    private void renderCapturePointsOnMap(GuiGraphics guiGraphics, MapViewport viewport, LocalPlayer player,
                                          boolean showLabels) {
        int markerSize = CAPTURE_POINT_MARKER_SIZE;
        int labelOffset = markerSize / 2 + 3;

        // 遍历所有据点
        for (CapturePoint point : allPoints) {
            // 计算据点中心坐标
            double pointCenterX = (point.getPos1().getX() + point.getPos2().getX()) / 2.0;
            double pointCenterZ = (point.getPos1().getZ() + point.getPos2().getZ()) / 2.0;

            TacticalMapStaticProjection.ScreenPoint projected = staticProjection.point(
                "capture:" + point.getName(),
                viewport.screenXd(pointCenterX), viewport.screenYd(pointCenterZ));
            double mapPosX = projected.x();
            double mapPosY = projected.y();
            // 根据据点状态获取颜色
            int pointColor = getStatusColor(point);
            
            // 渲染据点中心方块
            renderPointMarker(guiGraphics, mapPosX, mapPosY, markerSize, pointColor);
            considerMarkerHover(mapPosX, mapPosY, markerSize, pointCenterX, pointCenterZ);

            if (!showLabels) {
                renderPointBoundary(guiGraphics, point, viewport);
                continue;
            }

            // 渲染据点名称
            renderMapLabel(guiGraphics, "capture:" + point.getName(), 2,
                point.getName(), mapPosX, mapPosY, labelOffset, -6, 0xFFFFFF);
            
            // 渲染据点边界，传入网格边界参数，确保据点范围限制在网格内
            renderPointBoundary(guiGraphics, point, viewport);
        }

        renderBatchRoutes(guiGraphics, viewport);
    }

    private void renderBatchRoutes(GuiGraphics guiGraphics, MapViewport viewport) {
        CapturePoint previous = null;
        for (CapturePoint point : allPoints) {
            if (previous != null) {
                boolean newBatch = previous.getBatch() != point.getBatch();
                int color = newBatch ? ROUTE_COLORS[0] : SAME_BATCH_ROUTE_COLOR;
                drawRouteLine(guiGraphics, previous, point, color, viewport);
            }
            previous = point;
        }
    }

    private void drawRouteLine(GuiGraphics guiGraphics, CapturePoint from, CapturePoint to,
                               int color, MapViewport viewport) {
        double fromX = (from.getPos1().getX() + from.getPos2().getX()) / 2.0D;
        double fromZ = (from.getPos1().getZ() + from.getPos2().getZ()) / 2.0D;
        double toX = (to.getPos1().getX() + to.getPos2().getX()) / 2.0D;
        double toZ = (to.getPos1().getZ() + to.getPos2().getZ()) / 2.0D;
        drawClippedLine(guiGraphics, viewport.screenXd(fromX), viewport.screenYd(fromZ),
            viewport.screenXd(toX), viewport.screenYd(toZ), color, viewport);
    }
    
    /**
     * 渲染据点边界
     * @param guiGraphics GUI图形对象
     * @param point 据点对象
     * @param playerX 玩家X坐标
     * @param playerZ 玩家Z坐标
     * @param playerMapX 玩家在地图上的X坐标
     * @param playerMapY 玩家在地图上的Y坐标
     * @param scaleX X轴缩放比例
     * @param scaleY Y轴缩放比例
     * @param mapLeft 地图左上角X坐标
     * @param mapTop 地图左上角Y坐标
     * @param mapRight 地图右下角X坐标
     * @param mapBottom 地图右下角Y坐标
     * @param alpha 透明度
     */
    private void renderPointBoundary(GuiGraphics guiGraphics, CapturePoint point, MapViewport viewport) {
        // 计算据点边界坐标
        int minX = Math.min(point.getPos1().getX(), point.getPos2().getX());
        int maxX = Math.max(point.getPos1().getX(), point.getPos2().getX());
        int minZ = Math.min(point.getPos1().getZ(), point.getPos2().getZ());
        int maxZ = Math.max(point.getPos1().getZ(), point.getPos2().getZ());

        if (maxX < viewport.viewMinX || minX > viewport.viewMaxX
                || maxZ < viewport.viewMinZ || minZ > viewport.viewMaxZ) {
            return;
        }

        int leftX = Mth.clamp(viewport.screenX(minX), viewport.left, viewport.right() - 1);
        int rightX = Mth.clamp(viewport.screenX(maxX), viewport.left, viewport.right() - 1);
        int topY = Mth.clamp(viewport.screenY(minZ), viewport.top, viewport.bottom() - 1);
        int bottomY = Mth.clamp(viewport.screenY(maxZ), viewport.top, viewport.bottom() - 1);

        // 根据据点状态获取颜色
        int boundaryColor = (getStatusColor(point) & 0x80FFFFFF); // 半透明

        if (leftX > rightX) {
            int tmp = leftX;
            leftX = rightX;
            rightX = tmp;
        }
        if (topY > bottomY) {
            int tmp = topY;
            topY = bottomY;
            bottomY = tmp;
        }

        if (leftX < rightX) {
            guiGraphics.fill(leftX, topY, rightX + 1, topY + 1, boundaryColor);
            guiGraphics.fill(leftX, bottomY, rightX + 1, bottomY + 1, boundaryColor);
        }
        if (topY < bottomY) {
            guiGraphics.fill(leftX, topY, leftX + 1, bottomY + 1, boundaryColor);
            guiGraphics.fill(rightX, topY, rightX + 1, bottomY + 1, boundaryColor);
        }
    }

    private MapViewport createViewport(TacticalMapJsonConfig config,
                                       TacticalMapJsonConfig.TacticalMapBounds bounds,
                                       double playerX,
                                       double playerZ,
                                       int mapLeft,
                                       int mapTop,
                                       int mapWidth,
                                       int mapHeight,
                                       int titleHeight) {
        int safeTitleHeight = Mth.clamp(titleHeight, 0, Math.max(0, mapHeight - 1));
        int availableHeight = Math.max(1, mapHeight - safeTitleHeight);
        // 视口矩形 = 整个地图框：不再按地图长宽比做 contain 居中适配，放大后地图可
        // 超出画幅填满整个框；最小缩放（整图）时靠统一的 X/Z 比例留白，无拉伸压缩。
        int width = Math.max(1, mapWidth);
        int height = Math.max(1, availableHeight);
        int left = mapLeft;
        int top = mapTop + safeTitleHeight;
        // 用实际内容矩形（剔除标题）的纵横比作为缩放比例，杜绝拉伸/压缩。
        contentAspectK = (double) height / width;

        ensureVisibleSpan(config, bounds);
        double[] span = getViewportSpan(bounds);
        double centerX;
        double centerZ;
        if (draggingMap || customMapCenter) {
            centerX = draggedCenterX;
            centerZ = draggedCenterZ;
        } else {
            double[] autoCenter = chooseAutoViewportCenter(playerX, playerZ, bounds, span[0], span[1]);
            centerX = autoCenter[0];
            centerZ = autoCenter[1];
        }
        double[] clamped = clampViewportCenter(centerX, centerZ, visibleWorldSpan, bounds);
        if (draggingMap || customMapCenter) {
            draggedCenterX = clamped[0];
            draggedCenterZ = clamped[1];
        }

        return new MapViewport(left, top, width, height, clamped[0], clamped[1], span[0], span[1], bounds);
    }

    private TacticalMapJsonConfig.TacticalMapBounds getEffectiveBounds(TacticalMapJsonConfig config,
                                                                       TacticalMapJsonConfig.TacticalMapBounds configuredBounds,
                                                                       LocalPlayer player) {
        return configuredBounds;
    }

    private double[] chooseAutoViewportCenter(double playerX,
                                             double playerZ,
                                             TacticalMapJsonConfig.TacticalMapBounds bounds,
                                             double spanX,
                                             double spanZ) {
        double[] playerCenter = clampViewportCenter(playerX, playerZ, visibleWorldSpan, bounds);
        return playerCenter;
    }

    private boolean containsAnyMarker(double centerX,
                                      double centerZ,
                                      double spanX,
                                      double spanZ,
                                      TacticalMapJsonConfig.TacticalMapBounds bounds,
                                      List<MarkerCenter> markers) {
        double minX = centerX - spanX / 2.0D;
        double maxX = centerX + spanX / 2.0D;
        double minZ = centerZ - spanZ / 2.0D;
        double maxZ = centerZ + spanZ / 2.0D;
        for (MarkerCenter marker : markers) {
            if (bounds.contains(marker.x, marker.z)
                    && marker.x >= minX && marker.x <= maxX
                    && marker.z >= minZ && marker.z <= maxZ) {
                return true;
            }
        }
        return false;
    }

    private MarkerCenter findNearestMarker(double x,
                                           double z,
                                           TacticalMapJsonConfig.TacticalMapBounds bounds,
                                           List<MarkerCenter> markers) {
        MarkerCenter nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (MarkerCenter marker : markers) {
            if (!bounds.contains(marker.x, marker.z)) {
                continue;
            }
            double dx = marker.x - x;
            double dz = marker.z - z;
            double distance = dx * dx + dz * dz;
            if (distance < nearestDistance) {
                nearest = marker;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private List<MarkerCenter> collectSyncedMarkerCenters(LocalPlayer player, boolean includePlayers) {
        List<MarkerCenter> markers = new ArrayList<>();
        String localTeam = EspetroTeamBridge.getPlayerTeam(player);
        for (SyncBastionsMessage.BaseInfo base : visibleBases) {
            if (!isVisibleTeamMarker(localTeam, base.getTeam())) {
                continue;
            }
            BlockPos pos = base.getPos();
            addMarkerCenter(markers, pos.getX(), pos.getZ());
        }

        for (SyncBastionsMessage.BastionInfo bastion : visibleBastions) {
            if (!isVisibleTeamMarker(localTeam, bastion.getTeam())) {
                continue;
            }
            BlockPos pos = bastion.getPos();
            addMarkerCenter(markers, pos.getX(), pos.getZ());
        }

        for (CapturePoint point : allPoints) {
            addMarkerCenter(markers,
                (point.getPos1().getX() + point.getPos2().getX()) / 2.0D,
                (point.getPos1().getZ() + point.getPos2().getZ()) / 2.0D);
        }

        for (TacticalMarker marker : visibleTacticalMarkers) {
            if (EspetroTeamBridge.canShareMapClient(localTeam, marker.team())
                    && getTacticalMarkerOpacity(marker) > 0.0F) {
                addMarkerCenter(markers, marker.x(), marker.z());
            }
        }

        if (!includePlayers) {
            return markers;
        }

        for (Map.Entry<UUID, com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition> entry
                : syncedPlayerPositions.entrySet()) {
            if (entry.getKey().equals(player.getUUID())) {
                continue;
            }
            com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition pos = entry.getValue();
            if (!EspetroTeamBridge.canShareMapClient(localTeam, pos.getTeamName())) {
                continue;
            }
            addMarkerCenter(markers, pos.getX(), pos.getZ());
        }
        return markers;
    }

    private boolean isVisibleTeamMarker(String localTeam, String markerTeam) {
        String canonicalMarkerTeam = EspetroTeamBridge.canonicalizeTeamName(markerTeam);
        if (canonicalMarkerTeam == null) {
            return true;
        }
        return EspetroTeamBridge.isSameTeam(localTeam, canonicalMarkerTeam);
    }

    private void addMarkerCenter(List<MarkerCenter> markers, double x, double z) {
        if (Double.isFinite(x) && Double.isFinite(z)) {
            markers.add(new MarkerCenter(x, z));
        }
    }

    private double[] getViewportSpan(TacticalMapJsonConfig.TacticalMapBounds bounds) {
        return getViewportSpan(bounds, visibleWorldSpan);
    }

    private double[] getViewportSpan(TacticalMapJsonConfig.TacticalMapBounds bounds, double span) {
        // 采用「地图框」的纵横比：spanZ = spanX * (boxH/boxW)，使 scaleX == scaleZ 恒定，
        // 不因框的长宽比而拉伸/压缩地图。
        double k = getEmbeddedViewportAspectRatio();
        return new double[] {span, span * k};
    }

    /**
     * 嵌入式地图（部署/小地图）视口的纵横比 = 地图框高/宽（boxH/boxW）。
     * 保证 X/Z 缩放一致、无变形；无嵌入式框时退回 1（按正方形处理）。
     */
    private double getEmbeddedViewportAspectRatio() {
        // 优先使用最近渲染帧的实际内容矩形比例（剔除标题），保证 scaleX==scaleZ。
        if (contentAspectK > 0.0D) {
            return contentAspectK;
        }
        if (lastEmbeddedMapWidth > 0 && lastEmbeddedMapHeight > 0) {
            return (double) lastEmbeddedMapHeight / lastEmbeddedMapWidth;
        }
        return 1.0D;
    }

    /**
     * 最小（整图）缩放对应的 span：在框纵横比 k 下，要看到整张地图需满足
     * spanX >= 地图宽 且 spanX * k >= 地图高。
     */
    private double wholeMapSpan(TacticalMapJsonConfig.TacticalMapBounds bounds) {
        double k = Math.max(0.001D, getEmbeddedViewportAspectRatio());
        return Math.max(bounds.width(), bounds.height() / k);
    }

    private double getMapDisplayAspectRatio(TacticalMapJsonConfig.TacticalMapBounds bounds) {
        return Math.max(0.1D, Math.min(10.0D, bounds.aspectRatio()));
    }

    private void handleMapDrag(MapViewport viewport, TacticalMapJsonConfig.TacticalMapBounds bounds) {
        Minecraft mc = Minecraft.getInstance();
        long window = mc.getWindow().getWindow();
        boolean leftPressed = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        double mouseX = getGuiMouseX(mc);
        double mouseY = getGuiMouseY(mc);
        boolean insideMap = viewport.containsScreen(mouseX, mouseY);
        boolean insideRecenterButton = isInsideLastRecenterButton(mouseX, mouseY);

        if (suppressMapDragUntilRelease) {
            draggingMap = false;
            if (!leftPressed) {
                suppressMapDragUntilRelease = false;
            }
            return;
        }

        if (leftPressed && insideRecenterButton && !draggingMap) {
            return;
        }

        if (leftPressed && insideMap && !draggingMap) {
            draggingMap = true;
            dragStartMouseX = mouseX;
            dragStartMouseY = mouseY;
            dragStartCenterX = viewport.centerX;
            dragStartCenterZ = viewport.centerZ;
            draggedCenterX = viewport.centerX;
            draggedCenterZ = viewport.centerZ;
            customMapCenter = true;
        }

        if (!leftPressed) {
            draggingMap = false;
            return;
        }

        if (draggingMap) {
            double dx = mouseX - dragStartMouseX;
            double dy = mouseY - dragStartMouseY;
            double[] clamped = clampViewportCenter(
                dragStartCenterX - dx / viewport.scaleX,
                dragStartCenterZ - dy / viewport.scaleZ,
                visibleWorldSpan,
                bounds
            );
            draggedCenterX = clamped[0];
            draggedCenterZ = clamped[1];
        }
    }

    private double getGuiMouseX(Minecraft mc) {
        return mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
    }

    private double getGuiMouseY(Minecraft mc) {
        return mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();
    }

    private boolean isInsideLastEmbeddedMap(double mouseX, double mouseY) {
        return lastEmbeddedMapLeft != Integer.MIN_VALUE
            && Minecraft.getInstance().screen == lastEmbeddedMapScreen
            && System.currentTimeMillis() - lastEmbeddedMapRenderMs <= 1000L
            && lastEmbeddedMapWidth > 0
            && lastEmbeddedMapHeight > 0
            && mouseX >= lastEmbeddedMapLeft
            && mouseX <= lastEmbeddedMapLeft + lastEmbeddedMapWidth
            && mouseY >= lastEmbeddedMapTop
            && mouseY <= lastEmbeddedMapTop + lastEmbeddedMapHeight;
    }

    private boolean isInsideLastRecenterButton(double mouseX, double mouseY) {
        return lastRecenterButtonLeft != Integer.MIN_VALUE
            && isInsideLastEmbeddedMap(mouseX, mouseY)
            && lastRecenterButtonWidth > 0
            && lastRecenterButtonHeight > 0
            && mouseX >= lastRecenterButtonLeft
            && mouseX <= lastRecenterButtonLeft + lastRecenterButtonWidth
            && mouseY >= lastRecenterButtonTop
            && mouseY <= lastRecenterButtonTop + lastRecenterButtonHeight;
    }

    private double[] clampViewportCenter(double centerX, double centerZ, double span,
                                         TacticalMapJsonConfig.TacticalMapBounds bounds) {
        double[] viewportSpan = getViewportSpan(bounds, span);
        double spanX = viewportSpan[0];
        double spanZ = viewportSpan[1];

        double halfX = spanX / 2.0D;
        double halfZ = spanZ / 2.0D;
        double minCenterX = bounds.minX + halfX;
        double maxCenterX = bounds.maxX - halfX;
        double minCenterZ = bounds.minZ + halfZ;
        double maxCenterZ = bounds.maxZ - halfZ;

        if (minCenterX > maxCenterX) {
            centerX = bounds.centerX();
        } else {
            centerX = Mth.clamp(centerX, minCenterX, maxCenterX);
        }
        if (minCenterZ > maxCenterZ) {
            centerZ = bounds.centerZ();
        } else {
            centerZ = Mth.clamp(centerZ, minCenterZ, maxCenterZ);
        }
        return new double[] {centerX, centerZ};
    }

    private void renderMapBackground(GuiGraphics guiGraphics, MapViewport viewport) {
        renderConfiguredBackground(guiGraphics, viewport);
        guiGraphics.fill(viewport.left, viewport.top, viewport.right(), viewport.bottom(), 0x22000000);
    }

    private void renderConfiguredBackground(GuiGraphics guiGraphics, MapViewport viewport) {
        ClientTacticalMapTileCache cache = ClientTacticalMapTileCache.get();
        cache.drainUploadQueue(4, 6_000_000L);
        TacticalMapPyramidLayout layout = cache.layout();
        resetMapBlitColor(guiGraphics);
        guiGraphics.fill(viewport.left, viewport.top, viewport.right(), viewport.bottom(),
            MAP_BACKGROUND_FALLBACK_COLOR);
        if (layout == null) {
            mapLodPlanner.reset();
            cache.requestCurrentPreview();
            return;
        }

        double minX = (viewport.viewMinX - viewport.bounds.minX) / viewport.bounds.width();
        double maxX = (viewport.viewMaxX - viewport.bounds.minX) / viewport.bounds.width();
        double minY = (viewport.viewMinZ - viewport.bounds.minZ) / viewport.bounds.height();
        double maxY = (viewport.viewMaxZ - viewport.bounds.minZ) / viewport.bounds.height();
        lastViewMinX = minX;
        lastViewMinY = minY;
        lastViewMaxX = maxX;
        lastViewMaxY = maxY;
        lastViewScreenWidth = viewport.width;
        lastViewScreenHeight = viewport.height;
        TacticalMapLodPlanner.Plan plan = mapLodPlanner.planCached(
            layout,
            TacticalMapConfig.mapImageQuality.get(),
            new TacticalMapLodPlanner.Viewport(
                minX, minY, maxX, maxY, viewport.width, viewport.height),
            System.currentTimeMillis(),
            cache.textureBudgetBytes(),
            cache.descriptor().session(),
            cache.readinessRevision(),
            cache::tileState);
        // Rendering only publishes desire; client tick owns bounded network sends.
        cache.updateDesired(plan.desiredTiles());
        TacticalMapLodPlanner.Layer finestCovering = TacticalMapLayerPicker.finestCovering(
            layout, plan.layers(), cache::hasAll, minX, minY, maxX, maxY);
        if (finestCovering != null
            && blitLayer(guiGraphics, viewport, cache, layout, finestCovering)) {
            return;
        }

        // Nothing complete covers the view yet: one preview, never a mixed LOD.
        int previewLevel = layout.maxLevel();
        ClientTacticalMapTileCache.TextureEntry preview =
            cache.texture(previewLevel, 0, 0);
        if (preview == null) {
            cache.requestCurrentPreview();
        } else {
            renderTile(guiGraphics, viewport, layout, previewLevel, 0, 0, preview);
        }
    }

    private boolean blitLayer(GuiGraphics graphics, MapViewport viewport,
                              ClientTacticalMapTileCache cache,
                              TacticalMapPyramidLayout layout,
                              TacticalMapLodPlanner.Layer layer) {
        ClientTacticalMapTileCache.LayerAtlas atlas =
            cache.composeLayer(layer.level(), layer.visibleTiles());
        if (atlas != null) {
            TacticalMapTileScreenMath.IntRect dest = projectPixels(
                viewport, layout, layer.level(), atlas.spec().pixels());
            if (dest.isEmpty()) {
                return false;
            }
            blitTexture(graphics, atlas.texture(), dest, layer.level(), layout.maxLevel());
            return true;
        }
        for (TacticalMapPyramidLayout.TileCoordinate tile : layer.visibleTiles()) {
            ClientTacticalMapTileCache.TextureEntry texture =
                cache.texture(tile.level(), tile.x(), tile.y());
            if (texture == null) {
                return false;
            }
            renderTile(graphics, viewport, layout, tile.level(), tile.x(), tile.y(), texture);
        }
        return true;
    }

    private void renderTile(GuiGraphics graphics, MapViewport viewport,
                            TacticalMapPyramidLayout layout,
                            int level, int tileX, int tileY,
                            ClientTacticalMapTileCache.TextureEntry texture) {
        if (!layout.isValid(level, tileX, tileY)
            || texture.width() != layout.tileWidth(level, tileX)
            || texture.height() != layout.tileHeight(level, tileY)) {
            return;
        }
        TacticalMapTileScreenMath.IntRect dest = projectPixels(
            viewport, layout, level, TacticalMapTileScreenMath.tilePixels(layout, level, tileX, tileY));
        if (dest.isEmpty()) {
            return;
        }
        blitTexture(graphics, texture, dest, level, layout.maxLevel());
    }

    private TacticalMapTileScreenMath.IntRect projectPixels(
            MapViewport viewport, TacticalMapPyramidLayout layout,
            int level, TacticalMapTileScreenMath.PixelRect pixels) {
        return TacticalMapTileScreenMath.project(
            pixels, layout.levelWidth(level), layout.levelHeight(level),
            viewport.bounds.minX, viewport.bounds.minZ,
            viewport.bounds.width(), viewport.bounds.height(),
            viewport.viewMinX, viewport.viewMinZ,
            viewport.scaleX, viewport.scaleZ,
            viewport.left, viewport.top);
    }

    private void blitTexture(GuiGraphics graphics,
                             ClientTacticalMapTileCache.TextureEntry texture,
                             TacticalMapTileScreenMath.IntRect dest,
                             int level, int maximumLevel) {
        resetMapBlitColor(graphics);
        RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture.gpuId());
        texture.prepareFiltering(level, maximumLevel,
            dest.width() / (double) texture.width(),
            dest.height() / (double) texture.height());
        TacticalMapTileScreenMath.BlitUv uv =
            TacticalMapTileScreenMath.insetUv(texture.width(), texture.height());
        graphics.blit(texture.location(), dest.left(), dest.top(),
            dest.width(), dest.height(),
            uv.uOffset(), uv.vOffset(), uv.uWidth(), uv.vHeight(),
            uv.textureWidth(), uv.textureHeight());
        resetMapBlitColor(graphics);
    }

    private static void resetMapBlitColor(GuiGraphics graphics) {
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * 使用原版地图玩家标识（map_icons.png / {@link MapDecoration.Type#PLAYER}）。
     * <p>
     * 朝向：贴图尖端默认朝屏幕上方（-Y）。MC 的 yaw=0 为南方（+Z，地图下方），
     * 因此旋转角为 {@code yaw + 180}，与历史正确实现及原版地图观感一致。
     * 颜色通过 shader tint 乘到白底图标上（小队/指挥官色）。
     */
    private void renderMapPlayerIcon(GuiGraphics guiGraphics, double centerX, double centerY,
                                     float yaw, int size, int color) {
        MapDecoration.Type type = MapDecoration.Type.PLAYER;
        int icon = type.getIcon();
        int u = (icon % 16) * 8;
        int v = (icon / 16) * 8;
        float scale = Mth.clamp(size, 6, 28) / 8.0F;

        int argb = color;
        if (((argb >>> 24) & 0xFF) < 8) {
            argb |= 0xFF000000;
        }
        float red = ((argb >> 16) & 0xFF) / 255.0F;
        float green = ((argb >> 8) & 0xFF) / 255.0F;
        float blue = (argb & 0xFF) / 255.0F;
        float alpha = ((argb >>> 24) & 0xFF) / 255.0F;

        guiGraphics.pose().pushPose();
        try {
            guiGraphics.pose().translate(centerX, centerY, 200.0F);
            // 关键：原先缺 +180 会导致朝向与实际面对方向相反
            guiGraphics.pose().mulPose(Axis.ZP.rotationDegrees(yaw + 180.0F));
            guiGraphics.pose().scale(scale, scale, 1.0F);
            RenderSystem.setShaderColor(red, green, blue, alpha);
            guiGraphics.blit(VANILLA_MAP_ICONS, -4, -4, 8, 8,
                (float) u, (float) v, 8, 8, 128, 128);
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            guiGraphics.pose().popPose();
        }
    }

    private void renderTacticalMarkerIcon(GuiGraphics guiGraphics, double x, double y,
                                          TacticalMarkerType type) {
        renderTacticalMarkerIcon(guiGraphics, x, y, type, type.getColor());
    }

    private void renderTacticalMarkerIcon(GuiGraphics guiGraphics, double x, double y,
                                          TacticalMarkerType type, int color) {
        // 与主基地/兵站共用 blitMapIcon：size/2 为半宽，避免原先 half=SIZE 导致偏大一倍。
        blitMapIcon(guiGraphics, x, y, TACTICAL_MARKER_SIZE, mapTextureForMarkerType(type), color);
    }

    private static ResourceLocation mapTextureForMarkerType(TacticalMarkerType type) {
        return com.example.espoints.tactical.TacticalMarkerIcons.textureFor(type);
    }

    private void drawClippedLine(GuiGraphics guiGraphics, double x1, double y1, double x2, double y2,
                                 int color, MapViewport viewport) {
        double minX = viewport.left;
        double minY = viewport.top;
        double maxX = viewport.right() - 1;
        double maxY = viewport.bottom() - 1;

        int out1 = computeOutCode(x1, y1, minX, minY, maxX, maxY);
        int out2 = computeOutCode(x2, y2, minX, minY, maxX, maxY);

        int guard = 0;
        while (guard++ < 8) {
            if ((out1 | out2) == 0) {
                drawSmoothLine(guiGraphics, x1, y1, x2, y2, color);
                return;
            }
            if ((out1 & out2) != 0) {
                return;
            }

            int out = out1 != 0 ? out1 : out2;
            double x = 0.0D;
            double y = 0.0D;

            if ((out & 8) != 0) {
                if (y2 == y1) {
                    return;
                }
                x = x1 + (x2 - x1) * (maxY - y1) / (y2 - y1);
                y = maxY;
            } else if ((out & 4) != 0) {
                if (y2 == y1) {
                    return;
                }
                x = x1 + (x2 - x1) * (minY - y1) / (y2 - y1);
                y = minY;
            } else if ((out & 2) != 0) {
                if (x2 == x1) {
                    return;
                }
                y = y1 + (y2 - y1) * (maxX - x1) / (x2 - x1);
                x = maxX;
            } else if ((out & 1) != 0) {
                if (x2 == x1) {
                    return;
                }
                y = y1 + (y2 - y1) * (minX - x1) / (x2 - x1);
                x = minX;
            }

            if (out == out1) {
                x1 = x;
                y1 = y;
                out1 = computeOutCode(x1, y1, minX, minY, maxX, maxY);
            } else {
                x2 = x;
                y2 = y;
                out2 = computeOutCode(x2, y2, minX, minY, maxX, maxY);
            }
        }
    }

    private int computeOutCode(double x, double y, double minX, double minY, double maxX, double maxY) {
        int code = 0;
        if (x < minX) {
            code |= 1;
        } else if (x > maxX) {
            code |= 2;
        }
        if (y < minY) {
            code |= 4;
        } else if (y > maxY) {
            code |= 8;
        }
        return code;
    }

    private void drawSmoothLine(GuiGraphics guiGraphics, double x1, double y1, double x2, double y2, int color) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double length = Math.hypot(dx, dy);
        if (length < 0.5D) {
            int x = (int) Math.round(x1);
            int y = (int) Math.round(y1);
            guiGraphics.fill(x, y, x + 1, y + 1, color);
            return;
        }

        guiGraphics.pose().pushPose();
        try {
            guiGraphics.pose().translate(x1, y1, 0.0D);
            guiGraphics.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
            guiGraphics.fill(0, 0, Math.max(1, (int) Math.ceil(length)), 1, color);
        } finally {
            guiGraphics.pose().popPose();
        }
    }

    private void resetVisibleSpan(TacticalMapJsonConfig config) {
        TacticalMapJsonConfig.TacticalMapBounds bounds = getCurrentBounds(config);
        visibleWorldSpan = wholeMapSpan(bounds);
        targetWorldSpan = visibleWorldSpan;
    }

    private void ensureVisibleSpan(TacticalMapJsonConfig config, TacticalMapJsonConfig.TacticalMapBounds bounds) {
        double min = config.getMinimumRange(bounds);
        if (visibleWorldSpan <= 0.0D || Double.isNaN(visibleWorldSpan)) {
            visibleWorldSpan = wholeMapSpan(bounds);
        }
        // 上界为「整图可见」跨度：放大（span 减小）可自由超过旧 bounds.size()，缩小（看全图）停在此。
        visibleWorldSpan = Mth.clamp(visibleWorldSpan, min, wholeMapSpan(bounds));
        targetWorldSpan = targetWorldSpan <= 0.0D || Double.isNaN(targetWorldSpan)
            ? visibleWorldSpan : Mth.clamp(targetWorldSpan, min, wholeMapSpan(bounds));
    }

    private void preserveCustomViewportCenter(TacticalMapJsonConfig.TacticalMapBounds bounds) {
        if (!customMapCenter && !draggingMap) {
            return;
        }

        double[] clamped = clampViewportCenter(draggedCenterX, draggedCenterZ, visibleWorldSpan, bounds);
        draggedCenterX = clamped[0];
        draggedCenterZ = clamped[1];
        customMapCenter = true;
    }

    private String getRangeText() {
        TacticalMapJsonConfig config = TacticalMapJsonConfig.getInstance();
        TacticalMapJsonConfig.TacticalMapBounds bounds = getCurrentBounds(config);
        ensureVisibleSpan(config, bounds);
        return "范围:" + Math.round(visibleWorldSpan);
    }

    private TacticalMapJsonConfig.TacticalMapBounds getCurrentBounds(TacticalMapJsonConfig config) {
        return config.getBounds();
    }

    private void beginMarkerHover(boolean allowMouseInteraction, MapViewport viewport) {
        hoveredMapMarker = null;
        hoveredMapMarkerDistanceSquared = Double.MAX_VALUE;
        markerHoverEnabled = false;
        if (!allowMouseInteraction || markerWheel.active()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        markerHoverMouseX = getGuiMouseX(minecraft);
        markerHoverMouseY = getGuiMouseY(minecraft);
        markerHoverEnabled = viewport.containsScreen(markerHoverMouseX, markerHoverMouseY);
    }

    private void considerMarkerHover(double screenX, double screenY, int markerSize,
                                     double worldX, double worldZ) {
        considerMarkerHover(screenX, screenY, markerSize, worldX, worldZ, null);
    }

    private void considerMarkerHover(double screenX, double screenY, int markerSize,
                                     double worldX, double worldZ, UUID playerId) {
        if (!markerHoverEnabled) {
            return;
        }

        int hitRadius = Math.max(6, markerSize / 2 + 3);
        double dx = markerHoverMouseX - screenX;
        double dy = markerHoverMouseY - screenY;
        double distanceSquared = dx * dx + dy * dy;
        if (distanceSquared > hitRadius * hitRadius
                || distanceSquared >= hoveredMapMarkerDistanceSquared) {
            return;
        }

        hoveredMapMarkerDistanceSquared = distanceSquared;
        hoveredMapMarker = new HoveredMapMarker(
            Mth.floor(worldX), Mth.floor(worldZ), playerId);
    }

    private void renderHoveredMarkerCoordinates(GuiGraphics guiGraphics, MapViewport viewport) {
        if (hoveredMapMarker == null) {
            return;
        }

        var font = Minecraft.getInstance().font;
        float textScale = getMapTextScale();
        int padding = compactEmbeddedRendering ? 2 : 4;
        String coordinateText = "X: " + hoveredMapMarker.x + "  Z: " + hoveredMapMarker.z;
        int lineHeight = Math.max(1, Math.round(font.lineHeight * textScale));
        int lineGap = 2;
        int iconSize = lineHeight;

        // 悬停到己方玩家图标时，附加一行「小队序号 + 火力组 + 职业图标 + 名字」。
        PlayerHoverTag tag = hoveredPlayerTag();
        int prefixWidth = tag == null ? 0 : Math.round(font.width(tag.prefix()) * textScale);
        int nameWidth = tag == null ? 0 : Math.round(font.width(tag.name()) * textScale);
        int lineTwoWidth = tag == null ? 0
            : prefixWidth + (tag.icon() != null ? iconSize + 2 : 0) + nameWidth;
        int contentWidth = Math.max(Math.round(font.width(coordinateText) * textScale), lineTwoWidth);
        int contentHeight = lineHeight + (tag == null ? 0 : lineHeight + lineGap);
        int tooltipWidth = contentWidth + padding * 2;
        int tooltipHeight = contentHeight + padding * 2;
        int minX = viewport.left;
        int maxX = Math.max(minX, viewport.right() - tooltipWidth);
        int minY = viewport.top;
        int maxY = Math.max(minY, viewport.bottom() - tooltipHeight);

        int tooltipX = Mth.clamp((int) Math.round(markerHoverMouseX) + 10, minX, maxX);
        int tooltipY = Mth.clamp((int) Math.round(markerHoverMouseY) + 10, minY, maxY);
        guiGraphics.fill(tooltipX, tooltipY, tooltipX + tooltipWidth, tooltipY + tooltipHeight, 0xEE101018);
        guiGraphics.renderOutline(tooltipX, tooltipY, tooltipWidth, tooltipHeight, 0xFFE0E0E0);
        drawMapText(guiGraphics, coordinateText, tooltipX + padding, tooltipY + padding, 0xFFFFFFFF);
        if (tag == null) {
            return;
        }

        int cursor = tooltipX + padding;
        int lineY = tooltipY + padding + lineHeight + lineGap;
        if (!tag.prefix().isEmpty()) {
            drawMapText(guiGraphics, tag.prefix(), cursor, lineY, 0xFFFFD24A);
            cursor += prefixWidth;
        }
        if (tag.icon() != null) {
            guiGraphics.blit(tag.icon(), cursor, lineY, 0.0F, 0.0F,
                iconSize, iconSize, iconSize, iconSize);
            cursor += iconSize + 2;
        }
        drawMapText(guiGraphics, tag.name(), cursor, lineY, 0xFFE8E8E8);
    }

    /** 悬停到的己方玩家图标信息：`prefix` 为「小队序号 + 火力组」，例如 `2A `。 */
    private PlayerHoverTag hoveredPlayerTag() {
        if (hoveredMapMarker == null || hoveredMapMarker.playerId == null) {
            return null;
        }
        com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition position =
            syncedPlayerPositions.get(hoveredMapMarker.playerId);
        if (position == null || position.getName().isEmpty()) {
            return null;
        }
        StringBuilder prefix = new StringBuilder();
        if (position.getSquadDisplayId() > 0) {
            prefix.append(position.getSquadDisplayId());
        }
        prefix.append(switch (position.getFireteam()) {
            case 0 -> "A";
            case 1 -> "B";
            case 2 -> "C";
            default -> "";
        });
        if (prefix.length() > 0) {
            prefix.append(' ');
        }
        return new PlayerHoverTag(prefix.toString(),
            resolveClassIcon(position.getClassIcon()), position.getName());
    }

    /** 职业图标短名 → `espetro:textures/gui/roles/<slug>.png`；缺失时返回 null（不画图标）。 */
    private static ResourceLocation resolveClassIcon(String slug) {
        if (slug == null || slug.isEmpty()) {
            return null;
        }
        return CLASS_ICON_CACHE.computeIfAbsent(slug, key -> {
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            if (resources == null) {
                return Optional.empty();
            }
            ResourceLocation id =
                new ResourceLocation("espetro", "textures/gui/roles/" + key + ".png");
            return resources.getResource(id).isPresent() ? Optional.of(id) : Optional.empty();
        }).orElse(null);
    }

    private void renderSelectedDeploymentFrame(GuiGraphics guiGraphics, MapViewport viewport) {
        if (!hasSelectedDeploymentPoint
                || !viewport.containsWorld(selectedDeploymentX, selectedDeploymentZ)) {
            return;
        }

        double x = viewport.screenXd(selectedDeploymentX);
        double y = viewport.screenYd(selectedDeploymentZ);
        float progress = getSelectedDeploymentAnimationProgress();
        int frameSize = Math.round(Mth.lerp(progress,
            (float) SELECTED_DEPLOYMENT_FRAME_SIZE,
            (float) SELECTED_DEPLOYMENT_FRAME_MAX_SIZE));
        int half = frameSize / 2;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0.0D);
        try {
            guiGraphics.renderOutline(-half, -half, frameSize, frameSize, 0xFFFFFFFF);
            guiGraphics.renderOutline(-half + 1, -half + 1, frameSize - 2, frameSize - 2, 0xFFFFFFFF);
        } finally {
            guiGraphics.pose().popPose();
        }
        considerMarkerHover(x, y, frameSize,
            selectedDeploymentX, selectedDeploymentZ);
    }

    private float getSelectedDeploymentScale(double worldX, double worldZ) {
        if (!hasSelectedDeploymentPoint) {
            return 1.0F;
        }

        double dx = worldX - selectedDeploymentX;
        double dz = worldZ - selectedDeploymentZ;
        if (dx * dx + dz * dz > SELECTED_DEPLOYMENT_MATCH_DISTANCE_SQUARED) {
            return 1.0F;
        }

        return 1.0F + 0.35F * getSelectedDeploymentAnimationProgress();
    }

    private float getSelectedDeploymentAnimationProgress() {
        long now = System.currentTimeMillis();
        float progress = selectedDeploymentAnimationStartedAt <= 0L
            ? 1.0F
            : Mth.clamp((now - selectedDeploymentAnimationStartedAt)
                / (float) SELECTED_DEPLOYMENT_ANIMATION_MS, 0.0F, 1.0F);
        return progress * progress * (3.0F - 2.0F * progress);
    }

    /** 悬停提示第二行的内容：`prefix` 形如 `2A `，`icon` 可为 null。 */
    private record PlayerHoverTag(String prefix, ResourceLocation icon, String name) {
    }

    private static final class HoveredMapMarker {
        private final int x;
        private final int z;
        /** 悬停到玩家图标时记录玩家 UUID，用于在坐标下多显示一行身份信息；其它标记为 null。 */
        private final UUID playerId;

        private HoveredMapMarker(int x, int z) {
            this(x, z, null);
        }

        private HoveredMapMarker(int x, int z, UUID playerId) {
            this.x = x;
            this.z = z;
            this.playerId = playerId;
        }
    }

    /**
     * 战术地图上的实体位置：乘车时取根载具，步行时取自身。
     */
    private static Entity getMapRenderBody(Entity entity) {
        Entity root = entity.getRootVehicle();
        return root != null ? root : entity;
    }

    private static final class SmoothedPlayerMarker {
        private double fromX;
        private double fromZ;
        private float fromYaw;
        private double targetX;
        private double targetZ;
        private float targetYaw;
        private double renderX;
        private double renderZ;
        private float renderYaw;
        private double velocityX;
        private double velocityZ;
        private long interpolationStartedAt;
        private long interpolationDurationMs;
        private long lastUpdateAt;

        private SmoothedPlayerMarker(
                com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition position,
                long now) {
            snapTo(position, now);
        }

        private void updateTarget(
                com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition position,
                long now) {
            sample(now);
            double dx = position.getX() - renderX;
            double dz = position.getZ() - renderZ;
            if (dx * dx + dz * dz >= PLAYER_TELEPORT_DISTANCE_SQUARED) {
                snapTo(position, now);
                return;
            }

            long elapsedMs = Math.max(1L, now - lastUpdateAt);
            // 用上一目标到新采样估算速度，供插值结束后短时外推，避免到点冻结。
            double sampleDx = position.getX() - targetX;
            double sampleDz = position.getZ() - targetZ;
            velocityX = sampleDx / elapsedMs;
            velocityZ = sampleDz / elapsedMs;

            fromX = renderX;
            fromZ = renderZ;
            fromYaw = renderYaw;
            targetX = position.getX();
            targetZ = position.getZ();
            targetYaw = position.getYaw();
            interpolationStartedAt = now;
            long intervalMs = Math.max(MIN_PLAYER_INTERPOLATION_MS,
                Math.min(MAX_PLAYER_INTERPOLATION_MS, elapsedMs + PLAYER_INTERPOLATION_BUFFER_MS));
            interpolationDurationMs = intervalMs;
            lastUpdateAt = now;
        }

        private void sample(long now) {
            if (interpolationDurationMs <= 0L) {
                renderX = targetX;
                renderZ = targetZ;
                renderYaw = targetYaw;
                return;
            }

            long elapsed = now - interpolationStartedAt;
            if (elapsed <= interpolationDurationMs) {
                double progress = Mth.clamp(elapsed / (double) interpolationDurationMs, 0.0D, 1.0D);
                // 线性插值：高速载具下比 smoothstep 更匀速，减少“一顿一顿”。
                renderX = Mth.lerp(progress, fromX, targetX);
                renderZ = Mth.lerp(progress, fromZ, targetZ);
                renderYaw = fromYaw + (float) progress * Mth.wrapDegrees(targetYaw - fromYaw);
                return;
            }

            // 插值结束后短时 dead-reckoning：速度线性衰减，积分位移 = v*(t - t^2/(2T))
            long overshootMs = elapsed - interpolationDurationMs;
            if (overshootMs > MAX_PLAYER_EXTRAPOLATION_MS
                    || (velocityX == 0.0D && velocityZ == 0.0D)) {
                renderX = targetX;
                renderZ = targetZ;
                renderYaw = targetYaw;
                return;
            }

            double integratedMs = overshootMs - overshootMs * overshootMs
                / (2.0D * MAX_PLAYER_EXTRAPOLATION_MS);
            renderX = targetX + velocityX * integratedMs;
            renderZ = targetZ + velocityZ * integratedMs;
            renderYaw = targetYaw;
        }

        private void snapTo(
                com.example.espoints.network.SyncPlayerPositionsMessage.PlayerPosition position,
                long now) {
            fromX = targetX = renderX = position.getX();
            fromZ = targetZ = renderZ = position.getZ();
            fromYaw = targetYaw = renderYaw = position.getYaw();
            velocityX = 0.0D;
            velocityZ = 0.0D;
            interpolationStartedAt = now;
            interpolationDurationMs = 0L;
            lastUpdateAt = now;
        }
    }

    private static final class MarkerCenter {
        private final double x;
        private final double z;

        private MarkerCenter(double x, double z) {
            this.x = x;
            this.z = z;
        }
    }

    private Object labelFrameKey(MapViewport content, TacticalMapJsonConfig config) {
        TacticalMapViewportQuantizer.LabelKey exact = TacticalMapViewportQuantizer.labelKey(
            staticMapRevision, content.viewMinX, content.viewMinZ,
            content.viewMaxX, content.viewMaxZ, content.spanX, content.spanZ,
            content.width, content.height, compactEmbeddedRendering, config.showLabels);
        long now = System.currentTimeMillis();
        if (draggingMap && lastLabelFrameKey != null && now - lastLabelLayoutMs < 50L) {
            return lastLabelFrameKey;
        }
        lastLabelFrameKey = exact;
        lastLabelLayoutMs = now;
        return exact;
    }

    private static final class MapViewport {
        private final int left;
        private final int top;
        private final int width;
        private final int height;
        private final double centerX;
        private final double centerZ;
        private final double spanX;
        private final double spanZ;
        private final double viewMinX;
        private final double viewMinZ;
        private final double viewMaxX;
        private final double viewMaxZ;
        private final double scaleX;
        private final double scaleZ;
        private final TacticalMapJsonConfig.TacticalMapBounds bounds;

        private MapViewport(int left, int top, int width, int height, double centerX, double centerZ,
                            double spanX, double spanZ,
                            TacticalMapJsonConfig.TacticalMapBounds bounds) {
            this.left = left;
            this.top = top;
            this.width = width;
            this.height = height;
            this.centerX = centerX;
            this.centerZ = centerZ;
            this.spanX = spanX;
            this.spanZ = spanZ;
            this.bounds = bounds;
            this.viewMinX = centerX - spanX / 2.0D;
            this.viewMinZ = centerZ - spanZ / 2.0D;
            this.viewMaxX = centerX + spanX / 2.0D;
            this.viewMaxZ = centerZ + spanZ / 2.0D;
            this.scaleX = width / spanX;
            this.scaleZ = height / spanZ;
        }

        private int right() {
            return left + width;
        }

        private int bottom() {
            return top + height;
        }

        private boolean containsWorld(double x, double z) {
            return x >= viewMinX && x <= viewMaxX && z >= viewMinZ && z <= viewMaxZ;
        }

        private boolean containsScreen(double x, double y) {
            return x >= left && x <= right() && y >= top && y <= bottom();
        }

        private int screenX(double worldX) {
            return (int) Math.round(screenXd(worldX));
        }

        private int screenY(double worldZ) {
            return (int) Math.round(screenYd(worldZ));
        }

        private double screenXd(double worldX) {
            return left + (worldX - viewMinX) * scaleX;
        }

        private double screenYd(double worldZ) {
            return top + (worldZ - viewMinZ) * scaleZ;
        }

        private double worldX(double screenX) {
            return Mth.clamp(viewMinX + (screenX - left) / scaleX, viewMinX, viewMaxX);
        }

        private double worldZ(double screenY) {
            return Mth.clamp(viewMinZ + (screenY - top) / scaleZ, viewMinZ, viewMaxZ);
        }
    }

    /**
     * 根据显示状态获取对应颜色
     * @param point 据点对象
     * @param alpha 透明度
     * @return 对应的颜色值（ARGB格式）
     */
    private int getStatusColor(CapturePoint point) {
        DisplayState displayState = point.getDisplayState();
        int baseColor = 0;
        
        switch (displayState) {
            case NEUTRAL:
                baseColor = 0xFFAAAAAA; // 灰色 - 中立状态
                break;
                
            case CAPTURING_FLAG_SINGLE:
                baseColor = 0xFFFFFF00; // 黄色 - 单人升旗状态
                break;
                
            case CAPTURING_CONTESTED_MULTI:
                baseColor = 0xFFFF8000; // 橙色 - 争夺中升旗状态
                break;
                
            case CONTESTED_MULTI:
                baseColor = 0xFFFF8000; // 橙色 - 争夺状态
                break;
                
            case CAPTURING_DOWN:
                baseColor = 0xFFFF0000; // 红色 - 降旗状态
                break;
                
            case CAPTURED:
                // 检查当前玩家是否属于占领者
                if (isFriendlyCapture(point)) {
                    baseColor = 0xFF55FF55; // 绿色 - 友方占领
                } else {
                    baseColor = 0xFFFF5555; // 红色 - 敌方占领
                }
                break;
                
            default:
                baseColor = 0xFFAAAAAA; // 默认灰色
        }
        
        return baseColor;
    }
    
    /**
     * 渲染队伍玩家列表
     * @param guiGraphics GUI图形对象
     * @param mapLeft 地图左上角X坐标
     * @param mapTop 地图左上角Y坐标
     * @param mapWidth 地图宽度
     * @param mapHeight 地图高度
     * @param displayMode 地图显示模式
     */
    private void renderTeamPlayers(GuiGraphics guiGraphics, int mapLeft, int mapTop, int mapWidth, int mapHeight, MapDisplayMode displayMode) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer localPlayer = minecraft.player;
        if (localPlayer == null) {
            return;
        }
        
        String localTeam = EspetroTeamBridge.getPlayerTeam(localPlayer);
        if (localTeam == null) {
            return;
        }
        
        // 获取所有在线玩家
        List<net.minecraft.client.player.AbstractClientPlayer> allPlayers = minecraft.level.players();
        if (allPlayers.isEmpty()) {
            return;
        }
        
        // 创建玩家距离信息列表
        List<PlayerDistanceInfo> playerDistanceInfos = new ArrayList<>();
        
        // 计算每个玩家与本地玩家的距离
        for (net.minecraft.client.player.AbstractClientPlayer player : allPlayers) {
            if (!EspetroTeamBridge.isPlayerVisibleOnTacticalMap(player)) {
                continue;
            }
            if (!EspetroTeamBridge.canShareMapClient(localTeam, EspetroTeamBridge.getPlayerTeam(player))) {
                continue; // 只显示同队伍玩家
            }
            
            double distance = localPlayer.distanceTo(player);
            playerDistanceInfos.add(new PlayerDistanceInfo(player, distance));
        }
        
        // 排序玩家，优先显示自己，然后按距离排序
        playerDistanceInfos.sort((a, b) -> {
            // 优先显示本地玩家
            if (a.player == localPlayer) {
                return -1;
            }
            if (b.player == localPlayer) {
                return 1;
            }
            // 其他玩家按距离排序
            return Double.compare(a.distance, b.distance);
        });
        
        // 选择最多4个玩家（包含本地玩家）
        List<PlayerDistanceInfo> selectedPlayers =
            playerDistanceInfos.subList(0, Math.min(4, playerDistanceInfos.size()));
        
        // 计算显示位置
        int textX, textY;
        boolean isLeftSide = displayMode == MapDisplayMode.ALWAYS_VISIBLE_BOTTOM_LEFT || displayMode == MapDisplayMode.ALWAYS_VISIBLE_TOP_LEFT;
        
        if (isLeftSide) {
            // 迷你地图在左侧，玩家列表显示在右侧
            textX = mapLeft + mapWidth + 5;
        } else {
            // 迷你地图在右侧，玩家列表显示在左侧
            int maxNameWidth = 0;
            for (PlayerDistanceInfo info : selectedPlayers) {
                int nameWidth = minecraft.font.width(info.player.getName().getString());
                if (nameWidth > maxNameWidth) {
                    maxNameWidth = nameWidth;
                }
            }
            textX = mapLeft - maxNameWidth - 25;
        }
        
        // 垂直居中显示
        int totalHeight = selectedPlayers.size() * 12;
        textY = mapTop + (mapHeight - totalHeight) / 2;
        
        // 获取攻防队伍和颜色
        ClientBattleState manager = ClientBattleState.get();
        String attackerTeam = manager.attackerTeam();
        String defenderTeam = manager.defenderTeam();
        
        // 获取颜色配置
        String defenderHexColor = TacticalMapConfig.defenderProgressBarColor.get();
        String attackerHexColor = TacticalMapConfig.attackerProgressBarColor.get();
        int defenderColor = com.example.espoints.util.ModLogger.hexToColor(defenderHexColor, 0xFF0055FF);
        int attackerColor = com.example.espoints.util.ModLogger.hexToColor(attackerHexColor, 0xFFFF5500);
        
        // 渲染玩家列表
        for (PlayerDistanceInfo info : selectedPlayers) {
            // 根据玩家血量确定小方块颜色
            float health = info.player.getHealth();
            float maxHealth = info.player.getMaxHealth();
            float healthPercentage = health / maxHealth;
            int playerColor;
            
            if (healthPercentage >= 0.6f) {
                // 100%~60%: 绿色
                playerColor = 0xFF00FF00;
            } else if (healthPercentage >= 0.25f) {
                // 59%~25%: 黄色
                playerColor = 0xFFFFFF00;
            } else {
                // 低于25%: 红色
                playerColor = 0xFFFF0000;
            }
            
            // 渲染血量状态方块
            guiGraphics.fill(textX, textY + 2, textX + 8, textY + 10, playerColor);
            
            // 渲染玩家名称
            guiGraphics.drawString(
                minecraft.font,
                info.player.getName().getString(),
                textX + 12,
                textY,
                0xFFFFFFFF,
                false
            );
            
            // 下移到下一个玩家位置
            textY += 12;
        }
    }
    
    /**
     * 玩家距离信息类
     */
    private static class PlayerDistanceInfo {
        private final net.minecraft.client.player.AbstractClientPlayer player;
        private final double distance;
        
        public PlayerDistanceInfo(net.minecraft.client.player.AbstractClientPlayer player, double distance) {
            this.player = player;
            this.distance = distance;
        }
    }
    
    /**
     * 渲染玩家箭头（表示朝向）
     * @param guiGraphics GUI图形对象
     * @param player 玩家对象
     * @param centerX 箭头中心X坐标
     * @param centerY 箭头中心Y坐标
     */
    private void renderPlayerArrow(GuiGraphics guiGraphics, LocalPlayer player, int centerX, int centerY) {
        int playerColor = 0xFFFF0000;
        
        // 获取玩家朝向（yRot）
        float playerYaw = player.getYRot();
        
        // Minecraft坐标系统到地图坐标系统的转换：
        // - yRot=0° 玩家面向北（正Z轴），地图上向上
        // - yRot=90° 玩家面向东（正X轴），地图上向右
        // - yRot=180° 玩家面向南（负Z轴），地图上向下
        // - yRot=270° 玩家面向西（负X轴），地图上向左
        
        // 箭头尺寸
        int arrowLength = 8;
        int arrowWidth = 3;
        
        // 计算箭头三个点的坐标
        int tipX, tipY, leftX, leftY, rightX, rightY;
        
        // 根据玩家朝向直接计算箭头方向，将四个方向反转
        tipX = centerX - (int)(Math.sin(Math.toRadians(playerYaw)) * arrowLength);
        tipY = centerY + (int)(Math.cos(Math.toRadians(playerYaw)) * arrowLength);
        
        // 计算箭头尾部的位置
        float tailAngle = playerYaw + 180;
        leftX = centerX - (int)(Math.sin(Math.toRadians(tailAngle + 30)) * arrowWidth);
        leftY = centerY + (int)(Math.cos(Math.toRadians(tailAngle + 30)) * arrowWidth);
        
        rightX = centerX - (int)(Math.sin(Math.toRadians(tailAngle - 30)) * arrowWidth);
        rightY = centerY + (int)(Math.cos(Math.toRadians(tailAngle - 30)) * arrowWidth);
        
        // 渲染箭头三角形
        drawTriangle(guiGraphics, tipX, tipY, leftX, leftY, rightX, rightY, playerColor);
    }
    
    /**
     * 绘制三角形
     * @param guiGraphics GUI图形对象
     * @param x1 点1 X坐标
     * @param y1 点1 Y坐标
     * @param x2 点2 X坐标
     * @param y2 点2 Y坐标
     * @param x3 点3 X坐标
     * @param y3 点3 Y坐标
     * @param color 颜色
     */
    private void drawTriangle(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2, int x3, int y3, int color) {
        // 使用Bresenham算法绘制三个边
        drawLine(guiGraphics, x1, y1, x2, y2, color);
        drawLine(guiGraphics, x2, y2, x3, y3, color);
        drawLine(guiGraphics, x3, y3, x1, y1, color);
        
        // 填充三角形内部
        // 找到y轴范围
        int minY = Math.min(y1, Math.min(y2, y3));
        int maxY = Math.max(y1, Math.max(y2, y3));
        
        // 遍历每一行
        for (int y = minY; y <= maxY; y++) {
            // 找到该行与三角形的左右交点
            int left = Integer.MAX_VALUE;
            int right = Integer.MIN_VALUE;
            
            // 检查边1-2
            if ((y1 <= y && y < y2) || (y2 <= y && y < y1)) {
                int x = interpolate(x1, y1, x2, y2, y);
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
            
            // 检查边2-3
            if ((y2 <= y && y < y3) || (y3 <= y && y < y2)) {
                int x = interpolate(x2, y2, x3, y3, y);
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
            
            // 检查边3-1
            if ((y3 <= y && y < y1) || (y1 <= y && y < y3)) {
                int x = interpolate(x3, y3, x1, y1, y);
                left = Math.min(left, x);
                right = Math.max(right, x);
            }
            
            // 填充该行
            if (left <= right) {
                guiGraphics.fill(left, y, right + 1, y + 1, color);
            }
        }
    }
    
    /**
     * 线性插值计算x坐标
     */
    private int interpolate(int x1, int y1, int x2, int y2, int y) {
        if (y1 == y2) return x1;
        return x1 + (x2 - x1) * (y - y1) / (y2 - y1);
    }
    
    /**
     * 渲染一条线
     * @param guiGraphics GUI图形对象
     * @param x1 起始X坐标
     * @param y1 起始Y坐标
     * @param x2 结束X坐标
     * @param y2 结束Y坐标
     * @param color 颜色
     */
    private void drawLine(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2, int color) {
        // 使用Bresenham算法绘制线
        int dx = Math.abs(x2 - x1);
        int dy = Math.abs(y2 - y1);
        
        int sx = x1 < x2 ? 1 : -1;
        int sy = y1 < y2 ? 1 : -1;
        
        int err = dx - dy;
        int e2;
        
        int x = x1;
        int y = y1;
        
        while (true) {
            // 绘制当前点
            guiGraphics.fill(x, y, x + 1, y + 1, color);
            
            // 检查是否到达终点
            if (x == x2 && y == y2) break;
            
            e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                x += sx;
            }
            if (e2 < dx) {
                err += dx;
                y += sy;
            }
        }
    }
    
    /**
     * 检查占领是否为友方
     * @param point 据点对象
     * @return 如果是友方占领返回true，否则返回false
     */
    private boolean isFriendlyCapture(CapturePoint point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return false;
        }
        
        String captorName = point.getCaptorName();
        if (captorName.isEmpty()) {
            return false;
        }
        
        return EspetroTeamBridge.isSameTeam(EspetroTeamBridge.getPlayerTeam(mc.player), captorName);
    }
    
    /**
     * 计算两个角度之间的差值（考虑角度环绕）
     * @param previous 上一帧的角度
     * @param current 当前帧的角度
     * @return 角度差值，范围在[-180, 180]之间
     */
    private float calculateAngleDelta(float previous, float current) {
        float delta = current - previous;
        // 确保差值在[-180, 180]范围内
        if (delta > 180.0f) {
            delta -= 360.0f;
        } else if (delta < -180.0f) {
            delta += 360.0f;
        }
        return delta;
    }
    
    /**
     * 获取战术地图HUD实例
     * @return 战术地图HUD实例
     */
    public static TacticalMapHUD getInstance() {
        return InstanceHolder.INSTANCE;
    }
    
    /**
     * 单例持有者
     */
    private static class InstanceHolder {
        private static final TacticalMapHUD INSTANCE = new TacticalMapHUD();
    }
}
