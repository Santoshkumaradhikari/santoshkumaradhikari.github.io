package np.com.santoshkumaradhikari.budbridge;

import static org.junit.Assert.*;

import org.junit.Test;

public class ParserTest {
    private static PodState ble(String hex) { return Proximity.parse(Aap.hex(hex), -40, 0); }

    @Test public void sampleBothInEars() {
        PodState s = ble(Sim.SAMPLES[0][1]);
        assertNotNull(s);
        assertEquals("AirPods Pro 2", s.model.name);
        assertEquals(90, s.left); assertEquals(80, s.right);
        assertEquals(PodState.UNKNOWN, s.caseLevel);
        assertTrue(s.leftInEar); assertTrue(s.rightInEar);
        assertFalse(s.leftInCase || s.rightInCase);
        assertEquals(PodState.Lid.NOT_IN_CASE, s.lid);
        assertTrue(s.leftPrimary);
    }

    @Test public void sampleBothInCaseLidOpen() {
        PodState s = ble(Sim.SAMPLES[1][1]);
        assertEquals(100, s.left); assertEquals(100, s.right); assertEquals(50, s.caseLevel);
        assertTrue(s.leftCharging); assertTrue(s.rightCharging); assertFalse(s.caseCharging);
        assertTrue(s.leftInCase && s.rightInCase);
        assertFalse(s.leftInEar || s.rightInEar);
        assertEquals(PodState.Lid.OPEN, s.lid);
    }

    @Test public void sampleOneInEarOneInCase() {
        PodState s = ble(Sim.SAMPLES[2][1]);
        assertEquals("AirPods Pro 2 (USB-C)", s.model.name);
        assertEquals(70, s.left); assertEquals(60, s.right); assertEquals(80, s.caseLevel);
        assertTrue(s.leftInEar); assertFalse(s.rightInEar);
        assertTrue(s.rightInCase); assertFalse(s.leftInCase);
        assertTrue(s.rightCharging); assertFalse(s.leftCharging);
        assertEquals(PodState.Lid.UNKNOWN, s.lid); // lid byte from the outside bud is stale
    }

    @Test public void builderRoundTripsAllCombinations() {
        for (int mask = 0; mask < 64; mask++) {
            boolean lp = (mask & 1) != 0, lEar = (mask & 2) != 0, rEar = (mask & 4) != 0;
            boolean lCase = (mask & 8) != 0 && !lEar, rCase = (mask & 16) != 0 && !rEar, lid = (mask & 32) != 0;
            byte[] f = Proximity.build(0x1420, lp, 40, 70, 30, lCase, rCase, false, lEar, rEar, lCase, rCase, lid);
            PodState s = Proximity.parse(f, -50, 0);
            String m = "mask " + mask;
            assertEquals(m, 40, s.left); assertEquals(m, 70, s.right);
            assertEquals(m, lEar, s.leftInEar); assertEquals(m, rEar, s.rightInEar);
            assertEquals(m, lCase, s.leftCharging); assertEquals(m, rCase, s.rightCharging);
            if (lCase && rCase) assertEquals(m, lid ? PodState.Lid.OPEN : PodState.Lid.CLOSED, s.lid);
            if (!lCase && !rCase) assertEquals(m, PodState.Lid.NOT_IN_CASE, s.lid);
        }
    }

    @Test public void ignoresOtherAppleMessages() {
        assertNull(ble("10 05 01 18 2F 6A 41"));                    // nearby info only
        assertNotNull(ble("10 05 01 18 2F 6A 41 " + Sim.SAMPLES[0][1])); // proximity after another TLV
        assertNull(ble("07 19 07 14 20 2A 89 0F 31 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00")); // other prefix
        assertNull(ble("07 19 01 14"));                                // truncated
        assertNull(Proximity.parse(null, 0, 0));
    }

