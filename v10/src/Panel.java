package sk.fsd.v10;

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
        private final String marker;
        final boolean existed,ok;
        Pref(Context c){
            store=c.getSharedPreferences("sk.fsd.v10.test", Context.MODE_PRIVATE);
            existed=store.contains("id");
            marker=store.getString("id",Local.randomId(3).toUpperCase(Locale.ROOT));
            ok=existed || store.edit().putString("id",marker).commit();
        }
        public String marker(){return marker;}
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
    static void open(){
        final Activity activity=AcraApplication.getActivity();
        if(activity==null||activity.isFinishing())throw new IllegalStateException("FSD10: Chýba aktívne okno TV.");
        final Pref prefs=new Pref(activity.getApplicationContext());
        Local attempt=null;Bitmap bitmap=null;
        try{
            attempt=new Local(lan(),prefs);bitmap=bitmap(attempt.link());attempt.start();
        }catch(Exception e){if(attempt!=null)attempt.close();attempt=null;}
        final Local web=attempt; final Bitmap image=bitmap;
        ui.post(()->{
            if(activity.isFinishing()||AcraApplication.getActivity()!=activity){if(web!=null)web.close();return;}
            try{
                if(shown!=null)shown.dismiss();
                final Dialog d=new Dialog(activity,android.R.style.Theme_Holo_NoActionBar_Fullscreen);
                shown=d;
                LinearLayout root=new LinearLayout(activity);
                root.setBackgroundColor(0xff0b111c);root.setGravity(Gravity.CENTER);
                int h=activity.getResources().getDisplayMetrics().heightPixels;
                if(image!=null){ImageView iv=new ImageView(activity);iv.setImageBitmap(image);
                    root.addView(iv,h*54/100,h*54/100);}
                LinearLayout right=new LinearLayout(activity);right.setOrientation(LinearLayout.VERTICAL);
                right.setPadding(h/15,0,0,0);root.addView(right,h*84/100,-2);
                TextView title=new TextView(activity);title.setText("FastShare Direct   /   V10");
                title.setTextSize(0,h*.049f);title.setTextColor(0xff76e8c3);right.addView(title);
                TextView status=new TextView(activity);status.setTextSize(0,h*.033f);status.setTextColor(Color.WHITE);
                right.addView(status);
                Button close=new Button(activity);close.setText("Zavrieť");close.setOnClickListener(v->d.dismiss());right.addView(close);
                d.setContentView(root);
                final long until=SystemClock.elapsedRealtime()+240000;
                Runnable tick=new Runnable(){public void run(){
                    long left=(until-SystemClock.elapsedRealtime()+999)/1000;
                    if(!d.isShowing())return;
                    if(left<=0 || activity.isFinishing() || AcraApplication.getActivity()!=activity){d.dismiss();return;}
                    String msg=web==null?"Bez lokálnej adresy. Skontroluj Wi-Fi a spusti test znova.":
                        "Naskenuj QR kód mobilom na rovnakej sieti. Toto okno nechaj otvorené.\n\nZostáva "+(left/60)+":"+String.format(Locale.ROOT,"%02d",left%60);
                    status.setText("\n"+msg+"\n\nBox  "+prefs.marker()+(prefs.ok?(prefs.existed?"  ·  načítané":"  ·  uložené"):"  ·  chyba zápisu")+
                        "\nFilter RU / UA   "+(prefs.filter()?"zapnutý":"vypnutý")+"\n");
                    ui.postDelayed(this,800);
                }};
                d.setOnDismissListener(x->{ui.removeCallbacks(tick);if(web!=null)web.close();if(shown==d)shown=null;});
                d.show();close.requestFocus();tick.run();
            }catch(RuntimeException e){
                if(web!=null)web.close();
                Toast.makeText(activity,"FastShare V10: okno QR sa nepodarilo otvoriť.",Toast.LENGTH_LONG).show();
            }
        });
    }
}
