package sk.fsd.v11;
import java.io.*;
import java.util.*;
import java.net.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

// Never send a playback session to a public detail page. File inspection is
// separately opt-in and accepts a bounded 206 response only.
final class Details {
    interface Access { int mode(); String session()throws Exception; }
    interface PageReader { MediaInfo read(Cards.Pick pick,long until)throws Exception; }
    private static final long MINUTE=TimeUnit.MINUTES.toNanos(1);
    private static final class Entry {
        final MediaInfo info;final long until;
        Entry(MediaInfo m){info=m;until=System.nanoTime()+(m==null?MINUTE:60*MINUTE);}
    }
    private static final Map<String,Entry> cache=new LinkedHashMap<>();
    private static final Set<String> busy=new HashSet<>();
    private static volatile long backoff;
    private static synchronized Entry cached(String id){
        Entry e=cache.get(id);return e!=null&&System.nanoTime()<e.until?e:null;
    }
    static synchronized void clear(){cache.clear();}
    private static synchronized boolean claim(String id){
        return cached(id)==null&&busy.add(id);
    }
    private static synchronized void release(String id,MediaInfo info){
        busy.remove(id);
        if(cache.size()>=256)cache.remove(cache.keySet().iterator().next());
        cache.put(id,new Entry(info));
    }
    private static HttpsURLConnection connect(URL url,long until)throws Exception{
        long left=TimeUnit.NANOSECONDS.toMillis(until-System.nanoTime());
        if(left<100||Thread.currentThread().isInterrupted()||System.nanoTime()<backoff)throw new IOException();
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
        c.setConnectTimeout((int)Math.min(left,5500));c.setReadTimeout((int)Math.min(left,8000));
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        return c;
    }
    private static int status(HttpsURLConnection c)throws IOException{
        int code=c.getResponseCode();
        if(code==429)backoff=System.nanoTime()+2*MINUTE;
        return code;
    }
    static MediaInfo publicPage(Cards.Pick p,long until)throws Exception{
        if(p.video.webshare())return Webshare.detail(p.video);
        if(p.page.isEmpty())return null;
        HttpsURLConnection c=connect(new URL(p.page),until);
        try{
            if(status(c)!=200)return null;
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){
                byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){
                    if(data.size()+n>393216||System.nanoTime()>until)return null;
                    data.write(buf,0,n);
                }
            }
            String html=data.toString("UTF-8");
            if(html.contains("rel=\"canonical\"")&&!html.contains("href=\""+p.page+"\""))return null;
            MediaInfo info=MediaInfo.parse(html);return info.useful()?info:null;
        }finally{c.disconnect();}
    }
    static byte[] readBlock(HttpsURLConnection c,long at,int n,long size,String token)throws IOException{
        if(!Fast.allowed(c.getURL().toString())||!Fast.validSession(token)||at<0||n<=0||n>TrackIndex.PAGE||at>size-n)
            throw new IOException();
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);
        c.setRequestProperty("Accept-Encoding","identity");
        c.setRequestProperty("Range","bytes="+at+"-"+(at+n-1));
        c.setRequestProperty("Cookie","FASTSHARE="+token);
        if(status(c)!=206)throw new IOException();
        String expected="bytes "+at+"-"+(at+n-1)+"/"+size;
        if(!expected.equalsIgnoreCase(c.getHeaderField("Content-Range")))throw new IOException();
        byte[] bytes=new byte[n];
        try(DataInputStream input=new DataInputStream(c.getInputStream())){input.readFully(bytes);}
        return bytes;
    }
    private static MediaInfo probe(Fast.Video file,Access access,long until)throws Exception{
        if(!Fast.allowed(file.url)||access.mode()!=2)return null;
        String token=access.session();
        return new TrackIndex((at,n)->{
            if(access.mode()!=2)throw new IOException();
            try{
                HttpsURLConnection c=connect(new URL(file.url),until);
                try{return readBlock(c,at,n,file.bytes,token);}finally{c.disconnect();}
            }catch(Exception e){throw new IOException();}
        },file.bytes).read();
    }
    private static final ThreadPoolExecutor pages=pool(6),files=pool(2);
    private static ThreadPoolExecutor pool(int n){
        ThreadPoolExecutor p=new ThreadPoolExecutor(n,n,5,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(16),
            r->{Thread t=new Thread(r,"FSD-info");t.setDaemon(true);return t;});
        p.allowCoreThreadTimeOut(true);return p;
    }
    private static String key(Cards.Pick p,boolean file){return (file?"f":"w")+p.video.url+"/"+p.video.bytes;}
    private static MediaInfo known(Cards.Pick p,boolean file){
        Entry e=cached(key(p,file));return e==null?null:e.info;
    }
    private static Void read(Cards.Pick p,boolean file,Access access,long until,PageReader reader){
        String id=key(p,file);
        if(access.mode()<(file?2:1)||System.nanoTime()>until||!claim(id))return null;
        MediaInfo info=null;
        try{info=file?probe(p.video,access,until):reader.read(p,until);}
        catch(Exception ignored){}finally{release(id,info);}
        return null;
    }
    static final class Batch {
        private final Access access;
        private final PageReader reader;
        private final Map<String,FutureTask<Void>> scheduled=new HashMap<>();
        private final Map<String,Long> submitted=new HashMap<>();
        Batch(Access a){this(a,Details::publicPage);}
        Batch(Access a,PageReader r){access=a;reader=r;}
        private void page(Cards.Pick p,long until){
            String id=key(p,false);
            if(p.page.isEmpty()||scheduled.size()>=12||cached(id)!=null||scheduled.containsKey(id))return;
            FutureTask<Void> job=new FutureTask<Void>(()->read(p,false,access,until,reader)){
                protected void done(){synchronized(Batch.this){Batch.this.notifyAll();}}
            };
            submitted.put(id,System.nanoTime());
            scheduled.put(id,job);
            try{pages.execute(job);}catch(RejectedExecutionException e){job.cancel(false);}
        }
        // Overlap public details with pending title translations. Never start
        // paid reads until the final selection is known.
        void startPages(List<Cards.Pick> picks){
            if(access.mode()==0)return;
            long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(9);
            for(Cards.Pick p:picks)page(p,until);
        }
        private boolean pending(Cards.Pick p){
            Future<?> job=scheduled.get(key(p,false));
            return job!=null&&!job.isDone();
        }
        private synchronized boolean awaitPages(List<Cards.Pick> priority,long deadline){
            long usefulAt=0;
            while(true){
                boolean pending=false,lastPending=false,useful=false,required=false;
                for(Cards.Pick p:priority){
                    boolean waiting=pending(p);
                    pending|=waiting;
                    lastPending|=waiting&&p.last;
                    required|=waiting&&p.needsDuration;
                    useful|=known(p,false)!=null;
                }
                if(!pending)return true;
                long now=System.nanoTime();
                if(useful&&usefulAt==0)usefulAt=now;
                long cutoff=required||usefulAt==0?deadline:
                    Math.min(deadline,usefulAt+TimeUnit.MILLISECONDS.toNanos(lastPending?600:180));
                if(now>=cutoff)return false;
                try{TimeUnit.NANOSECONDS.timedWait(this,cutoff-now);}
                catch(InterruptedException ex){Thread.currentThread().interrupt();return false;}
            }
        }
        List<Cards.Pick> finish(List<Cards.Pick> picks,boolean filter,boolean codecs,boolean original){
            int mode=access.mode();
            long start=System.nanoTime(),until=start+TimeUnit.SECONDS.toNanos(9);
            Set<String> selected=new HashSet<>();
            for(Cards.Pick p:picks)selected.add(key(p,false));
            for(Map.Entry<String,FutureTask<Void>> job:scheduled.entrySet())
                if(!selected.contains(job.getKey())&&pages.remove(job.getValue()))job.getValue().cancel(false);
            if(mode>0){
                List<Cards.Pick> ordered=new ArrayList<>(picks),priority=new ArrayList<>(),secondary=new ArrayList<>(),
                    probed=new ArrayList<>();
                List<Future<?>> paid=new ArrayList<>();
                ordered.sort(Comparator.comparing(p->!p.last));
                boolean confirmed=picks.stream().anyMatch(p->!p.needsDuration);
                int index=0;
                for(Cards.Pick p:ordered){
                    boolean probe=!p.video.webshare()&&mode==2&&probed.size()<4&&p.ext.matches("MKV|WEBM|MP4|MOV|M4V");
                    boolean optionalStory=confirmed&&p.needsDuration&&!p.episode.isEmpty()&&!p.last;
                    (!optionalStory&&(index++<4||p.last||probe)?priority:secondary).add(p);
                    if(probe){
                        probed.add(p);
                        if(cached(key(p,true))==null){
                            try{paid.add(files.submit(()->read(p,true,access,until,reader)));}
                            catch(RejectedExecutionException ignored){}
                        }
                    }
                }
                for(Cards.Pick p:priority)page(p,until);
                for(Cards.Pick p:secondary)page(p,until);
                // Public details can already have been running during provider search.
                // Budget from submission, with a separate allowance for identity checks.
                long publicDeadline=start;
                for(Cards.Pick p:priority){
                    Long began=submitted.get(key(p,false));
                    if(began==null||!pending(p))continue;
                    long allowance=p.needsDuration?2400:p.last?1700:1250;
                    publicDeadline=Math.max(publicDeadline,began+TimeUnit.MILLISECONDS.toNanos(allowance));
                }
                long paidDeadline=start+TimeUnit.MILLISECONDS.toNanos(2800);
                if(awaitPages(priority,publicDeadline)){
                    List<Future<?>> tail=new ArrayList<>();
                    for(Cards.Pick p:secondary)if(pending(p))tail.add(scheduled.get(key(p,false)));
                    long secondaryDeadline=Math.min(start+TimeUnit.MILLISECONDS.toNanos(1250),
                        System.nanoTime()+TimeUnit.MILLISECONDS.toNanos(90));
                    await(tail,secondaryDeadline);
                }
                await(paid,paidDeadline);
                // A public list can contradict an otherwise definitive embedded language list.
                if(filter){
                    List<Future<?>> corroboration=new ArrayList<>();
                    for(Cards.Pick p:probed){
                        MediaInfo file=known(p,true);
                        if(pending(p)&&file!=null&&file.embedded&&!file.fromTitle&&Language.hide(file.audio,true)&&
                            (p.hint.audio.isEmpty()||Language.hide(p.hint.audio,true)))
                            corroboration.add(scheduled.get(key(p,false)));
                    }
                    await(corroboration,paidDeadline);
                }
            }
            List<Cards.Pick> out=new ArrayList<>();
            for(Cards.Pick p:picks){
                MediaInfo web=mode>0?known(p,false):null;
                if(p.needsDuration&&(web==null||web.seconds<=0))continue;
                if(web!=null&&p.video.webshare()){
                    if(web.unavailable||web.seconds>0&&p.wsTarget!=null&&Match.file(p.wsTarget,p.video.title,p.wsStem,web.seconds)==null)continue;
                    p.needsDuration=false;
                    if(web.height>0)p.quality=web.height;
                }
                p.describe(web,mode==2?known(p,true):null,filter,codecs,original);
                if(!p.hidden)out.add(p);
            }
            out.sort(Cards.ORDER);
            return Copies.group(out,codecs,original);
        }
    }
    private static void await(List<Future<?>> work,long deadline){
        for(Future<?> job:work){
            long left=deadline-System.nanoTime();if(left<=0)break;
            try{job.get(left,TimeUnit.NANOSECONDS);}
            catch(InterruptedException ex){Thread.currentThread().interrupt();break;}
            catch(ExecutionException|TimeoutException ignored){}
        }
    }
}
