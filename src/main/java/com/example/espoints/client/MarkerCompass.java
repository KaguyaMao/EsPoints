package com.example.espoints.client;

import com.example.espoints.tactical.ClientTacticalMarkerState;
import com.example.espoints.tactical.TacticalMarkerIcons;
import com.example.espoints.util.EspetroTeamBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.espetro.client.gui.ClientTacticalState;

public final class MarkerCompass {
    private MarkerCompass() {}
    public static int distanceLabel(double distance) {
        return distance<=50 ? (int)Math.round(distance) : 50*(int)Math.round(distance/50);
    }
    public static void render(GuiGraphics g,float heading,int cx,int span,int y){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        int squad=ClientTacticalState.getMySquadId(),group=ClientTacticalState.getMyFireteam();
        String team=EspetroTeamBridge.getPlayerTeam(mc.player);
        int[] last={Integer.MIN_VALUE,Integer.MIN_VALUE,Integer.MIN_VALUE};
        var points=ClientTacticalMarkerState.getMarkers().stream()
            .filter(m->m.linksTo(squad,group) && EspetroTeamBridge.isSameTeam(team,m.team()))
            .sorted(java.util.Comparator.comparingDouble(m->Math.atan2(m.x()-mc.player.getX(),mc.player.getZ()-m.z()))).toList();
        for(var mark:points){
            double dx=mark.x()-mc.player.getX(),dz=mark.z()-mc.player.getZ();
            float turn=Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(dx,-dz))-heading);
            int x=cx+Math.round(Mth.clamp(turn,-60,60)*span/60),row=0;
            while(row<last.length-1 && Math.abs((long)last[row]-x)<18)row++;
            last[row]=x; int py=y-14-row*22;
            TacticalMapMarkerWheel.icon(g,TacticalMarkerIcons.textureFor(mark.type()),x-5,py,10,mark.colorFor(squad));
            g.drawCenteredString(mc.font,Integer.toString(distanceLabel(Math.hypot(dx,dz))),x,py-9,0xFFFFFFFF);
        }
    }
}
