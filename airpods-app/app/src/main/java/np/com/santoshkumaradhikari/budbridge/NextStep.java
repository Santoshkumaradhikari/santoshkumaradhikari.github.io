package np.com.santoshkumaradhikari.budbridge;

/** Turns raw evidence into: is anything wrong, and what should the user do next. Plain Java, unit tested. */
final class NextStep {
    static final int NONE = 0, REFRESH = 1, TEST_POPUP = 2, TURN_ON_EAR = 3, HOLD = 4, GESTURES = 5, RENAME = 6;
    static final int OK = 0, WAITING = 1, PROBLEM = 2, UNAVAILABLE = 3;

    /** Facts that are not part of the earbud state. */
    static final class Facts {
        boolean demo, control, bluetoothConnected;
        int adverts, caseAdverts, ownAdverts, earPackets, holdPackets;
        boolean keyKnown;
        long lastLeftAge = -1, lastRightAge = -1; int lastLeft = -1, lastRight = -1;
    }

    final String status, detail; final int tone, action;
    private NextStep(String s, String d, int t, int a) { status = s; detail = d; tone = t; action = a; }

    static NextStep of(int row, FeatureEvidence.Entry e, PodState s, PodState shown, Facts f) {
        if (f.demo) return new NextStep(e.status, e.detail, WAITING, NONE);
        switch (row) {
            case 0: return battery(e, s, shown, f);
            case 1: return popup(e, f);
            case 2: return ear(e, s, f);
            case 3: return new NextStep(e.status, e.detail, e.status.equals("Identified") ? OK : WAITING, NONE);
            case 8:
                if (e.status.equals("Awaiting data")) return new NextStep("Tap to set",
                        (f.holdPackets > 0 ? "The earbuds sent this setting in a form BudBridge does not know."
                                : "These earbuds have not announced this setting.") + " Tap to choose an action for both stems.", WAITING, HOLD);
                return new NextStep(e.status, e.detail, tone(e.status), f.control ? HOLD : NONE);
            case 9:
                if (e.status.equals("Needs permission")) return new NextStep("Tap to allow", "Off until you allow it. Tap, switch on Head Gestures, then allow Phone access so a nod can answer a call.", WAITING, GESTURES);
                if (e.status.equals("Off")) return new NextStep("Off", "Tap to switch on and try the motion test.", WAITING, GESTURES);
                return new NextStep(e.status, e.detail, tone(e.status), f.control ? GESTURES : NONE);
            case 10: return new NextStep(e.status.equals("Can request") ? "Ready" : e.status, e.status.equals("Can request") ? "Tap to rename. Check the new name after reconnecting." : e.detail,
                    e.status.equals("Can request") ? OK : tone(e.status), f.control ? RENAME : NONE);
            default:
                if (row >= 12) return new NextStep(row == 12 ? "Android limit" : "Apple only", e.detail, UNAVAILABLE, NONE);
                return new NextStep(e.status, e.detail, tone(e.status), f.control && tone(e.status) != OK ? REFRESH : NONE);
        }
    }

    private static int tone(String s) {
        switch (s) {
            case "Reported": case "Readback matched": case "Sensor reported": case "Motion reported": case "Posted": case "Card displayed": return OK;
            case "Different value": case "Unconfirmed": case "Write failed": case "Alert blocked": case "Needs permission": return PROBLEM;
            default: return WAITING;
        }
    }

    private static NextStep battery(FeatureEvidence.Entry e, PodState s, PodState b, Facts f) {
        if (!f.control || b.source != PodState.Source.AAP) return new NextStep(e.status, e.detail, tone(e.status), NONE);
        String d = "Left " + side(b.left, b.leftCharging, b.leftEstimated, b.leftRecent, s.leftAway, f.lastLeft, f.lastLeftAge)
                + " · Right " + side(b.right, b.rightCharging, b.rightEstimated, b.rightRecent, s.rightAway, f.lastRight, f.lastRightAge)
                + " · Case " + (FeatureEvidence.level(b.caseLevel) ? (b.caseEstimated ? "about " : "") + b.caseLevel + "%" + (b.caseRecent || b.caseStale ? " (last seen)" : b.caseCharging ? " charging" : "")
                : "shows when an earbud is in the open case") + ".";
        boolean live=(b.left>=0&&!b.leftRecent)||(b.right>=0&&!b.rightRecent)||(b.caseLevel>=0&&!b.caseRecent&&!b.caseStale);
        return new NextStep(live?"Reported":BatteryDisplay.hasLevel(b)?"Last reported":"Awaiting data", d, live?OK:WAITING, REFRESH);
    }

    private static String side(int v, boolean charging, boolean estimated, boolean recent, boolean away, int last, long age) {
        if (FeatureEvidence.level(v)) return (estimated ? "about " : "") + v + "%" + (recent?" (last seen)":charging ? " charging" : "");
        String t = away ? "not connected" : "no reading yet";
        return last >= 0 && age >= 0 ? t + " (was " + last + "%, " + (age < 60 ? "just now" : age / 60 + " min ago") + ")" : t;
    }

    private static NextStep popup(FeatureEvidence.Entry e, Facts f) {
        if (!e.status.equals("Not seen")) return new NextStep(e.status, e.detail, tone(e.status), e.status.equals("Off") ? NONE : TEST_POPUP);
        String d;
        if (f.adverts == 0) d = "This phone has not heard any Apple Bluetooth broadcast yet. BudBridge is trying other scan methods.";
        else if (f.caseAdverts == 0) d = "Scanning works, but no AirPods broadcast was heard. Put both earbuds in, close the lid for 10 seconds, then open it next to the phone.";
        else if (f.ownAdverts == 0) d = "AirPods broadcasts are heard, but none is confirmed as yours yet" + (f.keyKnown ? "." : "; your earbuds have not shared their identity key.")
                + " Open the case right next to the phone.";
        else d = "Your AirPods are being heard. Close the lid for 10 seconds, then open it.";
        return new NextStep(f.adverts == 0 ? "Nothing heard" : f.ownAdverts > 0 ? "Ready" : "Try it", d, f.ownAdverts > 0 ? OK : WAITING, TEST_POPUP);
    }

    private static NextStep ear(FeatureEvidence.Entry e, PodState s, Facts f) {
        if (e.status.equals("Off")) return new NextStep("Off", "Tap to pause music when you take an earbud out.", WAITING, TURN_ON_EAR);
        if (e.status.equals("Sensor reported")) {
            int worn = (s.leftInEar ? 1 : 0) + (s.rightInEar ? 1 : 0);
            String where = s.primaryKnown || worn != 1 ? "Left " + (s.leftInEar ? "in ear" : "out") + ", right " + (s.rightInEar ? "in ear" : "out")
                    : "One earbud in, one out";
            return new NextStep(e.status, where + ". Play music and take one out to check that it pauses.", OK, NONE);
        }
        if (!f.control) return new NextStep("Needs connection", "Connect your earbuds first.", WAITING, NONE);
        return new NextStep("Take one out", (f.earPackets > 0 ? "A report arrived in a form BudBridge does not know."
                : "The earbuds only report this when it changes.") + " Take one earbud out, wait two seconds, and put it back.", WAITING, NONE);
    }
}
