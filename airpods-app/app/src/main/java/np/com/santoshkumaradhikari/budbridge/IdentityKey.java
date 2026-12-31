package np.com.santoshkumaradhikari.budbridge;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.ByteBuffer;
/** The app-private identity key remains encrypted at rest. No new permission or network access. */
final class IdentityKey {
 static final String ALIAS="budbridge_identity_v1";
 private static SecretKey key() throws Exception{
   KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
   if(ks.containsAlias(ALIAS))return ((KeyStore.SecretKeyEntry)ks.getEntry(ALIAS,null)).getSecretKey();
   KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
   g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
   return g.generateKey();
 }
 static String encrypt(byte[] raw)throws Exception{
   if(raw.length!=16)throw new IllegalArgumentException();
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
   byte[] iv=c.getIV(), encrypted=c.doFinal(raw);
   return Base64.encodeToString(ByteBuffer.allocate(1+iv.length+encrypted.length).put((byte)iv.length).put(iv).put(encrypted).array(),Base64.NO_WRAP);
 }
 static byte[] decrypt(String encoded)throws Exception{
   byte[] b=Base64.decode(encoded,Base64.NO_WRAP);int n=b[0]&255;
   if(n!=12||b.length!=1+n+32)throw new IllegalArgumentException();
   Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,b,1,n));
   byte[] raw=c.doFinal(b,1+n,b.length-1-n);
   if(raw.length!=16)throw new IllegalArgumentException();return raw;
 }
 private IdentityKey(){}
}
