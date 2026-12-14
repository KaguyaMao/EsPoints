package com.example.espoints.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SubscriptionViewportBoundsTest {

    @Test
    void rejectsNonFiniteViewportAndOversizedResolutionOnDecode() {
        FriendlyByteBuf nanBuf = new FriendlyByteBuf(Unpooled.buffer());
        nanBuf.writeBoolean(true);
        nanBuf.writeDouble(Double.NaN);
        nanBuf.writeDouble(0.0);
        nanBuf.writeDouble(1.0);
        nanBuf.writeDouble(1.0);
        nanBuf.writeVarInt(512);
        nanBuf.writeVarInt(512);
        assertThrows(IllegalArgumentException.class,
            () -> TacticalMapSubscriptionMessage.decode(nanBuf));

        FriendlyByteBuf hugeScreenBuf = new FriendlyByteBuf(Unpooled.buffer());
        hugeScreenBuf.writeBoolean(true);
        hugeScreenBuf.writeDouble(0.0);
        hugeScreenBuf.writeDouble(0.0);
        hugeScreenBuf.writeDouble(1.0);
        hugeScreenBuf.writeDouble(1.0);
        hugeScreenBuf.writeVarInt(65536);
        hugeScreenBuf.writeVarInt(512);
        assertThrows(IllegalArgumentException.class,
            () -> TacticalMapSubscriptionMessage.decode(hugeScreenBuf));
    }

    @Test
    void clampsNormalizedViewportAndScreenBoundsInConstructor() {
        TacticalMapSubscriptionMessage msg = new TacticalMapSubscriptionMessage(
            true, 0.8, -0.5, 0.2, 1.5, 99999, -10);
        assertEquals(0.2, msg.minX());
        assertEquals(0.8, msg.maxX());
        assertEquals(0.0, msg.minY());
        assertEquals(1.0, msg.maxY());
        assertEquals(TacticalMapSubscriptionMessage.MAX_SCREEN_DIMENSION, msg.screenWidth());
        assertEquals(1, msg.screenHeight());
    }

    @Test
    void rejectsNegativeArtilleryZoneCount() {
        FriendlyByteBuf negativeCount = new FriendlyByteBuf(Unpooled.buffer());
        negativeCount.writeVarInt(-1);
        assertThrows(IllegalArgumentException.class,
            () -> SyncArtilleryZonesMessage.decode(negativeCount));
    }
}