    @Test public void aapBatteryFromDocs() {
        PodState s = new PodState();
        Aap.Event e = Aap.apply(Aap.hex(Sim.SAMPLES[3][1]), s);
        assertTrue(e.battery);
        assertEquals(100, s.right); assertFalse(s.rightCharging);
        assertEquals(99, s.left); assertTrue(s.leftCharging);
        assertEquals(17, s.caseLevel); assertFalse(s.caseCharging);
        assertTrue(s.exactBattery);
    }

    @Test public void aapInfo() {
        PodState s = new PodState();
        Aap.apply(Aap.hex(Sim.SAMPLES[4][1]), s);
        assertEquals("AirPods Pro", s.name);
        assertEquals("A3048", s.modelNumber);
        assertEquals("QXNRHHYXP6", s.serial);
        assertEquals("61.1868", s.firmware);
        assertEquals("AirPods Pro 2 (USB-C)", Models.byModelNumber(s.modelNumber, Models.UNKNOWN_MODEL).name);
    }

    @Test public void aapControlsEarAndConvo() {
        PodState s = new PodState();
        Aap.apply(Aap.hex("04 00 04 00 09 00 0D 04 00 00 00"), s);
        assertEquals(Aap.MODE_ADAPTIVE, s.listeningMode);
        Aap.apply(Aap.hex("04 00 04 00 09 00 28 02 00 00 00"), s);
        assertEquals(0, s.caEnabled);
        Aap.apply(Aap.hex("04 00 04 00 09 00 16 05 01 00 00"), s);
        assertEquals(Aap.HOLD_ASSISTANT, s.holdRight); assertEquals(Aap.HOLD_NOISE, s.holdLeft);
        Aap.apply(Aap.hex("04 00 04 00 06 00 00 01"), s);
        assertTrue(s.leftInEar); assertFalse(s.rightInEar);
        Aap.apply(Aap.hex("04 00 04 00 06 00 02 02"), s);
        assertTrue(s.leftInCase && s.rightInCase);
        assertTrue(Aap.apply(Aap.hex(Sim.SAMPLES[6][1]), s).convoLevel);
        assertEquals(1, s.caVolumeLevel);
        assertNull(Aap.apply(Aap.hex("01 02 03"), s));
    }

    @Test public void outgoingPacketsMatchDocs() {
        assertEquals("04 00 04 00 09 00 0D 02 00 00 00", Aap.toHex(Aap.listeningMode(Aap.MODE_ANC)));
        assertEquals("04 00 04 00 09 00 28 01 00 00 00", Aap.toHex(Aap.conversationalAwareness(true)));
        assertEquals("04 00 04 00 09 00 2E 64 00 00 00", Aap.toHex(Aap.adaptiveLevel(150)));
        assertEquals("04 00 04 00 0F 00 FF FF FF FF", Aap.toHex(Aap.requestNotifications()));
        assertEquals("04 00 04 00 1A 00 01 02 00 48 69", Aap.toHex(Aap.rename("Hi")));
        assertEquals("00 00 04 00 01 00 02 00 00 00 00 00 00 00 00 00", Aap.toHex(Aap.handshake()));
    }

    @Test public void headGestures() {
        for (boolean nod : new boolean[]{true, false}) {
            HeadGestures g = new HeadGestures();
            int base = 1200, got = HeadGestures.NONE;
            long t = 0;
            for (int i = 0; i < 8; i++) g.feed(0, base, base, t += 30);
            int[] sw = {0, 2600, 0, -2600, 0};
            for (int v : sw) {
                int r = nod ? g.feed(0, base + v, base + v, t += 160) : g.feed(0, base + v, base - v, t += 160);
                if (r != HeadGestures.NONE) got = r;
            }
            assertEquals(nod ? HeadGestures.NOD : HeadGestures.SHAKE, got);
        }
        // small movements are not gestures
        HeadGestures g = new HeadGestures();
        long t = 0; int got = 0;
        for (int i = 0; i < 40; i++) got |= g.feed(0, 1200 + (i % 2 == 0 ? 600 : -600), 1200, t += 100);
        assertEquals(HeadGestures.NONE, got);
    }

