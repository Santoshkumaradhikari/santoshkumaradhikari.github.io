package np.com.santoshkumaradhikari.ask;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** App-scoped Android Keystore; migrate existing entries only after an encrypted write commits. */
final class SecretStore {
    private static final String ALIAS="nepal.ask.credentials.v1";
    private SecretStore(){}
    private static SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        java.security.Key existing=ks.getKey(ALIAS,null);
        if(existing instanceof SecretKey)return (SecretKey)existing;
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    static synchronized boolean put(SharedPreferences p,String name,String value){
        if(value.isEmpty())return remove(p,name);
        try {
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
            c.updateAAD(name.getBytes(StandardCharsets.UTF_8));
            String record=Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(c.doFinal(value.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
            return p.edit().putString(name+".encrypted",record).remove(name).commit();
        }catch(Exception e){return false;}
    }
    static synchronized String get(SharedPreferences p,String name){
        String record=p.getString(name+".encrypted","");
        if(record.isEmpty()){
            String legacy=p.getString(name,"");
            if(!legacy.isEmpty()&&put(p,name,legacy))return legacy;
            return "";
        }
        try{
            String[] parts=record.split(":",2);
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
            c.updateAAD(name.getBytes(StandardCharsets.UTF_8));
            return new String(c.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
        }catch(Exception e){return "";}
    }
    static synchronized boolean remove(SharedPreferences p,String name){return p.edit().remove(name).remove(name+".encrypted").commit();}
}
