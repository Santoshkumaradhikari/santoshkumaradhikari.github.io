package np.com.santoshkumaradhikari.browser.gecko;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Host checks for 0.3.42's pure Java parts: sync encryption and merging, DNS alias parsing, list guarding. */
public final class AuditChecks {
    static int passed;
    static void ok(boolean c, String m) { if (!c) throw new AssertionError(m); passed++; }

    public static void main(String[] a) throws Exception {
        // ---------- SyncCrypto ----------
        byte[] key = SyncCrypto.newKey();
        String code = SyncCrypto.code(key);
        ok(code.matches("([A-Z2-7]{4}-){13}[A-Z2-7]{3}"), "sync code shape " + code);
        ok(java.util.Arrays.equals(SyncCrypto.parseCode(code), key), "code round trip");
        ok(java.util.Arrays.equals(SyncCrypto.parseCode(code.toLowerCase().replace("-", " ")), key), "lower case and spaces are fine");
        char[] typo = code.toCharArray();
        typo[5] = typo[5] == 'A' ? 'B' : 'A';
        ok(SyncCrypto.parseCode(new String(typo)) == null, "a typo is caught");
        ok(SyncCrypto.parseCode("ABCD") == null && SyncCrypto.parseCode(null) == null, "short or missing code");
        String sealed = SyncCrypto.seal(key, "bookmarks", "{\"v\":1}");
        ok(sealed.startsWith("v1.") && !sealed.contains("\"v\""), "sealed text hides the data");
        ok("{\"v\":1}".equals(SyncCrypto.open(key, "bookmarks", sealed)), "open with the right key and kind");
        ok(SyncCrypto.open(key, "settings", sealed) == null, "a record moved to another kind fails");
        ok(SyncCrypto.open(SyncCrypto.newKey(), "bookmarks", sealed) == null, "a wrong key fails");
        String tampered = sealed.substring(0, sealed.length() - 3) + (sealed.endsWith("AAA") ? "BBB" : "AAA");
        ok(SyncCrypto.open(key, "bookmarks", tampered) == null, "changed ciphertext fails");
        ok(!SyncCrypto.seal(key, "meta", SyncCrypto.CHECK).equals(SyncCrypto.seal(key, "meta", SyncCrypto.CHECK)), "a fresh nonce every time");
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 2000; i++) big.append("[\"https://example.org/page").append(i).append("\",\"Title ").append(i).append("\",1700000000000,0],");
        String bigSealed = SyncCrypto.seal(key, "history", big.toString());
        ok(bigSealed.length() < big.length() / 2, "records are compressed before sealing");
        ok(SyncCrypto.keyId(key).matches("[0-9a-f]{8}") && SyncCrypto.keyId(key).equals(SyncCrypto.keyId(key.clone())), "key id");

        // ---------- SyncMerge ----------
        Map<String, SyncMerge.Item> phoneA = new LinkedHashMap<>(), phoneB = new LinkedHashMap<>();
        long now = 1_800_000_000_000L;
        put(phoneA, "https://a.example/", "A", now - 5000, false);
        put(phoneA, "https://both.example/", "old title", now - 9000, false);
        put(phoneB, "https://both.example/", "new title", now - 1000, false);
        put(phoneB, "https://b.example/", "B", now - 3000, false);
        put(phoneA, "https://gone.example/", "", now - 100, true);
        put(phoneB, "https://gone.example/", "still here", now - 200, false);
        Map<String, SyncMerge.Item> m1 = SyncMerge.merge(phoneA, phoneB, now), m2 = SyncMerge.merge(phoneB, phoneA, now);
        ok(SyncMerge.equal(m1, m2), "merging is the same in both directions");
        ok("new title".equals(m1.get("https://both.example/").value), "the newer change wins");
        ok(m1.get("https://gone.example/").gone, "a newer deletion wins");
        ok(SyncMerge.alive(m1, 100).size() == 3 && SyncMerge.alive(m1, 100).get(0).key.equals("https://both.example/"), "alive entries, newest first");
        Map<String, SyncMerge.Item> tie1 = new LinkedHashMap<>(), tie2 = new LinkedHashMap<>();
        put(tie1, "k", "x", now, false);
        put(tie2, "k", "", now, true);
        ok(SyncMerge.merge(tie1, tie2, now).get("k").gone && SyncMerge.merge(tie2, tie1, now).get("k").gone, "on a tie, the deletion wins");
        Map<String, SyncMerge.Item> old = new LinkedHashMap<>();
        put(old, "https://ancient.example/", "", now - SyncMerge.KEEP_DELETED_MS - 1, true);
        ok(SyncMerge.merge(old, new LinkedHashMap<>(), now).isEmpty(), "old deletion markers are forgotten");
        ok(SyncMerge.equal(SyncMerge.merge(m1, m1, now), m1), "merging twice changes nothing");
        ok(SyncMerge.alive(m1, 2).size() == 2, "history cap");

