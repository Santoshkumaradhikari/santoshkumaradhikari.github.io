package android.content;
public abstract class Context {
 public abstract SharedPreferences getSharedPreferences(String name,int mode);
 public abstract java.io.File getFilesDir();
 public abstract android.content.res.AssetManager getAssets();
}
