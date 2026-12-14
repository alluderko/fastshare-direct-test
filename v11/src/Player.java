package sk.fsd.v11;
import android.app.*;
import android.graphics.Color;
import android.media.*;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import com.lagradost.cloudstream3.AcraApplication;

final class Player {
    private static final class Source extends MediaDataSource {
        final Reader reader;
        Source(Reader r){reader=r;}
        public long getSize(){return reader.length();}
        public int readAt(long at,byte[] b,int off,int count)throws IOException{return reader.read(at,b,off,count);}
        public void close(){reader.close();}
    }
    final Activity activity;
    final Dialog window;
    final MediaPlayer player;
    final Reader reader;
    final SurfaceView view;
    final TextView label;
    final boolean filter;
    final AtomicBoolean ended=new AtomicBoolean();
    boolean ready=false,started=false;
    int audio=-1;
    List<Integer> tracks=new ArrayList<>();
    List<String> langs=new ArrayList<>();
    final Runnable hide=()->hideText();
    void hideText(){label.setVisibility(View.GONE);}
    void notice(String msg){
        label.setText(msg);label.setVisibility(View.VISIBLE);Panel.ui.removeCallbacks(hide);Panel.ui.postDelayed(hide,4600);
    }
    Player(Activity a,Reader r,boolean enableFilter){
        activity=a;reader=r;filter=enableFilter;
        window=new Dialog(a,android.R.style.Theme_Holo_NoActionBar_Fullscreen);
        window.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root=new FrameLayout(a);
        root.setBackgroundColor(Color.BLACK);
        view=new SurfaceView(a);root.addView(view,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        label=new TextView(a);label.setTextColor(Color.WHITE);label.setBackgroundColor(0xbb07101d);
        label.setPadding(26,12,26,12);label.setGravity(Gravity.CENTER);label.setText("Načítavam video…");
        root.addView(label,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));window.setContentView(root);
        player=new MediaPlayer();
    }
    void show(){
        window.setOnDismissListener(x->release());
        window.setOnKeyListener((dialog,key,event)->{
            if(key==KeyEvent.KEYCODE_BACK)return false;
            if(event.getAction()!=KeyEvent.ACTION_DOWN||!ready||ended.get())return true;
            try{
                if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){
                    if(player.isPlaying()){player.pause();notice("Pauza");}else{player.start();notice("Prehrávanie");}
                }else if(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT){
                    int pos=Math.max(0,player.getCurrentPosition()+(key==KeyEvent.KEYCODE_DPAD_LEFT?-10000:10000));
                    player.seekTo(pos);notice(String.format(Locale.ROOT,"%d:%02d",pos/60000,pos/1000%60));
                }else if(key==KeyEvent.KEYCODE_DPAD_UP&&!tracks.isEmpty()){
                    audio=(audio+1)%tracks.size();player.selectTrack(tracks.get(audio));notice("Zvuk · "+langs.get(audio));
                }
            }catch(RuntimeException e){notice("Táto voľba nie je dostupná.");}
            return true;
        });
        player.setOnErrorListener((mp,what,extra)->{fail(reader.failure!=null?reader.failure:"Prehrávač Androidu · "+what+" / "+extra+". Skús MP4 s H.264.");return true;});
        player.setOnCompletionListener(mp->window.dismiss());
        player.setOnVideoSizeChangedListener((mp,w,h)->{
            if(w<=0||h<=0||ended.get())return;
            int width=activity.getResources().getDisplayMetrics().widthPixels;
            int height=activity.getResources().getDisplayMetrics().heightPixels;
            float scale=Math.min((float)width/w,(float)height/h);
            view.setLayoutParams(new FrameLayout.LayoutParams(Math.round(w*scale),Math.round(h*scale),Gravity.CENTER));
        });
        player.setOnPreparedListener(mp->{
            if(ended.get())return;
            try{
                int best=0;
                MediaPlayer.TrackInfo[] info=mp.getTrackInfo();
                for(int i=0;i<info.length;i++){
                    if(info[i].getTrackType()!=MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO)continue;
                    String lang=info[i].getLanguage();
                    if(lang==null)lang="und";
                    tracks.add(i);langs.add(lang);
                    String code=lang.toLowerCase(Locale.ROOT).split("[-_]")[0];
                    int score=code.matches("sk|slk|slo")?5:code.matches("cz|cs|cze|ces")?4:code.matches("en|eng")?3:
                        Language.hide(Collections.singletonList(code),true)?0:1;
                    if(score>best){best=score;audio=tracks.size()-1;}
                }
                if(filter&&Language.hide(langs,true)){fail("Video má podľa prehrávača iba RU alebo UA zvuk. Filter môžeš vypnúť v mobile.");return;}
                if(audio>=0)try{mp.selectTrack(tracks.get(audio));}catch(Exception ignored){}
                ready=true;mp.start();
                notice("OK · pauza     ←  → · 10 s     ↑ · zvuk     Späť · koniec     "+(langs.isEmpty()?"":langs.toString()));
            }catch(Exception e){fail("Prehrávač nedokázal spustiť video.");}
        });
        view.getHolder().addCallback(new SurfaceHolder.Callback(){
            public void surfaceCreated(SurfaceHolder h){
                if(ended.get()||started)return;
                started=true;
                try{
                    player.setDisplay(h);
                    new Thread(()->{
                        try{
                            if(ended.get())return;
                            player.setDataSource(new Source(reader));
                            if(!ended.get())player.prepareAsync();
                        }catch(Exception e){
                            Panel.ui.post(()->fail(reader.failure==null?"Prehrávač nedokázal otvoriť zdroj.":reader.failure));
                        }
                    },"FSD11-prepare").start();
                }catch(Exception e){fail("Prehrávač nedokázal otvoriť zdroj.");}
            }
            public void surfaceChanged(SurfaceHolder h,int f,int w,int height){}
            public void surfaceDestroyed(SurfaceHolder h){release();Panel.ui.post(()->{if(window.isShowing())window.dismiss();});}
        });
        try{window.show();}catch(Exception e){release();}
    }
    void fail(String msg){
        if(!ended.get()&&AcraApplication.getActivity()==activity){
            window.dismiss();Panel.error(activity,msg);
        }else release();
    }
    void release(){
        if(!ended.compareAndSet(false,true))return;
        Panel.ui.removeCallbacks(hide);
        new Thread(()->{try{player.release();}catch(RuntimeException ignored){}finally{reader.close();}},"FSD11-close").start();
    }
}
