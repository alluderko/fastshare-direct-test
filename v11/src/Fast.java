package sk.fsd.v11;
import java.io.*;
import java.util.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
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
    static String login(String user,String pass)throws Exception{
        // Only submit on explicit confirmation in the TV dialog. The mobile UI
        // has no credential fields, no access to this method and no session API.
        return submit((HttpsURLConnection)new URL(LOGIN).openConnection(),user,pass);
    }
    static String submit(HttpsURLConnection c,String user,String pass)throws Exception{
        if(!LOGIN.equals(c.getURL().toExternalForm()))throw new Problem("W00 · Neplatná adresa formulára.");
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(8000);c.setReadTimeout(12000);
        c.setRequestMethod("POST");c.setDoOutput(true);c.setUseCaches(false);
        c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
        c.setRequestProperty("Referer","https://fastshare.cloud/login");
        c.setRequestProperty("Origin","https://fastshare.cloud");
        c.setRequestProperty("Cache-Control","no-store");
        byte[] body=encode(user,pass);
        try{
            c.setFixedLengthStreamingMode(body.length);
            try(OutputStream out=c.getOutputStream()){out.write(body);}
            int status=c.getResponseCode();
            return webSession(status,c.getHeaderFields());
        }finally{Arrays.fill(body,(byte)0);c.disconnect();}
    }
    // Process only the response to our own first-party POST, never browser
    // storage. A redirect, session ID or HTTP 200 alone isn't authentication.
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
        throw new Problem("W02 · HTTP "+status+". FastShare nevrátil reláciu pre prehrávanie.");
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
    static final class Video {
        final String title,url; final long bytes;
        Video(String title,String url,long bytes){this.title=title;this.url=url;this.bytes=bytes;}
    }
}
