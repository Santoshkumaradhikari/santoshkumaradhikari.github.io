package np.com.santoshkumaradhikari.browser.gecko;

public final class AccountPilotRulesChecks {
    private static void ok(boolean value) { if (!value) throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        var seen = new java.util.HashSet<String>();
        for (int i = 0; i < 400; i++) {
            String s = AccountPilotRules.nonce();
            ok(s.matches("[A-Za-z0-9_-]{43}") && seen.add(s));
            ok(java.util.Base64.getUrlDecoder().decode(s).length == 32);
        }
        ok(AccountPilotRules.forGoogle("abc").equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));
        ok(AccountPilotRules.jwtShape("abc.def.ghi"));
        for (String bad : new String[]{null, "", "a.b", "a..c", "a.b.c.d", "Bearer a.b.c", "a.b.c\n", "a".repeat(20001)+".b.c"})
            ok(!AccountPilotRules.jwtShape(bad));
        ok(AccountPilotRules.AUTH.equals("https://atdgbsffredjogxcexqy.supabase.co/auth/v1"));
        System.out.println("Account pilot nonce creation, hashing, token-shape and fixed-origin checks passed.");
    }
}
