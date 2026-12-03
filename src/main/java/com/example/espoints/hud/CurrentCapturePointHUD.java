package com.example.espoints.hud;

import com.example.espoints.capturepoint.CapturePoint;
import com.example.espoints.client.ClientBattleState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

public class CurrentCapturePointHUD implements IGuiOverlay {
    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        CapturePoint point = ClientBattleState.get().pointContaining(player);
        if (point != null) {
            CapturePointPresentation.drawHud(graphics, point, screenWidth);
        }
    }
}
