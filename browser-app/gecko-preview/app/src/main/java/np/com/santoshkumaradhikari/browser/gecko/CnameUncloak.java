package np.com.santoshkumaradhikari.browser.gecko;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * CNAME uncloaking, as in Brave. Some trackers hide behind a site's own subdomain (metrics.example.com) whose DNS
 * record points to the tracker (example.tracker-cloud.net). Filter lists name the tracker, not every site's alias,
 * so the app asks the phone's DNS resolver for the alias chain and checks the real name too.
 *
 * Only first-party subdomains are looked up, each at most once per 30 minutes, with a 250 ms limit. The query goes
 * to the same resolver Gecko itself uses for that page, so nobody learns a name they would not have seen anyway;
 * for that reason it is skipped when Secure DNS (DNS over HTTPS) or Tor is on. Needs Android 10 or newer.
 */
final class CnameUncloak {
    private CnameUncloak() { }

    static final int TIMEOUT_MS = 250;
    private static final long TTL_MS = 30 * 60 * 1000L;
    private static final String NONE = "";
    private static final Map<String, Object[]> cache = new LinkedHashMap<String, Object[]>(256, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Object[]> e) { return size() > 3000; }
    };
    static volatile long lookups, uncloaked, blocked, timeouts;

    static boolean supported() { return android.os.Build.VERSION.SDK_INT >= 29; }

    /** The last name in host's CNAME chain, or null (no alias, not known yet, or lookups unavailable). */
    static String canonical(String host) {
        if (host == null || host.isEmpty() || android.os.Build.VERSION.SDK_INT < 29) return null;
        host = host.toLowerCase(Locale.ROOT);
        synchronized (cache) {
            Object[] hit = cache.get(host);
            if (hit != null && System.currentTimeMillis() < (Long) hit[1]) return NONE.equals(hit[0]) ? null : (String) hit[0];
        }
        String found = Api29.query(host);
        synchronized (cache) { cache.put(host, new Object[]{found == null ? NONE : found, System.currentTimeMillis() + TTL_MS}); }
        if (found != null) uncloaked++;
        return found;
    }

    // Isolate API-29-only types so Android 8/9 never load them.
    @androidx.annotation.RequiresApi(29)
    private static final class Api29 {
    private static String query(String host) {
        lookups++;
        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<String> out = new AtomicReference<>();
        try {
            android.os.CancellationSignal cancel = new android.os.CancellationSignal();
            android.net.DnsResolver.getInstance().rawQuery(null, host, android.net.DnsResolver.CLASS_IN, android.net.DnsResolver.TYPE_A,
                    android.net.DnsResolver.FLAG_EMPTY, Runnable::run, cancel, new android.net.DnsResolver.Callback<byte[]>() {
                        @Override public void onAnswer(byte[] answer, int rcode) { out.set(rcode == 0 ? DnsAnswer.chain(answer, host) : null); done.countDown(); }
                        @Override public void onError(android.net.DnsResolver.DnsException e) { done.countDown(); }
                    });
            if (!done.await(TIMEOUT_MS, TimeUnit.MILLISECONDS)) { cancel.cancel(); timeouts++; return null; }
        } catch (Throwable e) { return null; }
        return out.get();
    }
    }

    static String statusJson() {
        return "{\"supported\":" + supported() + ",\"lookups\":" + lookups + ",\"uncloaked\":" + uncloaked + ",\"blocked\":" + blocked + ",\"timeouts\":" + timeouts + "}";
    }
}
