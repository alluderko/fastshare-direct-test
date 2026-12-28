package sk.fsd.v11;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.util.concurrent.TimeUnit;

// Public, localized TMDB pages only. An unavailable translation is optional.
final class Titles {
    private static final String ROOT="https://www.themoviedb.org";
    private static final Pattern CANON=Pattern.compile("<link\\s+rel=\"canonical\"\\s+href=\"https://www\\.themoviedb\\.org([^\"]{1,600})\"");
    private static final Pattern TITLE=Pattern.compile("<meta\\s+property=\"og:title\"\\s+content=\"([^\"<>]{1,360})\"");
    private static final Pattern ORIGINAL=Pattern.compile("<strong>(?:Původní název|Pôvodný názov|Originálny názov|Original Title|Original Name)</strong>\\s*([^<>]{1,360})</p>");
    private static final Pattern HEADING=Pattern.compile("<h3>([^<>]{1,360})</h3>");
    private static final Pattern ESC=Pattern.compile("&#(x[0-9a-fA-F]{1,6}|[0-9]{1,7});");
    private static volatile long backoff;
    private static final Map<Integer,Map<String,String>> episodes=new LinkedHashMap<>();
    static synchronized void remember(int id, Integer season, Integer episode, String title){
        if(id<=0||season==null||episode==null||title==null||title.length()>150)return;
        String key=Cards.norm(title);
        if(key.length()<4||key.matches("(?:episode|epizoda|diel|cast) [0-9]+"))return;
        if(!episodes.containsKey(id)){
            if(episodes.size()>=8)episodes.remove(episodes.keySet().iterator().next());
            episodes.put(id,new HashMap<>());
        }
        Map<String,String> titles=episodes.get(id);
        if(titles.size()<3000){
            String code=season+"/"+episode;
            String old=titles.get(key);
            titles.put(key,old==null||old.equals(code)?code:"");
        }
    }
    static synchronized boolean ambiguous(Cards.Target t,String story){
        Map<String,String> names=episodes.get(t.id);
        return names!=null&&"".equals(names.get(story));
    }
    static synchronized boolean conflict(Cards.Target t,String tail){
        Map<String,String> names=episodes.get(t.id);
        if(names==null||tail.isEmpty())return false;
        String cleaned=tail.replaceAll("^(?:(?:cz|sk|en|dabing|[0-9]{3,4}p) +)+","")
            .replaceAll("(?: +(?:cz|sk|en|dabing|[0-9]{3,4}p|web|dl|x264|hevc|hd))+$","");
        String other=names.get(cleaned);
        return other!=null&&!other.isEmpty()&&!other.equals(t.season+"/"+t.episode);
    }
    static synchronized void clear(){episodes.clear();}
    static String decode(String s){
        Matcher m=ESC.matcher(s);
        StringBuffer out=new StringBuffer();
        while(m.find()){
            String code=m.group(1);
            int n=code.startsWith("x")?Integer.parseInt(code.substring(1),16):Integer.parseInt(code);
            String value=Character.isValidCodePoint(n)?new String(Character.toChars(n)):"";
            m.appendReplacement(out,Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString().replace("&quot;","\"").replace("&apos;","'").replace("&nbsp;"," ")
            .replace("&amp;","&").replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
    }
    static boolean same(String path,String want){
        int slash=want.indexOf('/',want.indexOf('/',1)+1);
        String base=slash<0?want:want.substring(0,slash);
        String suffix=slash<0?"":want.substring(slash);
        return path!=null&&path.matches(Pattern.quote(base)+"(?:-[^/?#]{1,450})?"+Pattern.quote(suffix)+"/?");
    }
    static List<String> parse(String html,String path){
        List<String> out=new ArrayList<>();
        Matcher canonical=CANON.matcher(html);
        if(!canonical.find()||!same(canonical.group(1),path))return out;
        if(path.endsWith("/translations")){
            for(String language:new String[]{"sk-SK","cs-CZ","en-US"}){
                int pos=html.indexOf("id=\""+language+"\"");
                if(pos<0)continue;
                int end=html.indexOf("</table>",pos);
                if(end<0)continue;
                int first=html.indexOf("<h3>",pos);
                if(first<0||first>=end||first-pos>3500)continue;
                Matcher h=HEADING.matcher(html).region(first,end);
                if(h.lookingAt())out.add(decode(h.group(1)));
            }
        }else{
            for(Pattern pattern:new Pattern[]{TITLE,ORIGINAL}){
                Matcher m=pattern.matcher(html);
                if(m.find())out.add(decode(m.group(1)));
            }
        }
        return out;
    }
    static List<String> read(String path,String locale)throws Exception{
        if(System.nanoTime()<backoff)return Collections.emptyList();
        String query=locale.isEmpty()?"":"?language="+locale;
        URL url=new URL(ROOT+path+query);
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(18);
        for(int i=0;i<3;i++){
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setConnectTimeout(5000);c.setReadTimeout(9000);
            c.setRequestProperty("Accept","text/html");
            try{
                int code=c.getResponseCode();
                if(code==429||code==403)backoff=System.nanoTime()+TimeUnit.MINUTES.toNanos(10);
                if(code==301||code==302||code==307||code==308){
                    URL next=new URL(url,c.getHeaderField("Location"));
                    if(!"https".equals(next.getProtocol())||!"www.themoviedb.org".equals(next.getHost())||
                       next.getPort()!=-1||next.getUserInfo()!=null||!same(next.getPath(),path))break;
                    url=new URL(ROOT+next.getPath()+query);continue;
                }
                if(code!=200)break;
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                try(InputStream input=c.getInputStream()){
                    byte[] buf=new byte[8192];int n;
                    while((n=input.read(buf))!=-1){
                        if(data.size()+n>786432||System.nanoTime()>deadline)throw new IOException();
                        data.write(buf,0,n);
                    }
                }
                return parse(data.toString("UTF-8"),path);
            }finally{c.disconnect();}
        }
        return Collections.emptyList();
    }
}
