package android.content;
public interface SharedPreferences {
 String getString(String k,String v); boolean getBoolean(String k,boolean v); int getInt(String k,int v); long getLong(String k,long v); Editor edit();
 interface Editor {Editor putString(String k,String v);Editor putBoolean(String k,boolean v);Editor putInt(String k,int v);Editor putLong(String k,long v);Editor remove(String k);void apply();}
}
