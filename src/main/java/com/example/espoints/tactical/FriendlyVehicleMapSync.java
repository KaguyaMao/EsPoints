package com.example.espoints.tactical;

import com.example.espoints.ESPointsMod;
import com.example.espoints.capturepoint.CapturePointManager;
import com.example.espoints.network.NetworkHandler;
import com.example.espoints.network.SyncFriendlyVehiclesMessage;
import com.example.espoints.util.EspetroTeamBridge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.espetro.api.EspetroAPI;
import org.espetro.vehicle.VehicleManager;
import java.util.HashMap;
import java.util.List;

@Mod.EventBusSubscriber(modid = ESPointsMod.MOD_ID)
public final class FriendlyVehicleMapSync {
    private FriendlyVehicleMapSync() { }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        var server = ESPointsMod.getServer();
        if (event.phase != TickEvent.Phase.END || server == null || server.getTickCount() % 10 != 0) return;
        var level = EspetroAPI.getActiveBattlefieldLevel(server).orElse(null);
        if (level == null) return;
        var frames = new HashMap<String, List<SyncFriendlyVehiclesMessage.Vehicle>>();
        var snapshots = VehicleManager.getInstance().tacticalVehicleSnapshots(level);
        var mineFrames=new HashMap<String,List<SyncFriendlyVehiclesMessage.Mine>>();
        var occupants=new HashMap<java.util.UUID,List<net.minecraft.server.level.ServerPlayer>>();
        for(var vehicle:snapshots) {
            var entity=level.getEntity(vehicle.id());
            if(entity==null || vehicle.passengers()==0) continue;
            var list=new java.util.ArrayList<net.minecraft.server.level.ServerPlayer>();
            for(var rider:entity.getIndirectPassengers()) if(rider instanceof net.minecraft.server.level.ServerPlayer p) list.add(p);
            occupants.put(vehicle.id(),List.copyOf(list));
        }
        for (var player : server.getPlayerList().getPlayers()) {
            if (player.serverLevel() != level || !CapturePointManager.getInstance()
                    .isTacticalMapSubscribed(player, server.getTickCount())) continue;
            String team = EspetroTeamBridge.canonicalizeTeamName(EspetroTeamBridge.getServerPlayerTeam(player));
            if (team == null) continue;
            var frame = frames.computeIfAbsent(team, key -> snapshots.stream()
                .filter(v -> key.equals(EspetroTeamBridge.canonicalizeTeamName(v.team())))
                .limit(SyncFriendlyVehiclesMessage.MAX_VEHICLES)
                .map(v -> new SyncFriendlyVehiclesMessage.Vehicle(v.id(), bounded(v.type()), bounded(v.name()), v.x(), v.z(),
                    v.yaw(), v.passengers(), v.squadId(), v.loaded(),
                    boundedIcon(v.mapIcon()), SyncFriendlyVehiclesMessage.Occupancy.EMPTY)).toList());
            int squad=EspetroTeamBridge.getPlayerSquadId(player);
            var colored=frame.stream().map(v -> {
                var color=SyncFriendlyVehiclesMessage.Occupancy.EMPTY;
                for(var rider:occupants.getOrDefault(v.id(),List.of())) {
                    if(rider==player) {color=SyncFriendlyVehiclesMessage.Occupancy.SELF; break;}
                    if(!EspetroTeamBridge.isSameTeam(team,EspetroTeamBridge.getServerPlayerTeam(rider))) continue;
                    color=color.prefer(squad>=0 && EspetroTeamBridge.getPlayerSquadId(rider)==squad
                        ? SyncFriendlyVehiclesMessage.Occupancy.SQUADMATE : SyncFriendlyVehiclesMessage.Occupancy.ALLY);
                }
                return new SyncFriendlyVehiclesMessage.Vehicle(v.id(),v.type(),v.name(),v.x(),v.z(),v.yaw(),
                    v.passengers(),v.squadId(),v.loaded(),v.mapIcon(),color);
            }).toList();
            NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player),
                new SyncFriendlyVehiclesMessage(level.dimension().location().toString(), team, colored,
                    mineFrames.computeIfAbsent(team,key -> FriendlyMineMap.snapshot(level,key))));
        }
    }
    private static String bounded(String text) { return text == null ? "" : text.substring(0, Math.min(128, text.length())); }
    /** 编制里的地图图标文件名：允许 null（回退车型关键字表），过长直接丢弃。 */
    private static String boundedIcon(String icon) {
        if (icon == null) return null;
        String trimmed = icon.trim();
        return trimmed.length() > SyncFriendlyVehiclesMessage.MAX_ICON_LENGTH ? null : trimmed;
    }
}
