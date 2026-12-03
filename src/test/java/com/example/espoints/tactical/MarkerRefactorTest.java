package com.example.espoints.tactical;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import com.example.espoints.client.MarkerCompass;

class MarkerRefactorTest {
    private TacticalMarker order(int slot) {
        return new TacticalMarker(UUID.randomUUID(),TacticalMarkerType.BUILD_HERE,0,64,0,"attack",
            UUID.randomUUID(),"test",0,8,false,slot,2,0,0,-1);
    }
    @Test void teamAndGroupDetermineLinksAndColors(){
        assertTrue(order(0).linksTo(8,2));
        assertTrue(order(1).linksTo(8,1));
        assertFalse(order(1).linksTo(8,2));
        assertFalse(order(0).linksTo(9,1));
        assertEquals(0xFF70B6FF,order(1).colorFor(9));
    }
    @Test void focusAndDistanceRules(){
        assertEquals(30_000,TacticalMarkerType.FOCUS.lifetime(1));
        assertEquals(18,MarkerCompass.distanceLabel(18.3));
        assertEquals(50,MarkerCompass.distanceLabel(61));
        assertEquals(100,MarkerCompass.distanceLabel(76));
    }
}
