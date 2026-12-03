package com.example.espoints.network;

import com.example.espoints.tactical.TacticalMarker;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MarkerStrokeCodecTest {
    @Test void retainsAnOrderedStrokeAndRejectsExcessPointCounts() {
        var points=List.of(new TacticalMarker.StrokePoint(3,4),new TacticalMarker.StrokePoint(7.25,9),
            new TacticalMarker.StrokePoint(3,4));
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try {
            MarkerStrokeCodec.write(buf,points);
            assertEquals(points, MarkerStrokeCodec.read(buf));
            assertEquals(0,buf.readableBytes());
            buf.clear();
            buf.writeVarInt(TacticalMarker.MAX_STROKE_POINTS+1);
            assertThrows(IllegalArgumentException.class,()->MarkerStrokeCodec.read(buf));
        } finally {buf.release();}
    }
}
