package np.com.santoshkumaradhikari.budbridge;

import org.junit.Test;
import static org.junit.Assert.*;
import static np.com.santoshkumaradhikari.budbridge.CasePopupPolicy.*;
import static np.com.santoshkumaradhikari.budbridge.PodState.Lid.*;

public class CasePopupPolicyTest {
    private PodState reading(String address, PodState.Lid lid, int signal, boolean ours) {
        PodState s = new PodState();
        s.advertAddress = address; s.lid = lid; s.rssi = signal; s.ours = ours;
        return s;
    }
    @Test public void unknownOwnerCanShowNearbyWithoutClaimingOwnership() {
        CasePopupPolicy p = new CasePopupPolicy();
        PodState s = reading("fresh", OPEN, -80, false);
        assertEquals(IGNORE, p.feed(s, false, false, 1_000, -68));
        s.rssi = -60;
        assertEquals(SHOW, p.feed(s, false, false, 1_200, -68));
        assertEquals(UPDATE, p.feed(s, false, false, 1_300, -68));
        assertFalse(s.ours); assertNull(s.address);
    }
    @Test public void cannotDismissOrUpdateWithOtherNearbyCase() {
        CasePopupPolicy p = new CasePopupPolicy();
        assertEquals(SHOW, p.feed(reading("A", OPEN, -60, false), false, false, 1_000, -68));
        assertEquals(IGNORE, p.feed(reading("B", CLOSED, -44, false), false, false, 1_300, -68));
        assertEquals(IGNORE, p.feed(reading("B", OPEN, -41, false), false, false, 1_500, -68));
        assertEquals(DISMISS, p.feed(reading("A", CLOSED, -60, false), false, false, 2_000, -68));
        assertEquals(SHOW, p.feed(reading("A", OPEN, -60, false), false, false, 6_000, -68));
    }
    @Test public void knownOwnerOnlyAndAddressRotationKeepsSinglePopup() {
        CasePopupPolicy p = new CasePopupPolicy();
        assertEquals(IGNORE, p.feed(reading("B", OPEN, -41, false), true, false, 1_000, -68));
        assertEquals(SHOW, p.feed(reading("1", OPEN, -75, true), true, false, 1_500, -68));
        assertEquals(UPDATE, p.feed(reading("2", OPEN, -75, true), true, false, 1_600, -68));
        assertEquals(DISMISS, p.feed(reading("2", NOT_IN_CASE, -70, true), true, false, 2_000, -68));
    }
    @Test public void silenceCanRearmAndSimulatorIsSeparate() {
        CasePopupPolicy p = new CasePopupPolicy();
        assertEquals(SHOW, p.feed(reading("A", OPEN, -60, false), false, false, 1_000, -68));
        assertEquals(SHOW, p.feed(reading("A", OPEN, -60, false), false, false, 12_000, -68));
        assertEquals(SHOW, p.feed(reading(null, OPEN, -95, false), false, true, 12_010, -68));
        assertEquals(SHOW, p.feed(reading("A", OPEN, -60, false), false, false, 12_020, -68));
    }
    @Test public void parserFindsCasePacketAfterAnotherAppleRecord() {
        byte[] data = Aap.hex("01 01 00 07 19 01 14 20 44 AA 35 31 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00 00");
        PodState s = Proximity.parse(data, -60, 0);
        assertNotNull(s); assertEquals(OPEN, s.lid);
    }
}
