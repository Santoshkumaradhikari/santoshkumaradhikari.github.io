package np.com.santoshkumaradhikari.battery;

import static org.junit.Assert.*;

import org.junit.Test;

/** The Now screen keeps its parts between refreshes, and stays still while it is being scrolled. */
public class SmoothScreenTest {
    private static StringBuilder part(Slots s, String key, String value) {
        StringBuilder b = s.reuse(key);
        if (b == null) b = s.made(key, new StringBuilder());
        b.setLength(0); b.append(value);
        return b;
    }

    @Test public void refreshKeepsTheSamePartsAndChangesOnlyValues() {
        Slots s = new Slots();
        s.begin(false); StringBuilder level = part(s, "tile:Level", "80 %"), temp = part(s, "tile:Temperature", "31.0"); s.end();
        s.begin(true); StringBuilder level2 = part(s, "tile:Level", "79 %"), temp2 = part(s, "tile:Temperature", "31.0"); s.end();
        assertSame(level, level2); assertSame(temp, temp2);
        assertEquals("79 %", level.toString()); assertEquals(2, s.size());
    }

    @Test public void aDifferentPartStopsTheRefresh() {
        Slots s = new Slots();
        s.begin(false); part(s, "section:Battery now", ""); part(s, "tile:Level", "80 %"); s.end();
        s.begin(true);
        assertThrows(Slots.Changed.class, () -> part(s, "section:Charge status", ""));
    }

    @Test public void anExtraPartStopsTheRefresh() {
        Slots s = new Slots();
        s.begin(false); part(s, "tile:Level", "80 %"); s.end();
        s.begin(true); part(s, "tile:Level", "80 %");
        assertThrows(Slots.Changed.class, () -> part(s, "tile:Charger limit reported", "3 A"));
    }

    @Test public void aMissingPartStopsTheRefresh() {
        Slots s = new Slots();
        s.begin(false); part(s, "tile:Level", "80 %"); part(s, "tile:Charger limit reported", "3 A"); s.end();
        s.begin(true); part(s, "tile:Level", "80 %");
        assertThrows(Slots.Changed.class, s::end);
    }

    @Test public void startingAgainForgetsTheOldParts() {
        Slots s = new Slots();
        s.begin(false); StringBuilder a = part(s, "tile:Level", "80 %"); s.end();
        s.begin(false); StringBuilder b = part(s, "tile:Level", "80 %"); s.end();
        assertNotSame(a, b); assertEquals(1, s.size());
    }

    @Test public void restingPageIsNotBusy() { assertFalse(new ScrollRest().busy(0)); assertFalse(new ScrollRest().busy(1_000_000)); }

    @Test public void fingerKeepsThePageStillHoweverLongItIsHeld() {
        ScrollRest r = new ScrollRest();
        r.finger(true, 1000);
        assertTrue(r.busy(1000)); assertTrue(r.busy(60_000));
        r.finger(false, 60_000);
        assertTrue(r.busy(60_010)); assertFalse(r.busy(60_000 + ScrollRest.QUIET_MS));
    }

    @Test public void momentumCountsAsScrollingUntilThePageStops() {
        ScrollRest r = new ScrollRest();
        r.finger(true, 0); r.finger(false, 100);
        for (long t = 100; t <= 2100; t += 16) r.moved(t);
        assertTrue(r.busy(2100 + ScrollRest.QUIET_MS - 20)); assertFalse(r.busy(2100 + ScrollRest.QUIET_MS));
    }

    @Test public void leavingTheScreenClearsAFingerThatNeverLifted() {
        ScrollRest r = new ScrollRest();
        r.finger(true, 0); r.moved(10); r.reset();
        assertFalse(r.busy(11));
    }
}
