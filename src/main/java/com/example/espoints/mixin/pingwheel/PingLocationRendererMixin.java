package com.example.espoints.mixin.pingwheel;

import com.example.espoints.client.PingWheelMarkerBridge;
import nx.pingwheel.common.core.PingView;
import nx.pingwheel.common.render.DrawContext;
import nx.pingwheel.common.render.PingLocationRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PingLocationRenderer.class, remap = false)
public abstract class PingLocationRendererMixin {

    @Inject(method = "draw", at = @At("HEAD"), require = 0)
    private static void espoints$begin(DrawContext context, PingView ping, CallbackInfo ci) {
        if (ping != null) {
            PingWheelMarkerBridge.beginRender(ping);
        }
    }

    @Inject(method = "draw", at = @At("RETURN"), require = 0)
    private static void espoints$end(DrawContext context, PingView ping, CallbackInfo ci) {
        PingWheelMarkerBridge.endRender();
    }
}
