package com.example.espoints.client;

import com.example.espoints.ESPointsMod;
import com.example.espoints.config.TacticalMapJsonConfig;
import com.example.espoints.hud.TacticalMapHUD;
import com.example.espoints.tactical.ClientTacticalMarkerState;
import com.example.espoints.tactical.FriendlyVehicleIcons;
import com.example.espoints.tactical.TacticalMapGrid;
import com.example.espoints.tactical.TacticalMarker;
import com.example.espoints.tactical.TacticalMarkerIcons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.esradial.es.api.EsServices;
import org.esradial.es.api.TacticalMapService;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * EsPoints 客户端向 {@link EsServices} 注册的 {@link TacticalMapService} 强类型实现。
 *
 * <p>供 Espetro 部署界面、战术 HUD 与结算战报零反射直调嵌入式地图、网格地址、
 * 载具图标与罗盘标点渲染。</p>
 */
@OnlyIn(Dist.CLIENT)
public final class EsPointsClientMapService implements TacticalMapService {

    private static volatile boolean registered;

    private EsPointsClientMapService() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        EsServices.register(TacticalMapService.class, new EsPointsClientMapService());
        ESPointsMod.LOGGER.info("EsPoints 已向 EsRadial 共享底座注册客户端 TacticalMapService");
    }

    @Override
    public void renderEmbeddedMap(GuiGraphics graphics, int x, int y, int width, int height,
                                  int mouseX, int mouseY, float partialTick) {
        TacticalMapHUD.getInstance().renderEmbeddedMap(graphics, x, y, width, height, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return TacticalMapHUD.getInstance().zoomArtillerySelectionMap(mouseX, mouseY, delta);
    }

    @Override
    public String formatGridAddress(double worldX, double worldZ) {
        TacticalMapJsonConfig.TacticalMapBounds bounds = TacticalMapJsonConfig.getInstance().getBounds();
        if (bounds == null) {
            return "";
        }
        try {
            TacticalMapGrid grid = new TacticalMapGrid(
                bounds.minX, bounds.minZ, bounds.maxX, bounds.maxZ);
            return grid.address(worldX, worldZ).map(TacticalMapGrid.Address::label).orElse("");
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }

    @Nullable
    @Override
    public ResourceLocation resolveVehicleIcon(String vehicleType, @Nullable String mapIcon) {
        if ((vehicleType == null || vehicleType.isBlank()) && (mapIcon == null || mapIcon.isBlank())) {
            return null;
        }
        return FriendlyVehicleIcons.texture(vehicleType == null ? "" : vehicleType, mapIcon);
    }

    @Nullable
    @Override
    public String rosterStatus(UUID playerId) {
        return null;
    }

    @Override
    public void increaseRenderRange() {
        TacticalMapHUD.getInstance().increaseRenderRange();
    }

    @Override
    public void decreaseRenderRange() {
        TacticalMapHUD.getInstance().decreaseRenderRange();
    }

    @Override
    public void setSelectedDeploymentPoint(double worldX, double worldZ) {
        TacticalMapHUD.getInstance().setSelectedDeploymentPoint(worldX, worldZ);
    }

    @Override
    public void clearSelectedDeploymentPoint() {
        TacticalMapHUD.getInstance().clearSelectedDeploymentPoint();
    }

    @Override
    public void hideMinimap() {
        TacticalMapHUD.getInstance().hideMinimap();
    }

    @Override
    public void renderCompassMarkers(GuiGraphics graphics, float headingDegrees,
                                     int centerX, int halfWidth, int y) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || graphics == null || halfWidth <= 4) {
            return;
        }
        List<TacticalMarker> markers = ClientTacticalMarkerState.getMarkers();
        if (markers.isEmpty()) {
            return;
        }
        double px = mc.player.getX();
        double pz = mc.player.getZ();
        float halfFovDeg = 90.0f;
        for (TacticalMarker marker : markers) {
            if (marker == null || marker.type() == null) {
                continue;
            }
            double dx = marker.x() - px;
            double dz = marker.z() - pz;
            if (dx * dx + dz * dz < 1.0) {
                continue;
            }
            // MC 偏航角：0=南(+Z), 90=西(-X), 180=北(-Z), 270=东(+X) -> 对应罗盘方位角 [0,360)
            float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float delta = Mth.wrapDegrees(bearing - headingDegrees);
            if (Math.abs(delta) > halfFovDeg) {
                continue;
            }
            int iconX = centerX + Math.round((delta / halfFovDeg) * (halfWidth - 6));
            ResourceLocation tex = TacticalMarkerIcons.textureFor(marker.type());
            if (tex != null) {
                graphics.blit(tex, iconX - 4, y - 4, 0, 0, 8, 8, 8, 8);
            }
        }
    }
}
