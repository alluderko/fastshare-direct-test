package sk.fsd.v11;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import static java.util.concurrent.TimeUnit.*;
import static sk.fsd.v11.Cards.*;

final class Skt {
    static final String NAME="SKTorrent Online", BASE="https://online.sktorrent.eu";
    static final Skt live=new Skt();
    private static final Pattern LINK=Pattern.compile("(?i)<a\\s+[^>]*?href=[\"'](/video/([0-9]{1,10})/[^\"'<>\\s]*)[\"']");
    private static final Pattern TITLE=Pattern.compile("(?i)class=[\"']video-title[^\"']*[\"'][^>]*>([^<]{1,400})<");
    private static final Pattern TIME=Pattern.compile("class=[\"']duration[\"']>\\s*(?:(\\d{1,2}):)?(\\d{1,2}):(\\d{2})\\s*<");
    private static final Pattern SOURCE=Pattern.compile("(?i)<source\\b[^>]{1,4096}>");
    private static final Pattern SRC=Pattern.compile("(?i)\\ssrc=[\"']([^\"']+)[\"']");
    private static final Pattern HEIGHT=Pattern.compile("(?i)\\s(?:res|label)=[\"']([0-9]{3,4})p?[\"']");
    static boolean host(URI u){
        String h=u.getHost();
        return "https".equals(u.getScheme())&&h!=null&&(h.equals("sktorrent.eu")||h.endsWith(".sktorrent.eu"))
            &&u.getRawUserInfo()==null&&u.getFragment()==null&&(u.getPort()==-1||u.getPort()==443);
    }
    static String decode(String s){
        return s.replace("&#039;","'").replace("&#39;","'").replace("&quot;","\"").replace("&nbsp;"," ").replace("&amp;","&").trim();
    }
    static final class Hit {
        final String path,id,title;final long seconds;
        Hit(String p,String i,String t,long s){path=p;id=i;title=t;seconds=s;}
    }
    static List<Hit> parse(String html){
        List<Hit> hits=new ArrayList<>();
        Matcher link=LINK.matcher(html);
        while(link.find()&&hits.size()<48){
            int end=html.indexOf("</a>",link.end());
            if(end<0||end-link.end()>8192)continue;
            String block=html.substring(link.end(),end);
            Matcher title=TITLE.matcher(block),time=TIME.matcher(block);
            if(!title.find()||!time.find())continue;
            long seconds=(time.group(1)==null?0:3600*Long.parseLong(time.group(1)))+
                60*Long.parseLong(time.group(2))+Long.parseLong(time.group(3));
            String name=decode(title.group(1)).replaceAll("[\\p{Cntrl}\\p{Cf}]"," ");
            if(seconds>0&&name.length()<=290)hits.add(new Hit(decode(link.group(1)),link.group(2),name,seconds));
        }
        return hits;
    }
    static Map<String,Integer> sources(String html){
        Map<String,Integer> out=new LinkedHashMap<>();
        Matcher tag=SOURCE.matcher(html);
        while(tag.find()&&out.size()<6){
            Matcher src=SRC.matcher(tag.group()),height=HEIGHT.matcher(tag.group());
            if(!src.find())continue;
            try{
                URI u=URI.create(BASE+"/").resolve(decode(src.group(1)));
                if(!host(u)||!u.getPath().endsWith(".mp4"))continue;
                out.put(u.toASCIIString(),height.find()?Integer.parseInt(height.group(1)):0);
            }catch(IllegalArgumentException ignored){}
        }
        return out;
    }
    static final class Missing extends IOException {}
    // Only the original website may receive its short-lived anonymous session.
    static void headers(HttpsURLConnection c,String ref,String cookie){
        URL url=c.getURL();
        boolean own="online.sktorrent.eu".equalsIgnoreCase(url.getHost())&&"https".equals(url.getProtocol())&&
            (url.getPort()==-1||url.getPort()==443)&&url.getUserInfo()==null;
        c.setRequestProperty("Referer",own?ref:BASE+"/");
        if(own&&!cookie.isEmpty())c.setRequestProperty("Cookie",cookie);
    }
    // A session is scoped to one public search. No storage credentials or shared cookie jar.
    static class Session {
        String cookie="",ref=BASE+"/";
        boolean renewed;
        int timeout=3500;
        volatile String status="čakám";
        HttpsURLConnection open(String url,boolean media)throws Exception{
            URI uri=URI.create(url);
            if(!host(uri))throw new IOException();
            HttpsURLConnection c=(HttpsURLConnection)new URL(uri.toASCIIString()).openConnection();
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setConnectTimeout(timeout);c.setReadTimeout(timeout);
            headers(c,ref,cookie);
            return c;
        }
        void remember(Map<String,List<String>> fields){
            for(Map.Entry<String,List<String>> entry:fields.entrySet()){
                if(!"Set-Cookie".equalsIgnoreCase(entry.getKey())||entry.getValue()==null)continue;
                for(String value:entry.getValue()){
                    String pair=value.split(";",2)[0].trim();
                    if(pair.matches("AVS=[a-zA-Z0-9,-]{1,160}"))cookie=pair;
                }
            }
        }
        String get(String url)throws Exception{return page(url,2);}
        static boolean missing(URI next){
            return BASE.equals(next.getScheme()+"://"+next.getRawAuthority())&&
                "/error/video_missing".equals(next.getPath());
        }
        String page(String url,int hops)throws Exception{
            if(!url.startsWith(BASE+"/"))throw new IOException();
            HttpsURLConnection c=open(url,false);
            try{
                int code=c.getResponseCode();
                remember(c.getHeaderFields());
                if(code>=300&&code<400&&hops>0&&c.getHeaderField("Location")!=null){
                    URI next=URI.create(url).resolve(c.getHeaderField("Location"));
                    if(missing(next)){
                        status="video_missing (404)";throw new Missing();
                    }
                    if(next.getPath().matches("/login(/.*)?")){
                        status="presmerovanie na prihlásenie";throw new IOException();
                    }
                    if(next.getPath().startsWith("/video/")||next.getPath().equals("/search/videos")){
                        c.disconnect();return page(next.toASCIIString(),hops-1);
                    }
                }
                if(code!=200){
                    boolean video=url.startsWith(BASE+"/video/");
                    status=(video?"video ":"hľadanie ")+"HTTP "+code;
                    if(video&&code==404)throw new Missing();
                    throw new IOException();
                }
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                try(InputStream in=c.getInputStream()){
                    byte[] b=new byte[8192];int n;
                    while((n=in.read(b))!=-1){
                        if(data.size()+n>786432||Thread.currentThread().isInterrupted())throw new IOException();
                        data.write(b,0,n);
                    }
                }
                return data.toString("UTF-8");
            }finally{c.disconnect();}
        }
        String detail(String search,Hit hit)throws Exception{
            ref=search;
            String address=BASE+hit.path;
            try{
                String html=get(address);
                ref=URI.create(address).toASCIIString();
                return html;
            }catch(Missing missing){
                if(renewed)throw missing;
                renewed=true;
                ref=BASE+"/";
                for(Hit next:parse(get(search))){
                    if(!hit.id.equals(next.id)||!hit.title.equals(next.title)||hit.seconds!=next.seconds||
                        hit.path.equals(next.path))continue;
                    ref=search;
                    String html=get(BASE+next.path);
                    ref=URI.create(BASE+next.path).toASCIIString();
                    return html;
                }
                throw missing;
            }
        }
        long size(String url)throws Exception{
            for(int i=0;i<4;i++){
                HttpsURLConnection c=open(url,true);
                try{
                    c.setRequestProperty("Range","bytes=0-0");c.setRequestProperty("Accept-Encoding","identity");
                    int code=c.getResponseCode();
                    if(code>=300&&code<400){url=URI.create(url).resolve(c.getHeaderField("Location")).toString();continue;}
                    if(code!=206){status="MP4 HTTP "+code;return 0;}
                    String type=c.getContentType();
                    if(type==null||!(type.startsWith("video/")||type.startsWith("application/octet-stream")))return 0;
                    return Reader.checkRange(c.getHeaderField("Content-Range"),0);
                }finally{c.disconnect();}
            }
            return 0;
        }
    }
    static final class Item {
        final Hit hit;final String url;final long bytes;final int height;
        final String ref,cookie;
        Item(Hit h,String u,long n,int res,Session s){hit=h;url=u;bytes=n;height=res;ref=s.ref;cookie=s.cookie;}
        Pick pick(Target t){
            Match m=match(t,hit);if(m==null)return null;
            Fast.Video v=new Fast.Video(hit.title+".mp4",url,bytes,hit.seconds,NAME,"");
            v.sktId=hit.id;v.sktRef=ref;v.sktCookie=cookie;
            Pick p=new Pick(v,height,m.points,"",m.rest);
            if(t.episode>=0)p.episode=String.format(Locale.ROOT,"S%02dE%02d",t.season,t.episode);
            if(m.part>0)p.episode+=" · "+m.part+". príbeh z 2";
            p.last=Recent.file(v).equals(t.recent);
            return p;
        }
    }
    static Match match(Target t,Hit h){
        String stem=norm(h.title);
        Match m=Match.file(t,h.title+".mp4",stem,h.seconds);
        if(m==null&&t.episode<0&&t.year>0&&h.title.contains(" / ")&&Match.year(stem,t.year,0)>0&&
            !Match.BAD.matcher(stem).find()&&!Match.TV.matcher(stem).find()&&!Match.OTHER.matcher(stem).find()){
            String tail=h.title.substring(h.title.lastIndexOf(" / ")+3);
            m=Match.file(t,tail+".mp4",norm(tail),h.seconds);
        }
        return m;
    }
    static List<Item> search(Target t,String term,Session s)throws Exception{
        List<Item> out=new ArrayList<>();
        String search=BASE+"/search/videos?search_query="+URLEncoder.encode(term,"UTF-8");
        List<Hit> hits=parse(s.get(search));
        s.status="bez zhody";
        hits.sort(Comparator.comparing(h->!t.recent.startsWith("skt/"+h.id+"/")));
        Set<String> seen=new HashSet<>();
        for(Hit h:hits){
            if(seen.size()>=2||Thread.currentThread().isInterrupted())break;
            if(match(t,h)==null||!seen.add(h.id))continue;
            try{
                s.status="overujem video";
                Map<String,Integer> sources=sources(s.detail(search,h));
                s.status=sources.isEmpty()?"bez MP4":"nedostupné MP4";
                List<String> urls=new ArrayList<>(sources.keySet());
                urls.sort(Comparator.comparingInt((String u)->sources.get(u)).reversed());
                for(String url:urls){
                    long n;
                    try{n=s.size(url);}catch(IOException e){continue;}
                    if(n>0&&n<=1000000000000L){out.add(new Item(h,url,n,sources.get(url),s));break;}
                }
            }catch(Exception ignored){if(s.status.equals("overujem video"))s.status="chyba videa";}
        }
        if(!out.isEmpty())s.status="overené";
        return out;
    }
    static String test(){
        Session s=new Session();s.timeout=8500;
        try{
            Target t=new Target(encode("Elf",2003,null,null,97));
            List<Item> found=search(t,"Elf",s);
            if(found.isEmpty())return "SKT · "+s.status;
            Pick p=found.get(0).pick(t);
            s.status="čítanie MP4";
            try(Reader reader=new Reader(p.video,null)){
                return reader.prepare(0)==p.video.bytes?"SKT OK · MP4 odpovedá, prvý bajt načítaný":"SKT · nesúhlasí veľkosť";
            }
        }catch(Exception e){return "SKT · "+(s.status.equals("čakám")?"chyba spojenia":s.status);}
    }
    private final ThreadPoolExecutor pool=new ThreadPoolExecutor(2,2,5,SECONDS,new ArrayBlockingQueue<>(4),
        r->{Thread w=new Thread(r,"NuvioCine-SKT");w.setDaemon(true);return w;});
    private final Map<String,Task> cache=new LinkedHashMap<>();
    Skt(){pool.allowCoreThreadTimeOut(true);}
    static final class Task extends FutureTask<List<Item>>{
        volatile long expires=Long.MAX_VALUE;
        final Session session;
        Task(Callable<List<Item>> work,Session session){super(work);this.session=session;}
        String status(){
            if(!isDone())return "prebieha";
            return isCancelled()||session.status.equals("čakám")?"nedostupné":session.status;
        }
        protected void done(){expires=System.nanoTime()+SECONDS.toNanos(items().isEmpty()?8:90);}
        List<Item> items(){if(isDone())try{return get();}catch(Exception ignored){}return Collections.emptyList();}
    }
    synchronized void clear(){for(Task task:cache.values())task.cancel(true);cache.clear();pool.purge();}
    synchronized Task start(String data,String recent,String term,Session s)throws Exception{
        Target t=new Target(data);t.recent=recent;
        String key=Recent.key(t)+"|"+t.key+"|"+t.year+"|"+t.season+"|"+t.episode+"|"+norm(term);
        Task task=cache.get(key);
        if(task!=null&&task.expires>System.nanoTime())return task;
        if(t.episode<0)t.alias(term);
        task=new Task(()->{try{return search(t,term,s);}finally{s.cookie="";s.ref=BASE+"/";}},s);
        if(cache.size()>=16)cache.remove(cache.keySet().iterator().next());
        cache.put(key,task);
        try{pool.execute(task);}catch(RejectedExecutionException e){task.cancel(false);}
        return task;
    }
    // Never extend a normal successful lookup. Only reuse the existing recent/empty budgets.
    static String diagnostic(List<Task> tasks){
        if(tasks.isEmpty())return "";
        String status=tasks.get(0).status();
        for(Task task:tasks){
            String other=task.status();
            if(other.equals("overené"))return " · SKT OK";
            if(status.equals("bez zhody"))status=other;
        }
        return " · SKT "+status;
    }
    static void await(List<Task> tasks,long start,boolean empty,String recent){
        if(!empty&&!recent.startsWith("skt/"))return;
        long until=start+MILLISECONDS.toNanos(empty?4500:1700);
        while(System.nanoTime()<until){
            boolean done=true;
            for(Task task:tasks){
                if(!task.isDone())done=false;
                for(Item i:task.items())if(empty||recent.equals("skt/"+i.hit.id+"/"+i.bytes))return;
            }
            if(done)return;
            try{Thread.sleep(15);}catch(InterruptedException e){Thread.currentThread().interrupt();return;}
        }
    }
    static List<Pick> merge(Target t,List<Pick> existing,List<Task> tasks,boolean codecs,boolean original){
        List<Pick> out=new ArrayList<>(existing);
        Set<String> ids=new HashSet<>(),urls=new HashSet<>();
        for(Task task:tasks)for(Item item:task.items()){
            Pick p=item.pick(t);
            if(p!=null&&ids.add(item.hit.id)&&urls.add(item.url)){p.describe(null,null,true,codecs,original);out.add(p);}
        }
        if(out.size()==existing.size())return existing;
        out.sort(Cards.ORDER);
        out=Copies.group(out,codecs,original);
        return out;
    }
}
