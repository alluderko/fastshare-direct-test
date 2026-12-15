package sk.fsd.v11;
import android.app.*;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import android.os.SystemClock;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy;
import java.util.*;

final class ExoWindow implements androidx.media3.common.Player.Listener {
    private final Activity activity;
    private final Dialog window;
    private final SurfaceView view;
    private final TextView label;
    private final Reader reader;
    private final boolean filter;
    private ExoPlayer engine;
    private boolean closed,permitted,paused,details,restrictedAudio;
    private String message="";
    private long until;
    private final List<TrackSelectionOverride> audio=new ArrayList<>();
    private final List<String> languages=new ArrayList<>();
    private int current=-1;
    private final Runnable tick=new Runnable(){
        public void run(){
            if(closed)return;
            if(!Panel.active(activity)){window.dismiss();return;}
            try{
                render();Panel.ui.postDelayed(this,800);
            }catch(RuntimeException|LinkageError e){fail("E02 · Nedostupné údaje prehrávača.");}
        }
    };
    ExoWindow(Activity a,Reader r,boolean enableFilter){
        activity=a;reader=r;filter=enableFilter;
        window=new Dialog(a,android.R.style.Theme_Holo_NoActionBar_Fullscreen);
        window.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root=new FrameLayout(a);
        root.setBackgroundColor(Color.BLACK);
        view=new SurfaceView(a);root.addView(view,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        label=new TextView(a);label.setTextColor(Color.WHITE);label.setBackgroundColor(0xd007101d);
        label.setPadding(24,12,24,12);label.setGravity(Gravity.CENTER);
        label.setTextSize(0,Math.max(14,a.getResources().getDisplayMetrics().heightPixels*.025f));
        label.setText("ExoPlayer · Načítavam video…");
        root.addView(label,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));window.setContentView(root);
    }
    void show(){
        window.setOnDismissListener(d->release());
        window.setOnKeyListener((d,key,event)->{
            if(key==KeyEvent.KEYCODE_BACK)return false;
            if(closed||event.getAction()!=KeyEvent.ACTION_DOWN)return true;
            try{
                if(key==KeyEvent.KEYCODE_DPAD_DOWN){
                    if(event.getRepeatCount()==0){details=!details;until=0;render();}
                }else if(key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE){
                    if(event.getRepeatCount()==0){
                        paused=!paused;engine.setPlayWhenReady(permitted&&!paused);notice(paused?"Pauza":"Pokračujem");
                    }
                }else if(key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT){
                    long pos=Math.max(0,engine.getCurrentPosition()+(key==KeyEvent.KEYCODE_DPAD_LEFT?-10000:10000));
                    engine.seekTo(pos);notice(String.format(Locale.ROOT,"%d:%02d",pos/60000,pos/1000%60));
                }else if(key==KeyEvent.KEYCODE_DPAD_UP&&!audio.isEmpty()&&event.getRepeatCount()==0){
                    current=(current+1)%audio.size();
                    engine.setTrackSelectionParameters(engine.getTrackSelectionParameters().buildUpon()
                        .setOverrideForType(audio.get(current)).build());
                    notice("Zvuk · "+languages.get(current));
                }
            }catch(RuntimeException|LinkageError e){fail("E03 · Ovládanie prehrávača zlyhalo.");}
            return true;
        });
        try{
            window.show();
            int target=(int)Math.min(32L<<20,Math.max(8L<<20,Runtime.getRuntime().maxMemory()/8));
            DefaultLoadControl buffers=new DefaultLoadControl.Builder()
                .setBufferDurationsMs(20000,45000,4500,8500).setTargetBufferBytes(target).build();
            engine=new ExoPlayer.Builder(activity).setLoadControl(buffers).build();
            engine.addListener(this);
            engine.setVideoSurfaceView(view);
            engine.setTrackSelectionParameters(engine.getTrackSelectionParameters().buildUpon()
                .setPreferredAudioLanguages("sk","cs","en").build());
            // No automatic full replay after an error. Reader can resume a
            // prematurely closed response once at the exact byte offset.
            ProgressiveMediaSource.Factory factory=new ProgressiveMediaSource.Factory(()->new ExoSource(reader));
            factory.setLoadErrorHandlingPolicy(new DefaultLoadErrorHandlingPolicy(0));
            engine.setPlayWhenReady(false);
            engine.setMediaSource(factory.createMediaSource(MediaItem.fromUri("fsd://local/video")));
            engine.prepare();Panel.ui.post(tick);
        }catch(RuntimeException|LinkageError e){fail("E01 · ExoPlayer sa neotvoril. Skús voľbu Android.");}
    }
    private void notice(String text){message=text;until=SystemClock.elapsedRealtime()+5000;render();}
    private void render(){
        if(closed||engine==null)return;
        boolean buffering=engine.getPlaybackState()==androidx.media3.common.Player.STATE_BUFFERING;
        boolean showHint=SystemClock.elapsedRealtime()<until;
        if(!details&&!buffering&&!showHint&&!paused){label.setVisibility(View.GONE);return;}
        String title=paused?"Pauza":buffering?"Načítavam…":"ExoPlayer";
        long ms=engine.getTotalBufferedDuration();
        String text=title+String.format(Locale.ROOT,"   ·   Zásoba %.1f s",ms/1000.0);
        if(details){
            Format fmt=engine.getVideoFormat();
            if(fmt!=null&&fmt.sampleMimeType!=null&&fmt.sampleMimeType.matches("video/[A-Za-z0-9._+-]{1,28}"))
                text+="   ·   "+fmt.sampleMimeType.substring(6)+" "+fmt.width+"×"+fmt.height;
            if(!reader.bitrate.isEmpty())text+="   ·   priemer "+reader.bitrate;
            text+="\n"+reader.stats();
            DecoderCounters counters=engine.getVideoDecoderCounters();
            if(counters!=null){
                counters.ensureUpdated();
                text+="\nZobrazené snímky "+counters.renderedOutputBufferCount+"   ·   vynechané "+counters.droppedBufferCount;
            }
        }
        if(showHint)text+="\n"+message;
        label.setText(text);label.setVisibility(View.VISIBLE);
    }
    @Override public void onVideoSizeChanged(VideoSize size){
        if(closed||size.width<=0||size.height<=0)return;
        int w=activity.getResources().getDisplayMetrics().widthPixels;
        int h=activity.getResources().getDisplayMetrics().heightPixels;
        float width=size.width*(size.pixelWidthHeightRatio>0?size.pixelWidthHeightRatio:1);
        float scale=Math.min(w/width,(float)h/size.height);
        view.setLayoutParams(new FrameLayout.LayoutParams(Math.round(width*scale),Math.round(size.height*scale),Gravity.CENTER));
    }
    @Override public void onTracksChanged(Tracks tracks){
        if(closed)return;
        try{
            // The host shades the return type of getGroups (Guava).
            Iterable<?> groups=(Iterable<?>)Tracks.class.getMethod("getGroups").invoke(tracks);
            List<String> all=new ArrayList<>();
            audio.clear();languages.clear();current=-1;
            boolean found=false,video=false,decodable=false;
            for(Object item:groups){
                Tracks.Group g=(Tracks.Group)item;
                found=true;
                for(int i=0;i<g.length;i++){
                    if(g.getType()==C.TRACK_TYPE_VIDEO){video=true;decodable|=g.isTrackSupported(i);}
                    if(g.getType()!=C.TRACK_TYPE_AUDIO)continue;
                    String lang=g.getTrackFormat(i).language;
                    if(lang==null||!lang.matches("[A-Za-z0-9_-]{1,24}"))lang="und";
                    all.add(lang);
                    if(!g.isTrackSupported(i))continue;
                    if(g.isTrackSelected(i))current=audio.size();
                    audio.add(new TrackSelectionOverride(g.getMediaTrackGroup(),Collections.singletonList(i)));
                    languages.add(lang);
                }
            }
            restrictedAudio=filter&&Language.hide(all,true);
            if(!found)return;
            if(engine.getPlaybackState()==androidx.media3.common.Player.STATE_READY&&rejectRestrictedAudio())return;
            if(video&&!decodable){fail("E04 · Prehrávač nepodporuje obrazovú stopu. Skús iný súbor alebo voľbu Android.");return;}
            if(!permitted){
                permitted=true;engine.setPlayWhenReady(!paused);
            }
        }catch(Exception|LinkageError e){fail("E05 · Nedajú sa načítať stopy. Skús voľbu Android.");}
    }
    @Override public void onPlaybackStateChanged(int state){
        if(closed)return;
        if(state==androidx.media3.common.Player.STATE_ENDED){window.dismiss();return;}
        if(state==androidx.media3.common.Player.STATE_READY){
            if(rejectRestrictedAudio())return;
            if(!permitted){fail("E06 · Chýbajú údaje o stopách.");return;}
            notice("OK · pauza     ←  → · 10 s     ↑ · zvuk     ↓ · diagnostika     Späť · koniec");
        }
    }
    private boolean rejectRestrictedAudio(){
        if(!restrictedAudio)return false;
        fail("Video obsahuje iba RU alebo UA zvuk. Filter môžeš vypnúť v mobile.");
        return true;
    }
    @Override public void onPlayerError(PlaybackException e){
        if(closed)return;
        int n=e.errorCode;
        String reason=n>=4000&&n<5000?"Dekódovanie videa alebo zvuku.":n>=3000&&n<4000?"Formát súboru.":n>=2000&&n<3000?"Čítanie videa.":"Chyba prehrávača.";
        fail("E"+n+" · "+(reader.failure==null?reason:reader.failure)+"\n"+reader.stats());
    }
    private void fail(String text){
        if(closed)return;
        release();window.dismiss();Panel.error(activity,text);
    }
    private void release(){
        if(closed)return;
        closed=true;Panel.ui.removeCallbacks(tick);reader.cancel();
        try{if(engine!=null)engine.release();}catch(RuntimeException|LinkageError ignored){}
        new Thread(reader::close,"FSD11-stream-close").start();
    }
}
