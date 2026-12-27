package sk.fsd.v11;
import java.io.*;
import java.util.*;
import java.net.*;
import org.json.*;

final class Fast {
    static final String LOGIN="https://fastshare.cloud/sql.php";
    static final class Problem extends IOException {
        final String display;
        Problem(String text){super(text);display=text;}
    }
    static String message(Throwable t){
        if(t instanceof Problem)return ((Problem)t).display;
        if(t instanceof javax.net.ssl.SSLException)return "Spojenie HTTPS zlyhalo. Skontroluj dátum a čas na TV.";
        if(t instanceof SocketTimeoutException)return "FastShare neodpovedal včas.";
        if(t instanceof UnknownHostException)return "TV box nenašiel server FastShare.";
        if(t instanceof JSONException)return "FastShare nevrátil očakávanú odpoveď JSON.";
        if(t instanceof IOException)return "Chyba spojenia s FastShare.";
        return "Nepodarilo sa spracovať reláciu. Skús ju odstrániť a prihlásiť sa znova.";
    }
    static boolean validSession(String token){
        return token!=null && token.matches("[a-zA-Z0-9._~+/=-]{12,512}");
    }
    static byte[] encode(String user,String pass)throws Exception{
        return ("login="+URLEncoder.encode(user,"UTF-8")+"&heslo="+URLEncoder.encode(pass,"UTF-8")).getBytes("UTF-8");
    }
    // Only a scoped playback cookie received after form submission can be saved.
    static String webSession(int status,Map<String,List<String>> fields)throws Problem{
        if(status!=200 && status!=302 && status!=303){
            if(status==429)throw new Problem("W29 · HTTP 429. Skús to až neskôr.");
            throw new Problem("W01 · HTTP "+status+". FastShare neprijal požiadavku. Relácia sa neuložila.");
        }
        String result=null;
        boolean present=false,wrongScope=false;
        for(Map.Entry<String,List<String>> entry:fields.entrySet()){
            if(!"Set-Cookie".equalsIgnoreCase(entry.getKey()) || entry.getValue()==null)continue;
            for(String raw:entry.getValue()){
                if(raw==null||raw.length()>8192)continue;
                List<HttpCookie> parsed;
                try{parsed=HttpCookie.parse(raw);}catch(IllegalArgumentException ex){continue;}
                for(HttpCookie cookie:parsed){
                    if(!"FASTSHARE".equals(cookie.getName()))continue;
                    present=true;
                    String domain=cookie.getDomain(),path=cookie.getPath();
                    if(!("fastshare.cloud".equalsIgnoreCase(domain)||".fastshare.cloud".equalsIgnoreCase(domain))
                        ||(path!=null&&!"/".equals(path)&&!"/download.php".equals(path))){
                        wrongScope=true;continue;
                    }
                    String v=cookie.getValue();
                    if(cookie.hasExpired()||cookie.getMaxAge()==0||!validSession(v))continue;
                    if(result!=null&&!result.equals(v))throw new Problem("W05 · FastShare vrátil nejednoznačnú reláciu.");
                    result=v;
                }
            }
        }
        if(result!=null)return result;
        if(wrongScope)throw new Problem("W04 · Relácia neplatí pre servery s videom.");
        if(present)throw new Problem("W03 · Neplatná alebo ukončená relácia.");
        return null;
    }

    static boolean dataHost(URI u){
        String host=u.getHost();
        return "https".equals(u.getScheme())&&u.getRawUserInfo()==null&&u.getPort()==-1&&u.getFragment()==null&&
            host!=null&&host.matches("data[0-9]{0,3}\\.fastshare\\.cloud");
    }
    static boolean allowed(String raw){
        try{
            URI u=new URI(raw);
            return dataHost(u)&&"/download.php".equals(u.getRawPath())&&u.getRawQuery()!=null&&u.getRawQuery().matches("id=[0-9]{1,16}");
        }catch(Exception e){return false;}
    }
    // The preview and playback of this upload show another film. A corrected
    // file under a different ID or size must still be eligible.
    static boolean mislabeled(String url,long bytes,String name){
        return bytes==434389092L&&url.endsWith("?id=34714413")&&allowed(url)&&
            Cards.norm(name).contains("lucy shimmers and the prince of peace");
    }
    static final class Video {
        final String title,url,provider,sha256;
        final long bytes,seconds;
        Video(String title,String url,long bytes){this(title,url,bytes,0);}
        Video(String title,String url,long bytes,long seconds){
            this(title,url,bytes,seconds,"FastShare","");
        }
        Video(String title,String url,long bytes,long seconds,String provider,String sha256){
            this.title=title;this.url=url;this.bytes=bytes;this.seconds=seconds;
            this.provider=provider;
            this.sha256=sha256!=null&&sha256.length()==64&&sha256.matches("[0-9a-fA-F]{64}")&&
                !sha256.matches("0+")?sha256.toLowerCase(Locale.ROOT):"";
        }
        // Reuse a signed link for seeks on this card only. Never persist it.
        private Video resolved;
        private long resolvedAt;
        synchronized Video playback(String token)throws Exception{
            if(!webshare())throw new IOException();
            if(resolved==null||System.nanoTime()-resolvedAt>60000000000L){
                resolved=Webshare.resolve(this,token);
                resolvedAt=System.nanoTime();
            }
            return resolved;
        }
        String sktId="",sktRef=Skt.BASE+"/",sktCookie="";
        boolean skt(){return Skt.NAME.equals(provider)&&sktId.matches("[0-9]{1,10}");}
        boolean webshare(){return Webshare.NAME.equals(provider)&&Webshare.id(url);}
        String bitrate(){return bitrate(seconds);}
        String bitrate(long seconds){
            if(bytes<=0||seconds<=0)return "";
            return String.format(Locale.ROOT,"%.1f Mb/s",bytes*8.0/seconds/1000000.0);
        }
    }
}
