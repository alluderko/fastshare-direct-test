package sk.fsd.v11;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.net.*;
import java.util.*;
import com.lagradost.cloudstream3.AcraApplication;
import io.nayuki.qrcodegen.QrCode;

final class Panel {
    static final Handler ui=new Handler(Looper.getMainLooper());
    static Dialog shown;
    static final class Pref implements Local.Settings{
        private final SharedPreferences store;
        volatile Fast.Video pending;
        public void choose(Fast.Video video){pending=video;}
        private final String marker;
        final boolean existed,ok;
        Pref(Context c){
            store=c.getSharedPreferences("sk.fsd.v10.test", Context.MODE_PRIVATE);
            existed=store.contains("id");
            marker=store.getString("id",Local.randomId(3).toUpperCase(Locale.ROOT));
            ok=existed || store.edit().putString("id",marker).commit();
        }
        public String marker(){return marker;}
        String report(){return store.getString("cardStatus","C0 · čakám na výber titulu");}
        void report(String text){if(cards())store.edit().putString("cardStatus",text).apply();}
        int metadata(){return store.getInt("metadata",1);}
        void metadata(int mode){store.edit().putInt("metadata",mode).apply();}
        boolean format(){return store.getBoolean("formatFps",false);}
        void format(boolean enable){store.edit().putBoolean("formatFps",enable).apply();}
        boolean skt(){return store.getBoolean("sktOnline",true);}
        void skt(boolean enable){
            store.edit().putBoolean("sktOnline",enable).apply();
            if(!enable)Skt.live.clear();
        }
        boolean audioCodecs(){return store.getBoolean("audioCodecs",false);}
        boolean filename(){
            return store.getBoolean("cardFilename",store.getInt("density",store.getBoolean("filename",false)?2:1)==2);
        }
        void cardDisplay(boolean codecs,boolean filename){
            store.edit().putBoolean("audioCodecs",codecs).putBoolean("cardFilename",filename).apply();
        }
        String recent(String key){return Recent.get(store.getString("recent",""),key);}
        void played(String key,String item){
            synchronized(Pref.class){
                if(!cards())return;
                String raw=store.getString("recent","");
                String next=Recent.mark(raw,key,item);
                if(!raw.equals(next))store.edit().putString("recent",next).apply();
            }
        }
        void clearRecent(){synchronized(Pref.class){store.edit().remove("recent").apply();}}
        Details.Access access(Vault vault){
            return new Details.Access(){
                public int mode(){return cards()?metadata():0;}
                public String session()throws Exception{return vault.read();}
            };
        }
        boolean cards(){return store.getBoolean("cards",false);}
        void cards(boolean enable){
            store.edit().putBoolean("cards",enable).remove("cardStatus").apply();
            if(!enable){clearRecent();metadata(1);Bridge.stop();Details.clear();Lookup.live.clear();Skt.live.clear();}
        }
        public boolean filter(){return store.getBoolean("filter",true);}
        public boolean save(boolean value){return store.edit().putBoolean("filter",value).commit();}
    }
    static InetAddress lan()throws Exception{
        InetAddress fallback=null;
        for(NetworkInterface n:Collections.list(NetworkInterface.getNetworkInterfaces())){
            if(!n.isUp()||n.isLoopback())continue;
            for(InetAddress ip:Collections.list(n.getInetAddresses())){
                if(ip instanceof Inet4Address && ip.isSiteLocalAddress()){
                    if(n.getName().startsWith("wlan")||n.getName().startsWith("eth"))return ip;
                    if(!n.isVirtual()&&!n.isPointToPoint())fallback=ip;
                }
            }
        }
        if(fallback==null)throw new IOExceptionNoLan();
        return fallback;
    }
    static final class IOExceptionNoLan extends Exception {}
    static Bitmap bitmap(String url){
        QrCode qr=QrCode.encodeText(url,QrCode.Ecc.MEDIUM);
        int size=(qr.size+8)*8;
        Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.WHITE);
        Canvas canvas=new Canvas(bitmap);
        Paint paint=new Paint();paint.setColor(Color.BLACK);
        for(int y=0;y<qr.size;y++)for(int x=0;x<qr.size;x++)if(qr.getModule(x,y))
            canvas.drawRect((x+4)*8,(y+4)*8,(x+5)*8,(y+5)*8,paint);
        return bitmap;
    }
    static boolean active(Activity a){
        return a!=null&&!a.isFinishing()&&!a.isDestroyed()&&AcraApplication.getActivity()==a;
    }
    static void error(Activity a,String msg){
        if(!active(a))return;
        try{new AlertDialog.Builder(a).setTitle("NuvioCine V12.18").setMessage(msg).setPositiveButton("Zavrieť",null).show();}
        catch(RuntimeException ignored){}
    }
    static Dialog login(Activity a,Vault vault,Dialog parent){
        if(!active(a))return null;
        LinearLayout form=new LinearLayout(a);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(44,8,44,8);
        form.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        EditText login=new EditText(a),pass=new EditText(a);
        login.setHint("Meno alebo e-mail");pass.setHint("Heslo");
        login.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        for(EditText t:new EditText[]{login,pass}){
            t.setSingleLine(true);t.setSaveEnabled(false);
            t.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            form.addView(t);
        }
        TextView info=new TextView(a);
        info.setText(vault.webshare?"TV overí účet cez HTTPS na webshare.cz. Uloží iba zašifrovanú reláciu.":"Údaje odošle TV priamo na fastshare.cloud cez HTTPS. Doplnok si uloží iba zašifrovanú reláciu.");
        form.addView(info);
        AlertDialog box=new AlertDialog.Builder(a).setTitle(vault.webshare?"Webshare · prihlásenie":"FastShare · prihlásenie").setView(form)
            .setPositiveButton("Prihlásiť",null).setNegativeButton("Zrušiť",null).create();
        box.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        box.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        final java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();
        box.setOnDismissListener(x->{cancelled.set(true);login.setText("");pass.setText("");});
        box.show();
        box.getButton(-1).setOnClickListener(v->{
            final String user=login.getText().toString().trim(),secret=pass.getText().toString();
            if(user.isEmpty()||secret.isEmpty()){info.setText("Vyplň meno aj heslo.");return;}
            pass.getText().clear();info.setText("Overujem prihlásenie…");
            box.getButton(-1).setEnabled(false);pass.setEnabled(false);login.setEnabled(false);
            new Thread(()->{
                try{
                    String token=vault.webshare?Webshare.login(user,secret,cancelled):WebLogin.signIn(user,secret,cancelled);
                    if(cancelled.get()||!box.isShowing()||!parent.isShowing())return;
                    vault.save(token);
                    ui.post(()->{if(box.isShowing())box.dismiss();
                        if(active(a))Toast.makeText(a,"Relácia je uložená v TV.",Toast.LENGTH_LONG).show();});
                }catch(Exception e){
                    String msg=vault.webshare?"Webshare · Prihlásenie zlyhalo. Skontroluj účet a pripojenie.":Fast.message(e);
                    ui.post(()->{if(!box.isShowing())return;info.setText(msg);box.getButton(-1).setEnabled(true);
                        pass.setEnabled(true);login.setEnabled(true);pass.requestFocus();});
                }
            },"FSD11-account").start();
        });
        return box;
    }
    static final java.util.concurrent.atomic.AtomicBoolean opening=new java.util.concurrent.atomic.AtomicBoolean();
    static void launch(Activity a,Vault vault,Dialog d,Fast.Video video,boolean filter,boolean exo){
        if(!opening.compareAndSet(false,true))return;
        if(video.url.equals(Reader.DEMO))Toast.makeText(a,"Načítavam ukážku…",Toast.LENGTH_SHORT).show();
        new Thread(()->{
            try{
                String session=video.url.equals(Reader.DEMO)?null:vault.read();
                Reader reader=new Reader(video,session);
                if(session==null)reader.bufferDemo();
                ui.post(()->{
                    if(!active(a)||!d.isShowing()){reader.close();return;}
                    try{
                        if(exo)new ExoWindow(a,reader,filter).show();
                        else new Player(a,reader,filter).show();
                    }catch(Exception|LinkageError e){
                        new Thread(reader::close,"FSD11-open-close").start();
                        error(a,"E00 · TV nedokázala otvoriť prehrávač. Skús voľbu Android.");
                    }
                });
            }catch(Exception e){ui.post(()->{if(d.isShowing())error(a,Fast.message(e));});}finally{opening.set(false);}
        },"FSD11-open").start();
    }
    static void open(){
        final Activity a=AcraApplication.getActivity();
        if(!active(a))throw new IllegalStateException("FSD11: Chýba aktívne okno TV.");
        final Pref prefs=new Pref(a.getApplicationContext());
        final Vault vault=new Vault(a);
        ui.post(()->{
            if(!active(a))return;
            try{
                if(shown!=null)shown.dismiss();
                shown=new SettingsView(a,prefs,vault).show();
            }catch(RuntimeException e){
                error(a,"Nastavenia sa nepodarilo otvoriť.");
            }
        });
    }
}
