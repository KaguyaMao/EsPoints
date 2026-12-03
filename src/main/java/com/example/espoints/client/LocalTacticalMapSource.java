package com.example.espoints.client;

import com.example.espoints.tile.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

/** Reuses the installed original without requesting or trusting an unrelated image. */
final class LocalTacticalMapSource {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(job -> {
        var worker=new Thread(job,"ESPoints-LocalMap"); worker.setDaemon(true); return worker;
    });
    private static final long MAX_FILE_BYTES=80L*1024*1024;
    private BufferedImage original, scaled;
    private int scaledLevel=-1;

    private LocalTacticalMapSource(BufferedImage original) { this.original=original; }

    static CompletableFuture<LocalTacticalMapSource> open(Path gameDir,String mapFolder,TacticalMapTileService.Descriptor desc) {
        return CompletableFuture.supplyAsync(() -> load(gameDir,mapFolder,desc),IO);
    }

    private static LocalTacticalMapSource load(Path gameDir,String mapFolder,TacticalMapTileService.Descriptor desc) {
        try {
            Path root=gameDir.resolve("EsWorld").toRealPath();
            Path relative=Path.of(desc.imagePath()).normalize();
            if(relative.isAbsolute() || relative.startsWith("..") || relative.toString().isBlank()) return null;
            var folders=new LinkedHashSet<Path>();
            if(mapFolder!=null){
                Path selected=root.resolve(mapFolder).normalize();
                if(root.equals(selected.getParent())) folders.add(selected);
            }
            try(var stream=Files.list(root)){ stream.filter(Files::isDirectory).limit(128).forEach(folders::add); }
            int w=desc.width(),h=desc.height();
            if(w<1 || h<1 || w>30_000 || h>30_000 || (long)w*h>100_000_000L)return null;
            var candidates=new LinkedHashSet<Path>();
            for(var folder:folders) {
                candidates.add(folder.resolve("EsConfig").resolve(relative));
                candidates.add(folder.resolve(relative));
                candidates.add(folder.resolve("map.png"));
            }
            for(var path:candidates) {
                if(!Files.isRegularFile(path))continue;
                try {
                    var actual=path.toRealPath();
                    if(!actual.startsWith(root) || Files.size(actual)>MAX_FILE_BYTES) continue;
                    try(var in=new DataInputStream(Files.newInputStream(actual))) {
                        byte[] header=in.readNBytes(24);
                        if(header.length<24 || ByteBuffer.wrap(header).getLong()!=0x89504e470d0a1a0aL
                            || ByteBuffer.wrap(header).getInt(16)!=w || ByteBuffer.wrap(header).getInt(20)!=h)continue;
                    }
                    MessageDigest sha=MessageDigest.getInstance("SHA-256");
                    try(var in=new java.security.DigestInputStream(Files.newInputStream(actual),sha)){
                        in.transferTo(OutputStream.nullOutputStream());
                    }
                    if(!HexFormat.of().formatHex(sha.digest()).equals(desc.sha256()))continue;
                    var image=ImageIO.read(actual.toFile());
                    if(image!=null && image.getWidth()==w && image.getHeight()==h) return new LocalTacticalMapSource(image);
                } catch(IOException ignored) { /* try the next installed file */ }
            }
        } catch(Exception ignored) { /* Remote tiles remain available. */ }
        return null;
    }

    CompletableFuture<byte[]> tile(TacticalMapPyramidLayout layout,TacticalMapTileKey key) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                int level=key.level(), width=layout.tileWidth(level,key.x()), height=layout.tileHeight(level,key.y());
                BufferedImage image=original;
                if(level!=0){
                    if(level!=scaledLevel){
                        if(scaled!=null) scaled.flush();
                        scaled=TacticalMapImageScaler.scale(original,layout.levelWidth(level),layout.levelHeight(level));
                        scaledLevel=level;
                    }
                    image=scaled;
                }
                int x=key.x()*TacticalMapPyramidLayout.TILE_SIZE,y=key.y()*TacticalMapPyramidLayout.TILE_SIZE;
                try(var out=new ByteArrayOutputStream()){
                    if(!ImageIO.write(image.getSubimage(x,y,width,height),"PNG",out))return null;
                    return out.toByteArray();
                }
            } catch(IOException | RuntimeException ignored){return null;}
        },IO);
    }
}
