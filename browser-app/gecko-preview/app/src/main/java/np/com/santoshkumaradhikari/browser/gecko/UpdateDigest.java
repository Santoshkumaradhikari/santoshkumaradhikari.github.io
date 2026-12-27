package np.com.santoshkumaradhikari.browser.gecko;
import java.util.Locale;
final class UpdateDigest {
    static String expected(String sums,String filename) {
        if(sums==null || filename==null || !filename.matches("[A-Za-z0-9._-]+")) return null;
        String digest=null;
        for(String line:sums.split("\\r?\\n")){
            String[] f=line.trim().split("\\s+",2);
            if(f.length!=2 || !f[1].replaceFirst("^\\*","").equals(filename)) continue;
            if(digest!=null || !f[0].matches("[A-Fa-f0-9]{64}")) return null;
            digest=f[0].toLowerCase(Locale.ROOT);
        }
        return digest;
    }
}
