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
    private static void submit(Cards.Pick p,boolean file,Access access,long until,List<Future<?>> work){
        String id=key(p,file);
        if(cached(id)!=null)return;
        try{
            work.add((file?files:pages).submit(()->{
                if(access.mode()<(file?2:1)||System.nanoTime()>until||!claim(id))return;
                MediaInfo info=null;
                try{info=file?probe(p.video,access,until):publicPage(p,until);}
                catch(Exception ignored){}finally{release(id,info);}
            }));
        }catch(RejectedExecutionException ignored){}
    }
    static final class Batch {
        private final Access access;
        private final Set<String> scheduled=new HashSet<>();
        private final List<Future<?>> first=new ArrayList<>(),rest=new ArrayList<>();
        Batch(Access a){access=a;}
        private void page(Cards.Pick p,long until,boolean priority){
            if(!p.page.isEmpty()&&scheduled.size()<12&&cached(key(p,false))==null&&scheduled.add(key(p,false)))
                submit(p,false,access,until,priority?first:rest);
        }
        // Overlap public details with pending title translations. Never start
        // paid reads until the final selection is known.
        void startPages(List<Cards.Pick> picks){
            if(access.mode()==0)return;
            long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(9);
            for(Cards.Pick p:picks)page(p,until,true);
        }
        List<Cards.Pick> finish(List<Cards.Pick> picks,boolean filter,int density){
            int mode=access.mode();
            long start=System.nanoTime(),until=start+TimeUnit.SECONDS.toNanos(9);
            if(mode>0){
                int probes=0,index=0;
                for(Cards.Pick p:picks){
                    boolean probe=mode==2&&probes<4&&p.ext.matches("MKV|WEBM|MP4|MOV|M4V");
                    page(p,until,index++<4||probe);
                    if(probe){
                        probes++;submit(p,true,access,until,first);
                    }
                }
                await(first,start+TimeUnit.MILLISECONDS.toNanos(mode==2?4300:2400));
                await(rest,start+TimeUnit.MILLISECONDS.toNanos(1250));
            }
            List<Cards.Pick> out=new ArrayList<>();
            for(Cards.Pick p:picks){
                p.dense=density==0;
                p.describe(mode>0?known(p,false):null,mode==2?known(p,true):null,filter,density==2);
                if(!p.hidden)out.add(p);
            }
            out.sort(Cards.ORDER);
            return out;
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
