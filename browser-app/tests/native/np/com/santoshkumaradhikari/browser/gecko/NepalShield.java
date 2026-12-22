package np.com.santoshkumaradhikari.browser.gecko;
public class NepalShield {
    static native long nBuild(String[] ids, String[] paths);
    static native long nLoad(byte[] data, String stats);
    static native byte[] nSave(long h);
    static native String nStats(long h);
    static native String nCheck(long h, String url, String source, String kind, String method);
    static native String nCosmetic(long h, String url);
    static native String nHidden(long h, String[] classes, String[] ids, String[] exceptions);
    static native void nFree(long h);
    static void ok(boolean c, String m) { if (!c) throw new AssertionError(m); System.out.println("ok  " + m); }
    public static void main(String[] a) throws Exception {
        System.load(a[0]);
        String d = a[1];
        String[] ids = {"ubo", "easylist", "easyprivacy", "uboprivacy", "missing"};
        String[] p = {d+"/uBlockOrigin_uAssets_master_filters_filters.txt", d+"/uBlockOrigin_uAssets_master_thirdparties_easylist_easylist.txt",
            d+"/uBlockOrigin_uAssets_master_thirdparties_easylist_easyprivacy.txt", d+"/uBlockOrigin_uAssets_master_filters_privacy.txt", d+"/nope.txt"};
        long t = System.currentTimeMillis();
        long h = nBuild(ids, p);
        System.out.println("build ms " + (System.currentTimeMillis()-t));
        ok(h != 0, "engine built");
        String st = nStats(h); System.out.println(st.substring(0, Math.min(400, st.length())));
        String src = "https://www.example-news.com/article";
        String r1 = nCheck(h, "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", src, "script", "GET"); System.out.println(r1);
        ok(r1.contains("\"b\":true"), "adsbygoogle blocked");
        String r2 = nCheck(h, "https://www.google-analytics.com/analytics.js", src, "script", "GET"); System.out.println(r2);
        ok(r2.contains("\"b\":true"), "google-analytics blocked");
        String r3 = nCheck(h, "https://code.jquery.com/jquery-3.7.1.min.js", src, "script", "GET");
        ok(!r3.contains("\"b\""), "jquery allowed " + r3);
        String r4 = nCheck(h, "https://www.youtube.com/s/player/abc/base.js", "https://www.youtube.com/watch?v=x", "script", "GET");
        ok(!r4.contains("\"b\""), "youtube player allowed " + r4);
        String r5 = nCheck(h, "https://shop.example.com/p?id=3&fbclid=abc", "https://shop.example.com/", "xmlhttprequest", "GET"); System.out.println("removeparam " + r5);
        ok(nCheck(h, "::bad", src, "script", "GET").equals("{}"), "bad URL is harmless");
        String c = nCosmetic(h, "https://www.example-news.com/"); ok(c.startsWith("{\"hide\""), "cosmetic json " + c.length());
        String g = nHidden(h, new String[]{"ad-banner","adsbox","content"}, new String[]{"ad_box"}, new String[0]); System.out.println("generic " + g);
        ok(g.startsWith("["), "generic selectors");
        byte[] data = nSave(h); System.out.println("serialized bytes " + data.length);
        t = System.currentTimeMillis(); long h2 = nLoad(data, st); System.out.println("load ms " + (System.currentTimeMillis()-t));
        ok(h2 != 0 && nCheck(h2, "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", src, "script", "GET").contains("\"b\""), "reloaded engine blocks");
        ok(nLoad(new byte[]{1,2,3}, "") == 0, "corrupt data refused");
        ok(nCheck(0, "https://x", "", "", "").equals("{}"), "null handle safe");
        int N = 20000; t = System.nanoTime();
        for (int i = 0; i < N; i++) nCheck(h2, "https://cdn" + (i%50) + ".example.net/static/app" + i + ".js?x=" + i, src, "script", "GET");
        System.out.println("avg check us " + (System.nanoTime()-t)/1000/N);
        nFree(h); nFree(h2); nFree(0);
        System.out.println("ALL OK");
    }
}
