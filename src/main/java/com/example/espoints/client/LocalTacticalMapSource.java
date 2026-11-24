package com.example.espoints.client;

import com.example.espoints.ESPointsMod;
import com.example.espoints.tile.TacticalMapPyramidLayout;
import com.example.espoints.tile.TacticalMapTileService;
import net.minecraftforge.fml.loading.FMLPaths;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 客户端本地战术地图底图（{@code <游戏目录>/esworld/<地图名>.png}）。
 *
 * <p>启用后客户端不再向服务端请求瓦片，而是直接从本地整图按金字塔等级切出所需的 512×512 瓦片，
 * 走原有的 {@code ClientTacticalMapTileCache#accept} 解码/上传管线，画面与服务器下发完全一致。</p>
 */
public final class LocalTacticalMapSource {
    /** 目录名：通用名（不是地图名），解析文件名时跳过。 */
    private static final String[] GENERIC = {"map", "background", "bg", "preview"};
    /** 目录名：路径中这些片段不是地图名。 */
    private static final String[] SKIP_DIRS = {"esworld", "esconfig", "config", "points", "cache"};

    private final Path file;
    private final TacticalMapPyramidLayout layout;
    private final BufferedImage[] levelImages;

    private LocalTacticalMapSource(Path file, TacticalMapPyramidLayout layout,
                                   BufferedImage source) {
        this.file = file;
        this.layout = layout;
        this.levelImages = new BufferedImage[layout.maxLevel() + 1];
        this.levelImages[0] = source;
    }

    public Path file() {
        return file;
    }

    public static Path root() {
        return FMLPaths.GAMEDIR.get().resolve("esworld");
    }

    /**
     * 按描述符里的底图路径找到本地文件并解码；找不到或解码失败返回 {@code null}（调用方回落到服务端瓦片）。
     */
    public static LocalTacticalMapSource open(TacticalMapTileService.Descriptor descriptor,
                                              TacticalMapPyramidLayout layout) {
        if (descriptor == null || layout == null || !descriptor.present()) {
            return null;
        }
        Path root = root();
        if (!Files.isDirectory(root)) {
            return null;
        }
        for (Path candidate : candidates(root, descriptor)) {
            if (!Files.isRegularFile(candidate)) {
                continue;
            }
            try (InputStream in = Files.newInputStream(candidate)) {
                BufferedImage decoded = ImageIO.read(in);
                if (decoded == null || decoded.getWidth() <= 0 || decoded.getHeight() <= 0) {
                    continue;
                }
                if (!sameAspect(decoded, layout)) {
                    // 长宽比与服务端底图差太多，说明是别的图（例如投票页缩略图），继续找下一个候选。
                    ESPointsMod.LOGGER.warn("跳过长宽比不符的本地图: {} ({}x{})",
                        candidate.getFileName(), decoded.getWidth(), decoded.getHeight());
                    continue;
                }
                BufferedImage source = normalize(decoded, layout);
                LocalTacticalMapSource result = new LocalTacticalMapSource(candidate, layout, source);
                ESPointsMod.LOGGER.info(
                    "战术地图使用本地底图: {} ({}x{} → {} 级金字塔)",
                    candidate.getFileName(), source.getWidth(), source.getHeight(),
                    layout.maxLevel() + 1);
                return result;
            } catch (IOException | RuntimeException error) {
                ESPointsMod.LOGGER.warn("读取本地战术地图失败: {} ({})",
                    candidate, error.toString());
            }
        }
        ESPointsMod.LOGGER.warn(
            "本地战术地图未找到: 期望放在 {} 下（descriptor imagePath='{}' {}x{}），本次回落到服务端瓦片",
            root, descriptor.imagePath(), descriptor.width(), descriptor.height());
        return null;
    }

    /** 候选文件名：优先按底图路径里的目录名/文件名生成，再兜底 esworld/ 下的其他图片。 */
    private static List<Path> candidates(Path root, TacticalMapTileService.Descriptor descriptor) {
        List<Path> result = new ArrayList<>();
        String image = descriptor.imagePath() == null ? "" : descriptor.imagePath().trim();
        if (!image.isEmpty()) {
            String normalized = image.replace('\\', '/');
            String[] segments = normalized.split("/");
            for (int index = segments.length - 1; index >= 0; index--) {
                String segment = segments[index].trim();
                if (segment.isEmpty()) {
                    continue;
                }
                String lower = segment.toLowerCase(java.util.Locale.ROOT);
                int dot = segment.lastIndexOf('.');
                if (dot > 0) {
                    String ext = lower.substring(dot + 1);
                    if (ext.equals("png") || ext.equals("jpg") || ext.equals("jpeg")) {
                        segment = segment.substring(0, dot);
                        lower = segment.toLowerCase(java.util.Locale.ROOT);
                    }
                }
                if (isGeneric(lower)) {
                    continue;
                }
                addAll(result, root, segment);
            }
        }
        addAll(result, root, descriptor.sha256());
        // 地图名兜底 1：从已应用的战术地图 JSON 路径（/data/EsWorld/<地图名>/EsConfig/…）里取
        String mapName = mapNameFromConfig();
        if (!mapName.isEmpty()) {
            addAll(result, root, mapName);
        }
        // 地图名兜底 2：扫描 esworld/ 下的子目录，取各目录里的 map.png
        try (java.util.stream.Stream<Path> dirs = Files.list(root)) {
            dirs.filter(Files::isDirectory)
                .filter(path -> !isGeneric(path.getFileName().toString().toLowerCase(java.util.Locale.ROOT)))
                .sorted()
                .forEachOrdered(dir -> {
                    for (String extension : new String[]{"png", "jpg", "jpeg"}) {
                        Path nested = dir.resolve("map." + extension);
                        if (Files.isRegularFile(nested) && !result.contains(nested)) {
                            result.add(nested);
                        }
                    }
                });
        } catch (IOException ignored) {
            // 目录读不出来就用已有候选
        }
        try (java.util.stream.Stream<Path> files = Files.list(root)) {
            files.filter(Files::isRegularFile)
                .filter(path -> {
                    String name = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                    return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg");
                })
                .sorted()
                .forEachOrdered(result::add);
        } catch (IOException ignored) {
            // 目录读不出来就用已有候选
        }
        return result;
    }

    /** 从已应用的战术地图 JSON 来源路径里取地图名（{@code …/EsWorld/<地图名>/EsConfig/…}）。 */
    private static String mapNameFromConfig() {
        String source;
        try {
            source = com.example.espoints.config.TacticalMapJsonConfig.getInstance().getSource();
        } catch (Throwable ignored) {
            return "";
        }
        if (source == null || source.isBlank()) {
            return "";
        }
        String[] parts = source.replace('\\', '/').split("/");
        for (int index = 0; index + 1 < parts.length; index++) {
            if (parts[index].equalsIgnoreCase("EsWorld")) {
                String name = parts[index + 1].trim();
                if (!name.isEmpty() && !name.equalsIgnoreCase("EsConfig")
                    && !name.equalsIgnoreCase("_template")) {
                    return name;
                }
            }
        }
        return "";
    }

    private static void addAll(List<Path> target, Path root, String name) {
        if (name == null || name.isBlank()) {
            return;
        }
        // 优先 <esworld>/<地图名>/map.png（这是战术地图底图的规范位置）
        for (String extension : new String[]{"png", "jpg", "jpeg"}) {
            Path nested = root.resolve(name).resolve("map." + extension);
            if (!target.contains(nested)) {
                target.add(nested);
            }
        }
        for (String extension : new String[]{"png", "jpg", "jpeg"}) {
            Path file = root.resolve(name + "." + extension);
            if (!target.contains(file)) {
                target.add(file);
            }
        }
    }

    private static boolean isGeneric(String lower) {
        for (String value : GENERIC) {
            if (value.equals(lower)) {
                return true;
            }
        }
        for (String value : SKIP_DIRS) {
            if (value.equals(lower)) {
                return true;
            }
        }
        return false;
    }

    /** 长宽比容差 2%，用来挡掉“投票页缩略图”这类尺寸接近但不是底图的候选。 */
    private static boolean sameAspect(BufferedImage image, TacticalMapPyramidLayout layout) {
        double expected = (double) layout.width() / (double) layout.height();
        double actual = (double) image.getWidth() / (double) image.getHeight();
        if (expected <= 0.0D || Double.isNaN(actual) || actual <= 0.0D) {
            return false;
        }
        return Math.abs(actual - expected) / expected <= 0.02D;
    }

    /** 把本地图缩放到描述符尺寸（服务端算出的尺寸就是权威尺寸，避免等级/裁剪错位）。 */
    private static BufferedImage normalize(BufferedImage decoded, TacticalMapPyramidLayout layout) {
        int width = layout.width();
        int height = layout.height();
        if (decoded.getWidth() == width && decoded.getHeight() == height) {
            return toRgb(decoded);
        }
        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = scaled.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(decoded, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return scaled;
    }

    private static BufferedImage toRgb(BufferedImage source) {
        if (source.getType() == BufferedImage.TYPE_INT_RGB) {
            return source;
        }
        BufferedImage copy = new BufferedImage(
            source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = copy.createGraphics();
        try {
            graphics.drawImage(source, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return copy;
    }

    /** 等级对应整图（按 2 的幂逐级减半，与服务端 {@code TacticalMapPyramidLayout} 一致）。 */
    private synchronized BufferedImage level(int level) {
        if (level < 0 || level >= levelImages.length) {
            return null;
        }
        BufferedImage cached = levelImages[level];
        if (cached != null) {
            return cached;
        }
        BufferedImage previous = level(level - 1);
        if (previous == null) {
            return null;
        }
        int width = layout.levelWidth(level);
        int height = layout.levelHeight(level);
        BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = scaled.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(previous, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        levelImages[level] = scaled;
        return scaled;
    }

    /** 切出一块瓦片并编码成 PNG；越界返回 {@code null}。 */
    public byte[] tilePng(int level, int tileX, int tileY) {
        if (!layout.isValid(level, tileX, tileY)) {
            return null;
        }
        BufferedImage image = level(level);
        if (image == null) {
            return null;
        }
        int width = layout.tileWidth(level, tileX);
        int height = layout.tileHeight(level, tileY);
        int x = tileX * TacticalMapPyramidLayout.TILE_SIZE;
        int y = tileY * TacticalMapPyramidLayout.TILE_SIZE;
        BufferedImage tile = image.getSubimage(x, y, width, height);
        ByteArrayOutputStream out = new ByteArrayOutputStream(64 * 1024);
        try {
            ImageIO.write(tile, "png", out);
            return out.toByteArray();
        } catch (IOException error) {
            ESPointsMod.LOGGER.warn("本地战术地图瓦片编码失败 l{} {}_{} ({})",
                level, tileX, tileY, error.toString());
            return null;
        }
    }

    public void close() {
        synchronized (this) {
            java.util.Arrays.fill(levelImages, null);
        }
    }
}
