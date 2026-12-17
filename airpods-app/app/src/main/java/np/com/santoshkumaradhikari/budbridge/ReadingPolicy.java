package np.com.santoshkumaradhikari.budbridge;

/** Evidence and freshness rules. A nearby Bluetooth signal is not proof of ownership. */
final class ReadingPolicy {
    static final long BLE_TTL_MS = 45_000;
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

    static void clearBattery(PodState s) {
        s.batterySeen = s.caseSeen = 0;
        s.left = s.right = s.caseLevel = PodState.UNKNOWN;
        s.leftCharging = s.rightCharging = s.caseCharging = s.caseStale = s.exactBattery = false;
    }
}
