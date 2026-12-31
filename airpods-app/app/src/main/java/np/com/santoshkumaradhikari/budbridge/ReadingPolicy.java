package np.com.santoshkumaradhikari.budbridge;

/** Evidence and freshness rules. A nearby Bluetooth signal is not proof of ownership. */
final class ReadingPolicy {
    static final long BLE_TTL_MS = 45_000;
    static final long LIVE_MS = 45_000;
    static final long CONTROL_TTL_MS = 10 * 60_000;
    private ReadingPolicy() {}

    static boolean sameAdvert(PodState old, PodState reading) {
        return old.source == PodState.Source.BLE && reading.source == PodState.Source.BLE
                && old.model == reading.model
                && ((old.ours && reading.ours) || (old.advertAddress != null
                && old.advertAddress.equals(reading.advertAddress)));
    }

    static boolean trusted(PodState reading) {
        return (reading.source == PodState.Source.AAP && reading.aapConnected && reading.address != null)
                || (reading.source == PodState.Source.BLE && reading.ours && reading.address != null);
    }

    static boolean sameTrustedDevice(PodState old, PodState reading) {
        return trusted(old) && trusted(reading) && old.address.equals(reading.address);
    }

    static boolean shouldExpire(PodState reading, long elapsedMs) {
        if (reading.batterySeen <= 0 || reading.source == PodState.Source.SIMULATED) return false;
        return elapsedMs - reading.batterySeen >= (reading.source == PodState.Source.BLE ? BLE_TTL_MS : CONTROL_TTL_MS);
    }

    static boolean fresh(long stamp, long now, long ttl) {
        return stamp > 0 && stamp <= now && now - stamp < ttl;
    }
    static long stamp(long component, long fallback) { return component > 0 ? component : fallback; }

    /** A report may list only some parts; drop levels of the others once they are too old. */
    static void ageParts(PodState s, long now) {
        if (s.left >= 0 && !fresh(stamp(s.leftSeen,s.batterySeen),now,CONTROL_TTL_MS)) { s.left = PodState.UNKNOWN; s.leftCharging = false; }
        if (s.right >= 0 && !fresh(stamp(s.rightSeen,s.batterySeen),now,CONTROL_TTL_MS)) { s.right = PodState.UNKNOWN; s.rightCharging = false; }
        if (s.caseLevel >= 0 && !fresh(stamp(s.caseSeen,s.batterySeen),now,CONTROL_TTL_MS)) { s.caseLevel = PodState.UNKNOWN; s.caseCharging = false; s.caseStale = false; }
        s.exactBattery = s.source == PodState.Source.AAP && (s.left>=0||s.right>=0||s.caseLevel>=0);
    }

    static void clearBattery(PodState s) {
        s.batterySeen = s.caseSeen = s.leftSeen = s.rightSeen = 0;
        s.leftAway = s.rightAway = s.leftEstimated = s.rightEstimated = s.caseEstimated = false;
        s.leftRecent=s.rightRecent=s.caseRecent=false;
        s.left = s.right = s.caseLevel = PodState.UNKNOWN;
        s.leftDelta=s.rightDelta=s.caseDelta=PodState.UNKNOWN_DELTA;
        s.leftCharging = s.rightCharging = s.caseCharging = s.caseStale = s.exactBattery = false;
    }
}
