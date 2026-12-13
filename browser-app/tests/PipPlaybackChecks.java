package np.com.santoshkumaradhikari.browser;

/** Focused lifecycle regression checks; intentionally has no Android SDK dependency. */
public final class PipPlaybackChecks {
    private static int checks;
    private static void check(boolean value) {
        if (!value) throw new AssertionError("PiP lifecycle check " + (checks + 1));
        checks++;
    }

    public static void main(String[] args) {
        PipPlayback<Object> state = new PipPlayback<>();
        Object tab = new Object();

        state.prepare(tab, 100);
        state.enter(tab, true, 200);
        check(state.wants(tab));
        check(state.shouldKeepRendererImportant(tab, false, false, true));

        state.interrupted(tab);
        check(state.shouldKeepRendererImportant(tab, false, false, true));
        check(state.tryRecover(tab, 300));

        state.command(false);
        check(!state.wants(tab));
        check(!state.shouldKeepRendererImportant(tab, false, false, true));

        state.command(true);
        check(state.wants(tab));
        check(state.shouldKeepRendererImportant(tab, false, false, true));
        check(!state.shouldKeepRendererImportant(new Object(), true, false, true));

        state.clear();
        check(state.shouldKeepRendererImportant(tab, true, true, false));
        check(!state.shouldKeepRendererImportant(tab, true, false, false));
        check(!state.shouldKeepRendererImportant(tab, false, true, false));

        System.out.println(checks + " PiP lifecycle checks passed");
    }
}
