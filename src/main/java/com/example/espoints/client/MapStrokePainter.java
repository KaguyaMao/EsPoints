package com.example.espoints.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

import java.util.List;

/** Draw a two-framebuffer-pixel stroke with one pixel of coverage falloff. */
public final class MapStrokePainter {
    private MapStrokePainter() {}
    public record Point(double x,double y) {}

    public static void line(GuiGraphics graphics,double x,double y,double ex,double ey,int color) {
        paint(graphics,List.of(new Point(x,y),new Point(ex,ey)),color);
    }

    public static void paint(GuiGraphics graphics,List<Point> points,int color) {
        if(points.size()<2) return;
        double pixel=(double)graphics.guiWidth()/Minecraft.getInstance().getWindow().getWidth();
        double[] bands={-1.5*pixel,-.5*pixel,.5*pixel,1.5*pixel};
        int[] alpha={0,color>>>24,color>>>24,0};
        double[][] joins=new double[points.size()][2];
        for(int i=0;i<points.size();i++){
            Point a=points.get(Math.max(0,i-1)),b=points.get(i),c=points.get(Math.min(points.size()-1,i+1));
            double ax=b.x-a.x,ay=b.y-a.y,bx=c.x-b.x,by=c.y-b.y;
            double la=Math.hypot(ax,ay),lb=Math.hypot(bx,by);
            if(la<1e-8){ax=bx;ay=by;la=lb;} if(lb<1e-8){bx=ax;by=ay;lb=la;}
            if(la<1e-8)continue;
            double nx=-ay/la-by/lb,ny=ax/la+bx/lb,len=Math.hypot(nx,ny);
            if(len<1e-6){ nx=-by/lb; ny=bx/lb; len=1; }
            nx/=len;ny/=len;
            double denominator=Math.max(.6, nx*(-by/lb)+ny*(bx/lb));
            joins[i][0]=nx/denominator;joins[i][1]=ny/denominator;
        }

        graphics.flush();
        RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var buffer=Tesselator.getInstance().getBuilder();
        Matrix4f pose=graphics.pose().last().pose();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for(int i=1;i<points.size();i++){
            var a=points.get(i-1); var b=points.get(i);
            for(int j=0;j<3;j++){
                vertex(buffer,pose,a,joins[i-1],bands[j],color,alpha[j]);
                vertex(buffer,pose,b,joins[i],bands[j],color,alpha[j]);
                vertex(buffer,pose,b,joins[i],bands[j+1],color,alpha[j+1]);
                vertex(buffer,pose,a,joins[i-1],bands[j+1],color,alpha[j+1]);
            }
        }
        try { BufferUploader.drawWithShader(buffer.end()); }
        finally { RenderSystem.enableCull(); RenderSystem.disableBlend(); }
    }

    private static void vertex(BufferBuilder b,Matrix4f m,Point p,double[] n,double d,int color,int alpha) {
        b.vertex(m,(float)(p.x+n[0]*d),(float)(p.y+n[1]*d),0)
            .color((color>>16)&255,(color>>8)&255,color&255,alpha).endVertex();
    }
}
