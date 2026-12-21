package np.com.santoshkumaradhikari.browser.gecko;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;

final class AccountPilotRules {
    static final String AUTH = "https://atdgbsffredjogxcexqy.supabase.co/auth/v1";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern JWT = Pattern.compile("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+");

    static String nonce() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String forGoogle(String raw) throws java.security.NoSuchAlgorithmException {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
        char[] output = new char[digest.length * 2];
        String hex = "0123456789abcdef";
        for (int i = 0; i < digest.length; i++) {
            output[2*i] = hex.charAt((digest[i] & 255) >>> 4);
            output[2*i+1] = hex.charAt(digest[i] & 15);
        }
        return new String(output);
    }

    // Only a structural input check; identity and nonce are verified by Supabase, not by this matcher.
    static boolean jwtShape(String s) { return s != null && s.length() <= 20000 && JWT.matcher(s).matches(); }
}
