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
                public int mode(){return cards()&&vault.saved()?metadata():0;}
                public String session()throws Exception{return vault.read();}
            };
        }
        boolean cards(){return store.getBoolean("cards",false);}
        void cards(boolean enable){
            store.edit().putBoolean("cards",enable).remove("cardStatus").apply();
            if(!enable){clearRecent();metadata(1);Bridge.stop();Details.clear();Lookup.live.clear();}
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
        try{new AlertDialog.Builder(a).setTitle("FastShare Direct V12.3").setMessage(msg).setPositiveButton("Zavrieť",null).show();}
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
        info.setText("Údaje odošle TV priamo na fastshare.cloud cez HTTPS. Doplnok si uloží iba zašifrovanú reláciu.");
        form.addView(info);
        AlertDialog box=new AlertDialog.Builder(a).setTitle("FastShare · webové prihlásenie 12.1").setView(form)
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
                    String token=WebLogin.signIn(user,secret,cancelled);
                    if(cancelled.get()||!box.isShowing()||!parent.isShowing())return;
                    vault.save(token);
                    ui.post(()->{if(box.isShowing())box.dismiss();
                        if(active(a))Toast.makeText(a,"Relácia je uložená v TV.",Toast.LENGTH_LONG).show();});
                }catch(Exception e){
                    String msg=Fast.message(e);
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
        Local attempt=null;Bitmap bitmap=null;
        try{attempt=new Local(lan(),prefs);bitmap=bitmap(attempt.link());attempt.start();}
        catch(Exception e){if(attempt!=null)attempt.close();attempt=null;}
        final Local web=attempt; final Bitmap image=bitmap;
        ui.post(()->{
            if(!active(a)){if(web!=null)web.close();return;}
            try{
                if(shown!=null)shown.dismiss();
                final Dialog d=new Dialog(a,android.R.style.Theme_Holo_NoActionBar_Fullscreen);
                shown=d;
                LinearLayout root=new LinearLayout(a);
                root.setBackgroundColor(0xff0b111c);root.setGravity(Gravity.CENTER);
                int h=a.getResources().getDisplayMetrics().heightPixels;
                if(image!=null){ImageView iv=new ImageView(a);iv.setImageBitmap(image);
                    root.addView(iv,h*53/100,h*53/100);}
                LinearLayout right=new LinearLayout(a);right.setOrientation(LinearLayout.VERTICAL);
                right.setPadding(h/18,0,0,0);root.addView(right,h*88/100,-2);
                TextView title=new TextView(a);title.setText("FastShare Direct   /   V12.3");
                title.setTextSize(0,h*.046f);title.setTextColor(0xff76e8c3);right.addView(title);
                TextView status=new TextView(a);status.setTextSize(0,h*.029f);status.setTextColor(Color.WHITE);
                right.addView(status,-1,(int)(h*.22));
                TextView file=new TextView(a);file.setTextSize(0,h*.029f);file.setMaxLines(2);file.setEllipsize(android.text.TextUtils.TruncateAt.END);
                file.setTextColor(0xff89dfc9);right.addView(file,-1,(int)(h*.085));
                Button options=new Button(a),cards=new Button(a),account=new Button(a),play=new Button(a),demo=new Button(a),close=new Button(a);
                for(Button b:new Button[]{account,cards,options,play,demo,close}){
                    b.setTextSize(0,h*.026f);b.setAllCaps(false);b.setPadding(8,0,8,0);
                    right.addView(b,-1,(int)(h*.081));
                }
                play.setText("Prehrať výber z mobilu");demo.setText("Skúsiť ukážku bez účtu");close.setText("Zavrieť");
                close.setOnClickListener(v->d.dismiss());
                final Dialog[] child={null};
                options.setOnClickListener(v->{
                    final String[] items={"Rýchlo · iba názvy súborov","Detail · verejné údaje FastShare",
                        "Overiť stopy zo súborov · môže čerpať kredit",
                        "Zvukové kodeky a názov súboru",
                        (prefs.filter()?"Vypnúť":"Zapnúť")+" filter výlučne RU/UA zvuku",
                        "Vymazať posledné prehrávané zdroje"};
                    items[prefs.metadata()]="✓  "+items[prefs.metadata()];
                    child[0]=new AlertDialog.Builder(a).setTitle("Stopy a zobrazenie")
                        .setItems(items,(x,choice)->{
                            if(choice==3){
                                boolean[] display={prefs.audioCodecs(),prefs.filename()};
                                child[0]=new AlertDialog.Builder(a).setTitle("Zobrazenie výsledkov")
                                    .setMultiChoiceItems(new String[]{"Zvukové kodeky","Pôvodný názov súboru"},display,
                                        (dialog,index,checked)->display[index]=checked)
                                    .setPositiveButton("Uložiť",(dialog,index)->prefs.cardDisplay(display[0],display[1]))
                                    .setNegativeButton("Späť",null).show();
                                return;
                            }
                            if(choice==5){
                                child[0]=new AlertDialog.Builder(a).setTitle("Vymazať históriu FastShare na tomto zariadení?")
                                    .setPositiveButton("Vymazať",(dialog,index)->prefs.clearRecent()).setNegativeButton("Späť",null).show();
                                return;
                            }
                            if(choice==4){prefs.save(!prefs.filter());return;}
                            if(choice!=2){prefs.metadata(choice);return;}
                            if(!vault.saved()){error(a,"Najprv sa prihlás do FastShare.");return;}
                            child[0]=new AlertDialog.Builder(a).setTitle("Čítať hlavičky videí?")
                                .setMessage("Pri každom novom hľadaní zdrojov môže TV načítať časti až štyroch súborov pred prehrávaním. FastShare môže účtovať kredit aj za tieto požiadavky. Chýbajúci jazyk sa doplní pri jednoznačnej zhode s detailom FastShare.")
                                .setNegativeButton("Späť",null)
                                .setPositiveButton("Zapnúť",(y,z)->prefs.metadata(2)).show();
                        }).setNegativeButton("Zavrieť",null).show();
                });
                cards.setOnClickListener(v->{
                    if(prefs.cards()){prefs.cards(false);return;}
                    if(!vault.saved()){child[0]=login(a,vault,d);return;}
                    child[0]=new AlertDialog.Builder(a).setTitle("Zapnúť zdroje v Nuviu?")
                        .setMessage("TV si načíta preklady z TMDB a vyhľadá dostupné názvy na FastShare. Prehrávanie aj prednačítanie môžu čerpať kredit. Pôvod označenia jazyka závisí od režimu v ponuke Stopy a zobrazenie. Zvuk si vyberieš v Nuviu.")
                        .setNegativeButton("Späť",null).setPositiveButton("Zapnúť",(x,y)->prefs.cards(true)).show();
                });
                account.setOnClickListener(v->{
                    if(!vault.saved()){child[0]=login(a,vault,d);return;}
                    child[0]=new AlertDialog.Builder(a).setTitle("Odstrániť reláciu z boxu?")
                        .setMessage("Pri ďalšom prehrávaní z FastShare sa bude treba prihlásiť znova.")
                        .setNegativeButton("Späť",null).setPositiveButton("Odstrániť",(x,y)->new Thread(()->{
                            try{prefs.cards(false);vault.forget();}catch(Exception e){ui.post(()->error(a,"Odstránenie sa nepodarilo."));}
                        }).start()).show();
                });
                demo.setOnClickListener(v->launch(a,vault,d,new Fast.Video("Ukážka",Reader.DEMO,-1),false,true));
                play.setOnClickListener(v->{
                    Fast.Video selected=prefs.pending;
                    if(selected==null){error(a,"Naskenuj QR kód a vyber súbor.");return;}
                    if(!vault.saved()){child[0]=login(a,vault,d);return;}
                    child[0]=new AlertDialog.Builder(a).setTitle("Prehrať na TV?").setMessage(selected.title+
                        "\n\nPrehrávanie môže čerpať kredit FastShare.").setNegativeButton("Zrušiť",null)
                        .setNeutralButton("Android",(x,y)->launch(a,vault,d,selected,prefs.filter(),false))
                        .setPositiveButton("ExoPlayer",(x,y)->launch(a,vault,d,selected,prefs.filter(),true)).show();
                });
                d.setContentView(root);
                final long until=SystemClock.elapsedRealtime()+240000;
                Runnable tick=new Runnable(){public void run(){
                    long left=(until-SystemClock.elapsedRealtime()+999)/1000;
                    if(!d.isShowing())return;
                    if(!active(a)){d.dismiss();return;}
                    boolean session=vault.saved();
                    String msg=web==null?"Bez lokálnej adresy. Skontroluj Wi-Fi.":left<=0?"QR kód vypršal. Pre nový spusti test znova.":
                        "Naskenuj QR na domácej Wi-Fi a vyber video.\nQR platí ešte "+(left/60)+":"+String.format(Locale.ROOT,"%02d",left%60);
                    status.setText("\n"+msg+"\nBox "+prefs.marker()+"   ·   Filter "+(prefs.filter()?"zapnutý":"vypnutý")+
                        "\n"+(session?"Relácia uložená":"Prihlásenie iba na TV"));
                    options.setText("Stopy a zobrazenie · "+(prefs.metadata()==2?"overenie":prefs.metadata()==1?"detail":"rýchlo"));
                    cards.setText(prefs.cards()?"Zdroje v Nuviu · zapnuté":"Zapnúť zdroje v Nuviu");
                    account.setText(session?"Odstrániť reláciu":"Prihlásiť do FastShare");
                    Fast.Video video=prefs.pending;
                    file.setText(video!=null?video.title:prefs.cards()?prefs.report():"Zatiaľ nie je vybrané video.");
                    if(left<=0&&web!=null&&root.getChildAt(0) instanceof ImageView)root.getChildAt(0).setVisibility(View.INVISIBLE);
                    ui.postDelayed(this,800);
                }};
                d.setOnDismissListener(x->{if(child[0]!=null)child[0].dismiss();ui.removeCallbacks(tick);if(web!=null)web.close();if(shown==d)shown=null;});
                d.show();account.requestFocus();tick.run();
            }catch(RuntimeException e){
                if(web!=null)web.close();error(a,"Okno QR sa nepodarilo otvoriť.");
            }
        });
    }
}
