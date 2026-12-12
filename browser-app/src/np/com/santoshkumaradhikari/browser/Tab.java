package np.com.santoshkumaradhikari.browser;

import android.webkit.WebView;

/** One browser tab. Fields are read by the page panel, so they are kept up to date on the UI thread. */
public final class Tab {
    boolean scriptsOff, extraCookieBlock;
    volatile String pausedHost;
    volatile long pauseUntil;
    boolean paused() {
        return host!=null && host.equals(pausedHost) && android.os.SystemClock.elapsedRealtime()<pauseUntil;
    }
    // Never retain full addresses, query strings, or private activity.
    private final java.util.ArrayDeque<String> recent=new java.util.ArrayDeque<>();
    synchronized void record(String name,int reason) {
        if(priv || reason<=0 || reason>=Shields.reasons.length || name.length()>253) return;
        String item=Shields.reasons[reason]+" · "+name;
        recent.remove(item);
        recent.addFirst(item);
        if(recent.size()>20) recent.removeLast();
    }
    synchronized void resetReport() {
        recent.clear(); blocked.set(0); trackerHits.set(0);
    }
    synchronized String report() {
        if(priv) return "Host logging is off in private tabs.";
        return android.text.TextUtils.join("\n",recent);
    }
    String sponsorId;
    volatile int sponsorGeneration;
    String mediaId = java.util.UUID.randomUUID().toString();
    final java.util.concurrent.atomic.AtomicInteger trackerHits = new java.util.concurrent.atomic.AtomicInteger();
    public WebView web;
    public boolean priv;
    public boolean home = true;          // showing the new-tab page
    public boolean desktop = false;
    public volatile String host;          // host of the page, used by Shields on the network thread
    final java.util.concurrent.atomic.AtomicInteger blocked = new java.util.concurrent.atomic.AtomicInteger();      // ads and trackers blocked on this page
    public String url = "";
    public String title = "";
    public boolean canBack, canFwd;
    public String upgradedFrom;           // http address we upgraded to https (to fall back if https fails)
    public boolean mainError;
    public String lastClean;
    public String pending;               // restored tab, loads when opened
    public boolean errorPage;            // showing our "can't reach this page" page
    public long goneAt;                  // when this page's engine was last closed by Android
    public boolean fileAccess;           // showing a page saved for offline reading
}