    @Test public void modelNumbers() {
        assertEquals(0x2720, Models.byModelNumber("A3064", Models.UNKNOWN_MODEL).code);
        assertEquals(0x2420, Models.byModelNumber(" a3048 ", Models.UNKNOWN_MODEL).code);
        assertEquals(0x1D20, Models.byModelNumber("A3158", Models.UNKNOWN_MODEL).code);
        assertSame(Models.UNKNOWN_MODEL, Models.byModelNumber("A9999", Models.UNKNOWN_MODEL));
        assertFalse(Models.byCode(0x0E20).has(Models.ADAPTIVE));   // AirPods Pro (1st gen): no Adaptive
        assertTrue(Models.byCode(0x2D20).has(Models.CONVO));       // AirPods Max 2
        assertFalse(Models.byCode(0x0A20).has(Models.HEAD_GESTURES));
        assertTrue(Models.byCode(0x3620).has(Models.ANC));
    }

    @Test public void earReportFollowsPrimaryBud() {
        PodState s = new PodState();
        s.leftPrimary = false; // right bud has the microphone: first byte is the right bud
        Aap.apply(Aap.hex("04 00 04 00 06 00 00 02"), s);
        assertTrue(s.rightInEar); assertFalse(s.leftInEar); assertTrue(s.leftInCase);
        s.leftPrimary = true;
        Aap.apply(Aap.hex("04 00 04 00 06 00 00 01"), s);
        assertTrue(s.leftInEar); assertFalse(s.rightInEar); assertFalse(s.rightInCase);
    }

    @Test public void shortOrForeignPacketsAreIgnored() {
        PodState s = new PodState();
        assertNull(Aap.apply(new byte[]{4, 0, 4, 0}, s));
        assertNull(Aap.apply(Aap.hex("04 00 04 00 04 00"), s));          // battery with no count
        assertNull(Aap.apply(Aap.hex("01 00 04 00 09 00 0D 02 00"), s));  // wrong header
        Aap.Event e = Aap.apply(Aap.hex("04 00 04 00 04 00 05 04 01 50"), s); // count says 5, data for less
        assertNotNull(e);
        assertEquals(-1, s.left); // incomplete entry not used
    }

    @Test public void noiseControlPacketsMatchLibrePods() {
        // header 04 00 04 00, opcode 09 00, id, 4 data bytes = 11 bytes
        assertEquals("04 00 04 00 09 00 0D 01 00 00 00", Aap.toHex(Aap.listeningMode(Aap.MODE_OFF)));
        assertEquals("04 00 04 00 09 00 0D 02 00 00 00", Aap.toHex(Aap.listeningMode(Aap.MODE_ANC)));
        assertEquals("04 00 04 00 09 00 0D 03 00 00 00", Aap.toHex(Aap.listeningMode(Aap.MODE_TRANSPARENCY)));
        assertEquals("04 00 04 00 09 00 0D 04 00 00 00", Aap.toHex(Aap.listeningMode(Aap.MODE_ADAPTIVE)));
        assertEquals("04 00 04 00 09 00 34 01 00 00 00", Aap.toHex(Aap.allowOff(true)));
        assertEquals(Aap.CONTROL_LEN, Aap.listeningMode(Aap.MODE_ANC).length);
        assertEquals("00 00 04 00 01 00 02 00 00 00 00 00 00 00 00 00", Aap.toHex(Aap.handshake()));
        assertEquals("04 00 04 00 4D 00 D7 00 00 00 00 00 00 00", Aap.toHex(Aap.featureFlags()));
        assertEquals("04 00 04 00 0F 00 FF FF FF FF", Aap.toHex(Aap.requestNotifications()));
        PodState s = new PodState();
        Aap.apply(Aap.hex("04 00 04 00 09 00 0D 03 00 00 00"), s);
        assertEquals(Aap.MODE_TRANSPARENCY, s.listeningMode);
    }
}
