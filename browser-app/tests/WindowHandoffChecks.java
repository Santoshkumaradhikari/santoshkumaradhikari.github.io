package np.com.santoshkumaradhikari.browser.gecko;

/** Executable state tests of the exact handler used by GeckoBrowserActivity. */
final class WindowHandoffChecks {
    private static int checks;
    private static void check(WindowHandoff.Decision actual, WindowHandoff.Decision expected, String why) {
        checks++;
        if (actual != expected) throw new AssertionError(why + ": " + actual + " != " + expected);
    }
    public static void main(String[] args) {
        WindowHandoff.Decision wait = WindowHandoff.Decision.WAIT;
        WindowHandoff.Decision ready = WindowHandoff.Decision.READY;
        WindowHandoff.Decision discard = WindowHandoff.Decision.DISCARD;

        WindowHandoff child = new WindowHandoff(1000);
        // The failing interleaving: the UI callback executes before Gecko consumes the result.
        check(child.step(false, true, 1000), wait, "UI runs before Gecko opens");
        check(child.step(false, true, 1025), wait, "never open an unadopted child");
        check(child.step(true, true, 1040), ready, "engine opens before foreground selection");
        check(child.step(true, true, 1041), discard, "no duplicate promotion");

        WindowHandoff immediate = new WindowHandoff(2000);
        check(immediate.step(true, true, 2000), ready, "engine opens first");
        WindowHandoff ownerClosed = new WindowHandoff(3000);
        check(ownerClosed.step(false, false, 3001), wait, "retain opener until engine result");
        check(ownerClosed.step(true, false, 3010), discard, "close adopted cancelled child");

        WindowHandoff childClosed = new WindowHandoff(4000);
        childClosed.cancel();
        check(childClosed.step(false, true, 4001), wait, "cancel while awaiting adoption");
        check(childClosed.step(true, true, 4020), discard, "cancel prevents resurrection");
        WindowHandoff timeout = new WindowHandoff(10000);
        check(timeout.step(false, true, 14999), wait, "bounded wait");
        check(timeout.step(false, true, 15000), discard, "timeout without app open");
        check(timeout.step(true, true, 15001), discard, "expired handoff cannot be promoted");

        WindowHandoff cancelledTimeout = new WindowHandoff(30000);
        cancelledTimeout.cancel();
        check(cancelledTimeout.step(false, false, 30001), wait, "cancel waits briefly");
        check(cancelledTimeout.step(false, false, 35000), discard, "cancel timeout");

        WindowHandoff one = new WindowHandoff(50000), two = new WindowHandoff(50000);
        check(one.step(false, true, 50025), wait, "first window pending");
        check(two.step(true, true, 50025), ready, "second independently adopted");
        one.cancel();
        check(one.step(true, true, 50050), discard, "first cancelled independently");
        check(two.step(true, true, 50050), discard, "second cannot be promoted twice");

        // Repeat the race with different scheduling delays (all should wait, then promote once).
        for (int delay=0; delay<250; delay++) {
            WindowHandoff race = new WindowHandoff(0);
            check(race.step(false, true, delay), wait, "early UI callback");
            check(race.step(true, true, delay+1), ready, "engine acknowledgement");
            check(race.step(true, true, delay+2), discard, "idempotent result");
        }
        System.out.println(checks + " deterministic new-window handoff checks passed");
    }
}
