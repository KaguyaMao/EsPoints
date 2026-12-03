package com.example.espoints.tactical;

import com.example.espoints.ESPointsMod;
import com.example.espoints.network.SyncFriendlyVehiclesMessage;
import com.example.espoints.util.EspetroTeamBridge;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

@Mod.EventBusSubscriber(modid=ESPointsMod.MOD_ID)
public final class FriendlyMineMap {
    private static final String TEAM="espointsMineTeam";
    private static final Set<String> TYPES=Set.of("tm_62","claymore","blu_43");
    private static final Map<ServerLevel,Set<Entity>> LOADED=new WeakHashMap<>();
    private FriendlyMineMap() {}

    @SubscribeEvent public static void join(EntityJoinLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof OwnableEntity own))return;
        var entity=event.getEntity();
        var id=ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if(id==null || !"superbwarfare".equals(id.getNamespace()) || !TYPES.contains(id.getPath()))return;
        if(own.getOwnerUUID()==null)return;
        var owner=level.getServer().getPlayerList().getPlayer(own.getOwnerUUID());
        if(owner!=null && !entity.getPersistentData().contains(TEAM)){
            String team=EspetroTeamBridge.canonicalizeTeamName(EspetroTeamBridge.getServerPlayerTeam(owner));
            if(team!=null) entity.getPersistentData().putString(TEAM,team);
        }
        LOADED.computeIfAbsent(level,ignored->new LinkedHashSet<>()).add(entity);
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event){
        if(event.getLevel() instanceof ServerLevel level){
            var entries=LOADED.get(level);
            if(entries!=null && entries.remove(event.getEntity()) && entries.isEmpty())LOADED.remove(level);
        }
    }

    public static List<SyncFriendlyVehiclesMessage.Mine> snapshot(ServerLevel level,String team){
        return LOADED.getOrDefault(level,Set.of()).stream().filter(entity -> entity.isAlive()
            && team.equals(entity.getPersistentData().getString(TEAM)))
            .limit(SyncFriendlyVehiclesMessage.MAX_MINES)
            .map(entity -> new SyncFriendlyVehiclesMessage.Mine(entity.getX(),entity.getZ())).toList();
    }
}
