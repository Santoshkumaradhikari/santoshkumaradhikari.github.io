package np.com.santoshkumaradhikari.ask;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.StatFs;
import java.io.File;
import java.io.InputStream;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Verify downloaded/imported bytes in private staging before switching the active pointer.
 * A publisher checksum validates exact bytes, not model quality or MediaPipe compatibility. */
final class ModelFiles {
    static final long MAX_BYTES=2400L<<20;
    private ModelFiles(){}
    static boolean validDigest(String s){return s!=null&&s.matches("(?i)[0-9a-f]{64}");}
    static boolean validSize(long n){return n>=1024&&n<=MAX_BYTES;}
    static boolean validName(String s){return s!=null&&s.matches("[A-Za-z0-9._-]{1,180}")&&(s.endsWith(".task")||s.endsWith(".litertlm"));}
    static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
    /** An empty checksum is allowed only for a file the person picked on the phone; downloads always need one. */
    static File stage(Context c,InputStream in,long expected,String sha,BooleanSupplier keep)throws Exception{
        if(in==null||(!sha.isEmpty()&&!validDigest(sha)))throw new java.io.IOException("A trusted SHA-256 checksum is required.");
        File dir=LocalAi.modelDir(c);
        File part=new File(dir,"incoming-"+UUID.randomUUID()+".part");
        long free=new StatFs(dir.getPath()).getAvailableBytes();
        if(expected>=0&&!validSize(expected))throw new java.io.IOException("Model size is outside supported range.");
        if(free<(expected>=0?expected:1024)+(300L<<20))throw new java.io.IOException("Not enough private storage to keep your previous model.");
        long limit=Math.min(MAX_BYTES,free-(300L<<20));MessageDigest hash=MessageDigest.getInstance("SHA-256");
        try(InputStream source=in;FileOutputStream out=new FileOutputStream(part)){
            byte[] b=new byte[1024*1024];long size=0;int n;
            while((n=source.read(b))!=-1){
                if(!keep.getAsBoolean())throw new java.io.IOException("Import cancelled.");
                if(n>limit-size||(expected>=0&&n>expected-size))throw new java.io.IOException("Model exceeds declared or supported size.");
                out.write(b,0,n);hash.update(b,0,n);size+=n;
            }
            if(!validSize(size)||(expected>=0&&size!=expected)||(!sha.isEmpty()&&!sha.equalsIgnoreCase(hex(hash.digest()))))throw new java.io.IOException("Model size or SHA-256 did not match. Previous model kept.");
            out.getFD().sync();
            return part;
        }catch(Exception e){part.delete();throw e;}
    }
    static synchronized void publish(Context c,File part,String name,BooleanSupplier keep)throws Exception{
        if(!validName(name)||!part.isFile()||!validSize(part.length())||!keep.getAsBoolean())throw new java.io.IOException("Invalid or cancelled model import.");
        SharedPreferences prefs=ModelFetcher.prefs(c);
        File previous=LocalAi.model(c);
        File target=new File(LocalAi.modelDir(c),UUID.randomUUID()+"-"+name);
        if(!part.renameTo(target))throw new java.io.IOException("Could not move verified model; previous kept.");
        if(!keep.getAsBoolean()){target.delete();throw new java.io.IOException("Import cancelled.");}
        SharedPreferences.Editor e=prefs.edit().putString("activePath",target.getAbsolutePath());
        if(previous!=null)e.putString("previousPath",previous.getAbsolutePath());else e.remove("previousPath");
        if(!e.commit()){target.delete();throw new java.io.IOException("Could not select verified model; previous kept.");}
        LocalAi.get(c).unload();
    }
    static synchronized boolean restore(Context c){
        SharedPreferences p=ModelFetcher.prefs(c);
        File old=LocalAi.checkedModelPath(c,p.getString("previousPath",""));
        if(old==null||!old.isFile())return false;
        File now=LocalAi.model(c);
        SharedPreferences.Editor e=p.edit().putString("activePath",old.getAbsolutePath());
        if(now!=null)e.putString("previousPath",now.getAbsolutePath());else e.remove("previousPath");
        boolean ok=e.commit();if(ok)LocalAi.get(c).unload();return ok;
    }
}
