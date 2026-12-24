package sk.fsd.v11;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.util.Arrays;

final class Vault {
    private final String alias;
    final boolean webshare;
    private final SharedPreferences prefs;
    Vault(Context context){this(context,false);}
    Vault(Context context,boolean webshare){
        this.webshare=webshare;
        alias=webshare?"sk.fsd.v11.webshare":"sk.fsd.v11.fastshare";
        prefs=context.getApplicationContext().getSharedPreferences(alias,Context.MODE_PRIVATE);
    }
    boolean saved(){return prefs.contains("encrypted");}
    private SecretKey key(boolean create)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(alias))return (SecretKey)ks.getKey(alias,null);
        if(!create)throw new KeyStoreException();
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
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
        if(ks.containsAlias(alias))ks.deleteEntry(alias);
        if(!removed)throw new KeyStoreException();
    }
}