        // ---------- DnsAnswer ----------
        byte[] packet = dns();
        ok("edge.tracker-cdn.net".equals(DnsAnswer.chain(packet, "metrics.example.com")), "CNAME chain followed: " + DnsAnswer.chain(packet, "metrics.example.com"));
        ok("edge.tracker-cdn.net".equals(DnsAnswer.chain(packet, "Metrics.Example.com.")), "case and trailing dot");
        ok(DnsAnswer.chain(packet, "other.example.com") == null, "no alias for another name");
        ok(DnsAnswer.chain(new byte[]{1, 2, 3}, "x") == null && DnsAnswer.chain(null, "x") == null, "broken packets are harmless");
        byte[] loop = packet.clone();
        loop[loop.length - 1] = (byte) 0xC0;                        // garbage at the end must not hang or crash
        DnsAnswer.chain(loop, "metrics.example.com");
        ok(true, "garbage tail survives");

        // ---------- ListRules ----------
        String list = "! Title: test\n[Adblock Plus 2.0]\n||ads.example^\n##.ad\n# hosts comment\n0.0.0.0 tracker.example\n\n#@#.keep\n";
        ok(ListRules.rules(new ByteArrayInputStream(list.getBytes(StandardCharsets.UTF_8))) == 4, "rule counting skips comments and headers");
        ok(ListRules.sha256(new ByteArrayInputStream("abc".getBytes(StandardCharsets.UTF_8))).equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"), "SHA-256");
        ok(ListRules.shrankTooMuch(10000, 3000) && !ListRules.shrankTooMuch(10000, 6000) && !ListRules.shrankTooMuch(500, 10), "shrink guard");

        System.out.println(passed + " sync, CNAME and list-guard checks passed");
    }

    static void put(Map<String, SyncMerge.Item> m, String k, String v, long t, boolean gone) { m.put(k, new SyncMerge.Item(k, v, t, gone)); }

    /** metrics.example.com A → CNAME example.tracker.net → CNAME edge.tracker-cdn.net → A 192.0.2.7 */
    static byte[] dns() throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(new byte[]{0x12, 0x34, (byte) 0x81, (byte) 0x80, 0, 1, 0, 3, 0, 0, 0, 0});
        o.write(qname("metrics.example.com"));
        o.write(new byte[]{0, 1, 0, 1});
        // answer 1: owner = pointer to offset 12, CNAME, rdata = example.tracker.net
        byte[] t1 = qname("example.tracker.net");
        int t1At = o.size() + 2 + 10;
        o.write(new byte[]{(byte) 0xC0, 12, 0, 5, 0, 1, 0, 0, 0, 60, 0, (byte) t1.length});
        o.write(t1);
        // answer 2: owner = pointer to example.tracker.net, CNAME, rdata = "edge" + pointer to "tracker-cdn.net" (spelled out)
        byte[] t2 = qname("edge.tracker-cdn.net");
        o.write(new byte[]{(byte) 0xC0, (byte) t1At, 0, 5, 0, 1, 0, 0, 0, 60, 0, (byte) t2.length});
        o.write(t2);
        // answer 3: A record for the last name
        o.write(new byte[]{(byte) 0xC0, 12, 0, 1, 0, 1, 0, 0, 0, 60, 0, 4, (byte) 192, 0, 2, 7});
        return o.toByteArray();
    }

    static byte[] qname(String n) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (String p : n.split("\\.")) { o.write(p.length()); o.write(p.getBytes(StandardCharsets.US_ASCII), 0, p.length()); }
        o.write(0);
        return o.toByteArray();
    }
}
