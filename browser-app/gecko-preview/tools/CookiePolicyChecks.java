package np.com.santoshkumaradhikari.browser.gecko;
final class CookiePolicyChecks {
    public static void main(String[] args) {
        int n = 0;
        for (boolean priv : new boolean[]{false,true})
            for (boolean adOnly : new boolean[]{false,true})
                for (boolean strict : new boolean[]{false,true})
                    for (boolean block : new boolean[]{false,true})
                        for (boolean tab : new boolean[]{false,true})
                            for (int level : new int[]{0,1,3,6}) {
                                CookiePolicy.Mode expected;
                                if (priv) expected = strict ? CookiePolicy.Mode.FIRST_PARTY
                                    : block || level > 0 ? CookiePolicy.Mode.PARTITIONED : CookiePolicy.Mode.ALL;
                                else if (adOnly) expected = CookiePolicy.Mode.ALL;
                                else if (strict) expected = CookiePolicy.Mode.FIRST_PARTY;
                                else if (block || tab) expected = CookiePolicy.Mode.PARTITIONED;
                                else expected = level > 0 ? CookiePolicy.Mode.NON_TRACKERS : CookiePolicy.Mode.ALL;
                                CookiePolicy.Mode actual = CookiePolicy.choose(priv,adOnly,strict,block,tab,level);
                                if (actual != expected || actual.description.isEmpty()) throw new AssertionError(actual+" expected "+expected);
                                n++;
                            }
        if (CookiePolicy.Mode.ALL.description.contains("isolated")) throw new AssertionError("all cookies mislabeled");
        System.out.println(n+" cookie policy cases passed");
    }
}
