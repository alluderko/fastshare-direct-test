package sk.fsd.v11;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.util.Arrays;

final class Vault {
    private static final String ALIAS="sk.fsd.v11.fastshare";
    private final SharedPreferences prefs;
    Vault(Context context){prefs=context.getApplicationContext().getSharedPreferences(ALIAS,Context.MODE_PRIVATE);}
    boolean saved(){return prefs.contains("encrypted");}
    private static SecretKey key(boolean create)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        if(!create)throw new KeyStoreException();
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build());
        return g.generateKey();
    }
    synchronized void save(String token)throws Exception{
        if(!Fast.validSession(token))throw new KeyStoreException();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key(true));
        byte[] clear=token.getBytes("UTF-8");
        try{
            String encoded=Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+"."+Base64.encodeToString(c.doFinal(clear),Base64.NO_WRAP);
            if(!prefs.edit().putString("encrypted",encoded).commit())throw new KeyStoreException();
            if(!token.equals(read()))throw new KeyStoreException();
        }finally{Arrays.fill(clear,(byte)0);}
    }
    synchronized String read()throws Exception{
        String[] parts=prefs.getString("encrypted","").split("\\.");
        if(parts.length!=2)throw new KeyStoreException();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
        byte[] bytes=c.doFinal(Base64.decode(parts[1],Base64.NO_WRAP));
        try{
            String s=new String(bytes,"UTF-8");
            if(!Fast.validSession(s))throw new KeyStoreException();
            return s;
        }finally{Arrays.fill(bytes,(byte)0);}
    }
    synchronized void forget()throws Exception{
        boolean removed=prefs.edit().remove("encrypted").commit();
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))ks.deleteEntry(ALIAS);
        if(!removed)throw new KeyStoreException();
    }
}
