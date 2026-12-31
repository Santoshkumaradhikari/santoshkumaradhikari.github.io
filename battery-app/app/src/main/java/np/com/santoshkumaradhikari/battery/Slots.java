package np.com.santoshkumaradhikari.battery;

import java.util.ArrayList;
import java.util.List;

/**
 * Remembers the parts of a screen in the order they were made. On a refresh the same steps run again and get the same
 * parts back, so only the values in them change. When a step asks for a different part, the screen needs new parts
 * (the charger was plugged in, a reading appeared): {@link Changed} stops the refresh before anything is mixed up.
 */
final class Slots {
    static final class Changed extends RuntimeException {
        Changed(String was, String now) { super("screen parts changed: " + was + " -> " + now, null, false, false); }
    }

    private final List<String> keys = new ArrayList<>();
    private final List<Object> parts = new ArrayList<>();
    private int at;
    private boolean refreshing;

    /** Call before going through the steps: true to reuse the parts made last time, false to start from nothing. */
    void begin(boolean refresh) {
        refreshing = refresh; at = 0;
        if (!refresh) { keys.clear(); parts.clear(); }
    }

    /** The part made at this step last time, or null when this step has to make it. */
    @SuppressWarnings("unchecked")
    <T> T reuse(String key) {
        if (!refreshing) return null;
        String was = at < keys.size() ? keys.get(at) : "end";
        if (!was.equals(key)) throw new Changed(was, key);
        return (T) parts.get(at++);
    }

    <T> T made(String key, T part) { keys.add(key); parts.add(part); return part; }

    /** Call after the last step: parts that were not asked for again must go too. */
    void end() { if (refreshing && at != keys.size()) throw new Changed(keys.get(at), "end"); }

    int size() { return parts.size(); }
}
