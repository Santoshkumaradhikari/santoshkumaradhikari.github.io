package np.com.santoshkumaradhikari.budbridge;

/** Everything we know about the earbuds right now. Plain fields, copied on every change. */
public final class PodState implements Cloneable {
    public static final int UNKNOWN = -1;

    public enum Lid { OPEN, CLOSED, NOT_IN_CASE, UNKNOWN }

    /** Where the numbers came from. BLE = public adverts (no root), AAP = the full control channel. */
    public enum Source { NONE, BLE, AAP, SIMULATED }

    public Source source = Source.NONE;
    public Models.Model model = Models.UNKNOWN_MODEL;
    public String name = null;           // from AAP device info, or the Bluetooth name
    public String address = null;        // classic Bluetooth address when connected
    public int rssi = 0;
    /** The advert was proven to come from our own earbuds (their address matched our stored key). */
    public boolean ours;
    public long lastSeen = 0;
    long caseSeen;
    long connectionSequence;           // current control session, for queued event isolation
    long batterySeen;                  // monotonic elapsed time; not used as a wall-clock timestamp
    String advertAddress;              // in memory only; never an assertion of ownership

    // Battery, 0..100 or UNKNOWN. From BLE these are steps of 10; AAP may report in 1 percentage point increments; neither is a precision claim.
    public int left = UNKNOWN, right = UNKNOWN, caseLevel = UNKNOWN;
    public boolean leftCharging, rightCharging, caseCharging;
    public boolean exactBattery;          // true if a valid AAP battery report has been received
    public boolean caseStale;             // case level is the last one seen (no bud in the case now)

    boolean leftAway, rightAway;          // the earbuds said this one is not connected
    int leftDelta=UNKNOWN_DELTA,rightDelta=UNKNOWN_DELTA,caseDelta=UNKNOWN_DELTA;
    static final int UNKNOWN_DELTA=Integer.MIN_VALUE;
    long leftSeen, rightSeen;             // monotonic time of the last valid level
    /** Display copies only: filled from our own earbuds' broadcast, in steps of 10. */
    boolean leftEstimated, rightEstimated, caseEstimated;
    boolean leftRecent, rightRecent, caseRecent; // display-only, not current charging evidence
    boolean primaryKnown;                 // left/right order confirmed by our own earbuds' broadcast

    public boolean leftInEar, rightInEar;
    public boolean leftInCase, rightInCase;
    public boolean leftPrimary = true;    // which bud has the microphone
    public Lid lid = Lid.UNKNOWN;
    public int color = UNKNOWN;

    // Only filled when the AAP channel is open.
    public boolean aapConnected;
    boolean confirmedEarReport, confirmedHeadReport;
    public int listeningMode = UNKNOWN;   // Aap.MODE_*
    public int caEnabled = UNKNOWN;       // 1 on, 0 off
    public int adaptiveLevel = UNKNOWN;   // 0..100
    public int holdLeft = UNKNOWN, holdRight = UNKNOWN; // Aap.HOLD_*
    public int cycleMask = UNKNOWN;       // Aap.CYCLE_* bits
    public int offAllowed = UNKNOWN;
    public int oneBudAnc = UNKNOWN;
    public int caVolumeLevel = UNKNOWN;   // last conversational awareness level (1..9)
    public String modelNumber, serial, firmware;

    public boolean isWorn() { return leftInEar || rightInEar; }
    public boolean bothInEar() { return leftInEar && rightInEar; }

    @Override public PodState clone() {
        try { return (PodState) super.clone(); } catch (CloneNotSupportedException e) { throw new AssertionError(e); }
    }

    public String displayName() {
        if (name != null && !name.isEmpty()) return name;
        return model.name;
    }
}
