package com.example.espoints.hud;

import com.example.espoints.capturepoint.CapturePoint;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

public final class CapturePointPresentation {
    static final int MAP_DIAMETER = 15;
    private static final int MAP_ALPHA = 0x99000000;
    private static final int BLUE = 0x0096D9FF;
    private static final String NEUTRAL = "neutral_flag_small.png";
    private static final Pattern FLAG_NAME = Pattern.compile("[A-Za-z0-9_-]{1,88}\\.png");
    private static final ResourceLocation FRAME = texture("frame");
    private static final ResourceLocation ATTACK = texture("attack");
    private static final ResourceLocation DEFEND = texture("defend");
    private static final ResourceLocation LOCKED = texture("locked");
    private static final Map<String, Optional<FlagTexture>> FLAGS = new HashMap<>();

    private CapturePointPresentation() {}

    static void drawMapMarker(GuiGraphics graphics, CapturePoint point, double x, double y) {
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(x, y, 0);
            graphics.pose().pushPose();
            graphics.pose().mulPose(Axis.ZP.rotationDegrees(45));
            drawIcon(graphics, FRAME, -5, -5, 10, 64, MAP_ALPHA | BLUE);
            graphics.pose().popPose();

            drawFlag(graphics, point, -4, -3, 8, 5, MAP_ALPHA);
            drawProgress(graphics, point, -4, 2, 8, 1.5F, MAP_ALPHA);
            switch (point.getObjectiveMarker()) {
                case ATTACK -> drawIcon(graphics, ATTACK, -3, -4, 6, 128, MAP_ALPHA | BLUE);
                case DEFEND -> drawIcon(graphics, DEFEND, -3, -4, 6, 128, MAP_ALPHA | BLUE);
                case LOCKED -> drawIcon(graphics, LOCKED, -2, -3, 4, 64, MAP_ALPHA | 0xE7E8E9);
                case NONE, ACTIVE_UNMARKED -> { }
            }
        } finally {
            graphics.pose().popPose();
        }
    }

    static void drawMapName(GuiGraphics graphics, String name, double x, double y) {
        drawName(graphics, name, x, y, 0.5F, MAP_ALPHA | 0xFFFFFF);
    }

    static void drawHud(GuiGraphics graphics, CapturePoint point, int screenWidth) {
        int x = screenWidth - 54;
        int y = 12;
        drawFlag(graphics, point, x, y, 44, 25, 0xFF000000);
        if (point.getObjectiveMarker() == CapturePoint.ObjectiveMarker.LOCKED) {
            drawIcon(graphics, LOCKED, x + 14, y + 5, 16, 64, 0xFFE7E8E9);
        }
        drawProgress(graphics, point, x, y + 25, 44, 4.5F, 0xFF000000);

        int arrows = point.getProgressArrows();
        int direction = Integer.signum(arrows);
        for (int i = 0; i < Math.abs(arrows); i++) {
            double arrowX = direction > 0 ? x + 2 + i * 5 : x + 39 - i * 5;
            graphics.pose().pushPose();
            graphics.pose().translate(arrowX, y + 25, 0);
            graphics.pose().scale(0.5F, 0.5F, 1);
            int tip = direction > 0 ? 4 : 0;
            int end = direction > 0 ? 0 : 4;
            for (int row = 0; row < 9; row++) {
                int offset = 4 - Math.abs(4 - row);
                int column = end + (tip - end) * offset / 4;
                graphics.fill(column, row, column + 2, row + 1, 0xFF182635);
            }
            graphics.pose().popPose();
        }
        drawName(graphics, point.getName(), x + 22, y + 32, 0.65F, 0xFFFFFFFF);
    }

    private static void drawName(GuiGraphics graphics, String name, double x, double y, float scale, int color) {
        var font = Minecraft.getInstance().font;
        graphics.pose().pushPose();
        graphics.pose().translate(x - font.width(name) * scale / 2, y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, name, 0, 0, color, false);
        graphics.pose().popPose();
    }

    private static void drawProgress(GuiGraphics graphics, CapturePoint point, int x, int y,
                                     int width, float height, int alpha) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(width / 100.0F, height, 1);
        int filled = point.getProgress();
        if (filled > 0) {
            graphics.fill(0, 0, filled, 1, alpha | 0x368EE1);
        }
        if (filled < 100) {
            graphics.fill(filled, 0, 100, 1, alpha | 0xD2D8E3);
        }
        graphics.pose().popPose();
    }

    private static void drawFlag(GuiGraphics graphics, CapturePoint point, int x, int y,
                                 int width, int height, int alpha) {
        FlagTexture flag = getFlag(point.getFlagImage()).orElseGet(() -> getFlag(NEUTRAL).orElse(null));
        if (flag == null) {
            graphics.fill(x, y, x + width, y + height, alpha | 0xD9D8DA);
            return;
        }
        withTint(graphics, alpha | 0xFFFFFF, () -> graphics.blit(flag.texture(), x, y, width, height,
            flag.left(), flag.top(), flag.width(), flag.height(), flag.textureWidth(), flag.textureHeight()));
    }

    private static void drawIcon(GuiGraphics graphics, ResourceLocation icon, int x, int y, int size,
                                 int textureSize, int color) {
        withTint(graphics, color, () -> graphics.blit(icon, x, y, size, size,
            0F, 0F, textureSize, textureSize, textureSize, textureSize));
    }

    private static void withTint(GuiGraphics graphics, int color, Runnable draw) {
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F,
            (color & 255) / 255F, (color >>> 24) / 255F);
        try {
            draw.run();
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }
    }

    public static void drawFactionFlag(GuiGraphics graphics, String path, int x, int y, int width, int height) {
        if (path == null || width <= 0 || height <= 0) return;
        getFlag(path).ifPresent(flag -> {
            float flagWidth = "ru_flag_small.png".equals(path) ? flag.height() * 1.5f : flag.width();
            float scale = Math.min(width / flagWidth, height / (float) flag.height());
            int drawWidth = Math.max(1, Math.round(flagWidth * scale));
            int drawHeight = Math.max(1, Math.round(flag.height() * scale));
            int drawX = x + (width - drawWidth) / 2;
            int drawY = y + (height - drawHeight) / 2;
            withTint(graphics, 0xFFFFFFFF, () -> graphics.blit(flag.texture(), drawX, drawY,
                drawWidth, drawHeight, flag.left(), flag.top(), flag.width(), flag.height(),
                flag.textureWidth(), flag.textureHeight()));
        });
    }

    private static Optional<FlagTexture> getFlag(String fileName) {
        if (!FLAG_NAME.matcher(fileName).matches()) {
            return Optional.empty();
        }
        return FLAGS.computeIfAbsent(fileName, CapturePointPresentation::loadFlag);
    }

    private static Optional<FlagTexture> loadFlag(String fileName) {
        var minecraft = Minecraft.getInstance();
        var path = minecraft.gameDirectory.toPath().resolve("EsFactions").resolve("flags").resolve(fileName);
        if (!Files.isRegularFile(path)) {
            return Optional.empty();
        }
        try (var stream = Files.newInputStream(path)) {
            NativeImage image = NativeImage.read(stream);
            int width = image.getWidth();
            int height = image.getHeight();
            int left = width;
            int top = height;
            int right = -1;
            int bottom = -1;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if ((image.getPixelRGBA(x, y) >>> 24) != 0) {
                        left = Math.min(left, x);
                        top = Math.min(top, y);
                        right = Math.max(right, x);
                        bottom = Math.max(bottom, y);
                    }
                }
            }
            if (right < left) {
                image.close();
                return Optional.empty();
            }
            DynamicTexture texture = new DynamicTexture(image);
            texture.setFilter(true, false);
            ResourceLocation id = minecraft.getTextureManager().register("espoints_capture_flag", texture);
            return Optional.of(new FlagTexture(id, left, top, right - left + 1, bottom - top + 1, width, height));
        } catch (IOException | IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("espoints", "textures/gui/objective/" + name + ".png");
    }

    private record FlagTexture(ResourceLocation texture, int left, int top, int width, int height,
                               int textureWidth, int textureHeight) {}
}

