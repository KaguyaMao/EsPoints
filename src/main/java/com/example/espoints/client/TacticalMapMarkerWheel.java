package com.example.espoints.client;

import com.example.espoints.network.*;
import com.example.espoints.tactical.*;
import com.example.espoints.util.EspetroTeamBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import java.util.function.DoubleUnaryOperator;
import static com.example.espoints.tactical.TacticalMarkerType.*;

/** Cursor-anchored map menu. Placement always uses the original map coordinate. */
public final class TacticalMapMarkerWheel {
    private record Entry(String label, TacticalMarkerType type, int target) {
        Entry(TacticalMarkerType type) { this(type.getDisplayName(),type,-1); }
    }
    private record Group(Entry primary,List<Entry> children) {}
    private record Box(int x,int y,int w,int h,Entry entry,Group group,boolean center) {
        boolean contains(double mx,double my) { return mx>=x && mx<x+w && my>=y && my<y+h; }
    }
    private final List<Box> boxes=new ArrayList<>();
    private Screen host;
    private double x,z,mx,my;
    private int cx,cy,l,t,r,b;
    private DoubleUnaryOperator worldX,worldZ;
    private TacticalMarker existing;
    private static final int BUTTON=8, STEP=10, ROW=8;
    private Group expanded;
    private boolean enemyOpen;
    private int enemyDirection;
    private int originX,originY;
    private boolean penDown;
    private final List<TacticalMarker.StrokePoint> pen=new ArrayList<>();
    private final List<MapStrokePainter.Point> penScreen=new ArrayList<>();
    private Entry drawing;
    private List<Group> groups;
    private boolean leader, canPlace;
    public boolean active() { return host!=null; }
    public void open(double x,double z,double sx,double sy,int left,int top,int right,int bottom,
                     DoubleUnaryOperator wx,DoubleUnaryOperator wz,TacticalMarker existing) {
        close();
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.screen==null) return;
        canPlace=EspetroTeamBridge.canPlaceTacticalMarkerClientHint(mc.player);
        if (!canPlace && existing==null) return;
        String name=mc.player.getGameProfile().getName();
        leader=org.espetro.client.gui.ClientTacticalState.isLocalSquadLeader(name);
        boolean commander=org.espetro.client.gui.ClientTacticalState.isCommander(name);
        this.host=mc.screen; this.x=x;this.z=z;this.existing=existing;
        l=left;t=top;r=right;b=bottom;
        originX=(int)sx;originY=(int)sy;
        cx=Math.max(l+5,Math.min(r-5,originX));cy=Math.max(t+5,Math.min(b-5,originY));
        enemyDirection=r-cx>=cx-l?1:-1;
        worldX=wx;worldZ=wz;
        var items=new ArrayList<Group>();
        items.add(group(MOVE_HERE,MOVE_HERE,ATTACK_HERE,DEFEND_HERE,BUILD_HERE,OBSERVE_HERE,FRIENDLY_ROUTE,FREEHAND));
        items.add(group(REQUEST_AMMO,REQUEST_AMMO,REQUEST_CONSTRUCTION,REQUEST_PICKUP));
        items.add(group(ENEMY_INFANTRY,ENEMY_MACHINE_GUNNER,ENEMY_SNIPER,ENEMY_LIGHT_AT,ENEMY_HEAVY_AT));
        items.add(group(ENEMY_LIGHT_VEHICLE,ENEMY_LIGHT_VEHICLE,ENEMY_RECON,ENEMY_TRANSPORT_TRUCK,ENEMY_LOGISTICS,ENEMY_MOTORCYCLE));
        items.add(group(ENEMY_TANK,ENEMY_TANK,ENEMY_TRACKED_IFV,ENEMY_IFV,ENEMY_TRACKED_APC,ENEMY_APC,ENEMY_ANTI_AIR));
        items.add(group(ENEMY_HELICOPTER,ENEMY_HELICOPTER));
        items.add(group(ENEMY_BOAT,ENEMY_BOAT));
        items.add(group(ENEMY_FOB,ENEMY_HAB,ENEMY_RALLY,ENEMY_REPAIR,ENEMY_HMG,ENEMY_AT_WEAPON,ENEMY_MORTAR));
        items.add(group(ENEMY_ROUTE,ENEMY_ROUTE,FRONT_LINE,AREA_RING));
        items.add(group(ENEMY_MINE,ENEMY_MINE,ENEMY_IED));
        if (commander) {
            var targets=new ArrayList<Entry>();
            try {
                var method=org.espetro.client.gui.ClientTacticalState.class.getMethod("markerTargetSquads");
                if (method.invoke(null) instanceof Map<?,?> squads)
                    for (var team:squads.entrySet()) if (team.getKey() instanceof Integer id && team.getValue() instanceof Integer number)
                        targets.add(new Entry("小队 "+number,STRATEGIC_ROUTE,id));
            } catch(ReflectiveOperationException ignored) {}
            groups=items;
            items.add(new Group(new Entry(STRATEGIC_ROUTE),List.copyOf(targets)));
        }
        groups=items;
    }
    private static Group group(TacticalMarkerType icon,TacticalMarkerType... children) {
        return new Group(new Entry(icon), Arrays.stream(children).map(Entry::new).toList());
    }
    public void tick() { if (active() && (Minecraft.getInstance().screen!=host || Minecraft.getInstance().player==null)) close(); }
    private void position() {
        var mc=Minecraft.getInstance(); var w=mc.getWindow();
        mx=mc.mouseHandler.xpos()*w.getGuiScaledWidth()/w.getScreenWidth();
        my=mc.mouseHandler.ypos()*w.getGuiScaledHeight()/w.getScreenHeight();
    }
    private void layout() {
        boxes.clear();
        boxes.add(new Box(cx-BUTTON/2,cy-BUTTON/2,BUTTON,BUTTON,new Entry(FOCUS),null,true));
        if (!canPlace) return;
        int sy=b-cy>=cy-t?1:-1;
        // Keep the first three entries near the anchor; flip or stack before crossing a map edge.
        boolean nearSide=Math.min(cx-l,r-cx)<STEP+3;
        addGroup(0,nearSide?cx:cx-enemyDirection*STEP,nearSide?cy+sy*STEP:cy);
        addGroup(1,cx,cy+sy*STEP*(nearSide?2:1));
        addGroup(2,cx+enemyDirection*STEP,cy);
        var rootHover=hoverRoot();
        if (rootHover!=null) {
            var group=rootHover.group();
            enemyOpen=groups.indexOf(group)>=2;
            expanded=group;
        }
        if(enemyOpen) {
            int across=enemyDirection>0?r-cx:cx-l;
            int per=Math.max(1,(across-3)/STEP);
            for(int i=3;i<groups.size();i++){
                int j=i-2;
                addGroup(i,cx+enemyDirection*STEP*(j%per+1),cy-sy*STEP*(j/per));
            }
            rootHover=hoverRoot();
            if(rootHover!=null)expanded=rootHover.group();
        }
        if(expanded==null || expanded.children().isEmpty())return;
        var anchor=boxes.stream().filter(box->box.group()==expanded).findFirst().orElse(null);
        if(anchor==null)return;
        int width=Math.min(55,r-l),count=expanded.children().size();
        int listX=Math.max(l,Math.min(r-width,anchor.x()));
        int listY=anchor.y()+anchor.h()+1;
        if(listY+ROW*count>b)listY=Math.max(t,anchor.y()-ROW*count-1);
        for(int i=0;i<count && listY+i*ROW+ROW<=b;i++)
            boxes.add(new Box(listX,listY+i*ROW,width,ROW,expanded.children().get(i),null,false));
    }
    private Box hoverRoot(){
        return boxes.stream().filter(box->box.group()!=null && mx>=box.x()-1 && mx<=box.x()+box.w()
            && my>=box.y()-1 && my<=box.y()+box.h()).findFirst().orElse(null);
    }
    private void addGroup(int index,int x,int y){
        int left=x-BUTTON/2,top=y-BUTTON/2;
        if(left>=l && left+BUTTON<=r && top>=t && top+BUTTON<=b)
            boxes.add(new Box(left,top,BUTTON,BUTTON,groups.get(index).primary(),groups.get(index),false));
    }
    private boolean withinMap(){return mx>=l && mx<r && my>=t && my<b;}
    private void samplePen() {
        if(!penDown || !withinMap())return;
        if(!penScreen.isEmpty()) {
            var last=penScreen.get(penScreen.size()-1);
            if(Math.hypot(last.x()-mx,last.y()-my)<.5) return;
        }
        if(pen.size()>=TacticalMarker.MAX_STROKE_POINTS) {
            // Preserve the beginning and the shape of a long stroke while freeing sampling slots.
            for(int i=pen.size()-2;i>0;i-=2){pen.remove(i);penScreen.remove(i);}
        }
        pen.add(new TacticalMarker.StrokePoint(worldX.applyAsDouble(mx),worldZ.applyAsDouble(my)));
        penScreen.add(new MapStrokePainter.Point(mx,my));
    }

    public void render(GuiGraphics g) {
        tick(); if (!active()) return;
        position();
        if(drawing!=null){
            g.enableScissor(l,t,r,b);
            try {
                if(drawing.type()==FREEHAND) {
                    samplePen();
                    MapStrokePainter.paint(g,penScreen,FREEHAND.getColor());
                } else if(withinMap()) {
                    MapStrokePainter.line(g,originX,originY,mx,my,drawing.type().getColor());
                }
            } finally { g.disableScissor(); }
            String hint=drawing.type()==FREEHAND?"按住左键绘制 · 右键取消":"左键确定终点 · 右键取消";
            g.drawCenteredString(Minecraft.getInstance().font,hint,cx,Math.max(t+3,cy-12),0xFFFFFFFF);
            return;
        }
        layout();
        var font=Minecraft.getInstance().font;
        for(var box:boxes){
            boolean hover=box.contains(mx,my);
            g.fill(box.x(),box.y(),box.x()+box.w(),box.y()+box.h(),hover?0xE856626E:0xD9232A31);
            int iconColor=box.entry().type().getColor();
            var tex=TacticalMarkerIcons.textureFor(box.entry().type());
            if(box.center()){
                if(existing!=null){
                    tex=ResourceLocation.fromNamespaceAndPath("espoints","textures/gui/mark/commands/delete.png");
                    iconColor=existing.ownerId().equals(Minecraft.getInstance().player.getUUID())?0xFFFF6C59:0xFF777777;
                }else iconColor=leader? (hover?0xFFFFCB43:0xFFFFFFFF):0xFF8A9197;
                g.renderOutline(box.x(),box.y(),box.w(),box.h(),0xDDFFFFFF);
            } else if(TacticalMarkerIcons.isEnemyUnit(box.entry().type())) iconColor=0xFFFFFFFF;
            else if(box.entry().type().squadOrder())iconColor=0xFF70DE82;
            int rgb=iconColor;
            icon(g,tex,box.x()+1,box.y()+1,6,rgb);
            if(box.w()>BUTTON){
                g.pose().pushPose();
                try {
                    g.pose().translate(box.x()+9,box.y()+1.5,0); g.pose().scale(.5f,.5f,1);
                    g.drawString(font,font.plainSubstrByWidth(box.entry().label(),(int)((box.w()-10)/.5f)),0,0,0xFFFFFFFF,false);
                } finally {g.pose().popPose();}
            }
        }
    }
    public static void icon(GuiGraphics g, ResourceLocation texture,int x,int y,int rgb) {
        icon(g,texture,x,y,14,rgb);
    }
    public static void icon(GuiGraphics g, ResourceLocation texture,int x,int y,int size,int rgb) {
        g.setColor(((rgb>>16)&255)/255f,((rgb>>8)&255)/255f,(rgb&255)/255f,1);
        g.blit(texture,x,y,size,size,0,0,128,128,128,128);
        g.setColor(1,1,1,1);
    }
    public boolean mouse(int button,boolean pressed) {
        if(!active())return false;
        if(!pressed){
            if(button==GLFW.GLFW_MOUSE_BUTTON_LEFT && penDown){
                position();samplePen();
                if(pen.size()>=2) NetworkHandler.INSTANCE.sendToServer(new PlaceTacticalMarkerMessage(pen));
                close();
            }
            return true;
        }
        if(button==GLFW.GLFW_MOUSE_BUTTON_RIGHT){close();return true;}
        if(button!=GLFW.GLFW_MOUSE_BUTTON_LEFT)return true;
        position();
        if(drawing!=null){
            if(drawing.type()==FREEHAND){if(withinMap()){penDown=true; samplePen();}return true;}
            if(withinMap()){
                NetworkHandler.INSTANCE.sendToServer(new PlaceTacticalMarkerMessage(drawing.type(),x,z,worldX.applyAsDouble(mx),worldZ.applyAsDouble(my),drawing.target()));
                close();
            }
            return true;
        }
        layout();
        for(int i=boxes.size()-1;i>=0;i--){
            var box=boxes.get(i);if(!box.contains(mx,my))continue;
            if(box.center()){
                if(existing!=null && existing.ownerId().equals(Minecraft.getInstance().player.getUUID()))
                    NetworkHandler.INSTANCE.sendToServer(new RemoveTacticalMarkerMessage(existing.id()));
                else if(existing==null && leader) NetworkHandler.INSTANCE.sendToServer(new PlaceTacticalMarkerMessage(FOCUS,x,z));
            }else if(box.entry().type().drawing()){
                if(box.entry().type()!=STRATEGIC_ROUTE || box.entry().target()>=0)drawing=box.entry();
                return true;
            }else NetworkHandler.INSTANCE.sendToServer(new PlaceTacticalMarkerMessage(box.entry().type(),x,z));
            close();return true;
        }
        close(); return true;
    }
    public boolean key(int key){if(active() && key==GLFW.GLFW_KEY_ESCAPE){close();return true;}return false;}
    public void close(){host=null;expanded=null;drawing=null;existing=null;groups=List.of();boxes.clear();enemyOpen=false;penDown=false;pen.clear();penScreen.clear();}
}
