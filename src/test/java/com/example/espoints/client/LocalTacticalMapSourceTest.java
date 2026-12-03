package com.example.espoints.client;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import com.example.espoints.tile.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LocalTacticalMapSourceTest {
    @TempDir Path game;

    @Test void loadsAnExactInstalledOriginalAndRejectsDifferentContent() throws Exception {
        var dir=Files.createDirectories(game.resolve("EsWorld/示例地图"));
        var png=dir.resolve("map.png");
        var image=new BufferedImage(600,300,BufferedImage.TYPE_INT_ARGB);
        image.setRGB(514,8,0xff86bb23);
        assertTrue(ImageIO.write(image,"png",png.toFile()));
        var layout=new TacticalMapPyramidLayout(600,300);
        var hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(png)));
        var descriptor=new TacticalMapTileService.Descriptor(1,"missing.png",hash,600,300,512,layout.maxLevel());
        var source=LocalTacticalMapSource.open(game,"示例地图",descriptor).get(5,TimeUnit.SECONDS);
        assertNotNull(source);
        var bytes=source.tile(layout,new TacticalMapTileKey(1,0,1,0)).get(5,TimeUnit.SECONDS);
        var tile=ImageIO.read(new ByteArrayInputStream(bytes));
        assertEquals(88,tile.getWidth());
        assertEquals(0xff86bb23,tile.getRGB(2,8));
        var other=new TacticalMapTileService.Descriptor(1,"map.png","0".repeat(64),600,300,512,layout.maxLevel());
        assertNull(LocalTacticalMapSource.open(game,"示例地图",other).get(5,TimeUnit.SECONDS));
    }
}
