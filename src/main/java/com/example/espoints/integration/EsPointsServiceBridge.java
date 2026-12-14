package com.example.espoints.integration;

import com.example.espoints.ESPointsMod;
import com.example.espoints.network.OpenArtillerySupportMapMessage;
import com.example.espoints.network.SyncArtilleryZonesMessage;
import net.minecraft.server.level.ServerPlayer;
import org.esradial.es.api.ArtillerySupportService;
import org.esradial.es.api.EsServices;

/**
 * EsPoints 服务端向 {@link EsServices} 注册的强类型服务桥接器。
 *
 * <p>为 Espetro 的指挥官火炮支援模块提供零反射的 {@link ArtillerySupportService} 实现。</p>
 */
public final class EsPointsServiceBridge {

    private static volatile boolean registered;

    private EsPointsServiceBridge() {
    }

    public static synchronized void registerServerServices() {
        if (registered) {
            return;
        }
        registered = true;
        EsServices.register(ArtillerySupportService.class, new ArtillerySupportService() {
            @Override
            public boolean openTargetMap(ServerPlayer commander, String targetMode) {
                if (commander == null) {
                    return false;
                }
                OpenArtillerySupportMapMessage.sendTo(commander, targetMode);
                return true;
            }

            @Override
            public void broadcastArtilleryZone(String team, String kind,
                                               double x, double z, double endX, double endZ,
                                               double radius, String icon, String dimensionId,
                                               long durationMillis) {
                SyncArtilleryZonesMessage.showZone(
                    team, kind, x, z, endX, endZ, radius, icon, dimensionId, durationMillis);
            }
        });
        ESPointsMod.LOGGER.info("EsPoints 已向 EsRadial 共享底座注册 ArtillerySupportService");
    }
}
