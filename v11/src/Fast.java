package sk.fsd.v11;
import java.io.*;
import java.util.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

final class Fast {
    static final String LOGIN="https://fastshare.cz/api/api_kodi.php?process=login";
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
    static String parseSession(String text)throws Exception{
        JSONObject obj=new JSONObject(text);
        JSONObject user=obj.optJSONObject("user");
        String hash=user==null?null:user.optString("hash","");
        if(!validSession(hash))throw new Problem("FastShare nevydal reláciu. Over účet. Server nemusí podporovať prihlásenie cez POST.");
        return hash;
    }
    static byte[] encode(String user,String pass)throws Exception{
        return ("login="+URLEncoder.encode(user,"UTF-8")+"&password="+URLEncoder.encode(pass,"UTF-8")).getBytes("UTF-8");
    }
    static String login(String user,String pass)throws Exception{
        HttpsURLConnection c=(HttpsURLConnection)new URL(LOGIN).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(10000);
        c.setRequestMethod("POST");c.setDoOutput(true);c.setUseCaches(false);
        c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
        c.setRequestProperty("Accept","application/json");
        c.setRequestProperty("Cache-Control","no-store");
        byte[] body=encode(user,pass);
        try{
            c.setFixedLengthStreamingMode(body.length);
            try(OutputStream out=c.getOutputStream()){out.write(body);}
            int code=c.getResponseCode();
            if(code!=200)throw new Problem("Prihlásenie cez POST · HTTP "+code+". Údaje sa neuložili.");
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){
                byte[] buf=new byte[2048];int n;
                while((n=in.read(buf))!=-1){
                    if(data.size()+n>65536)throw new Problem("Neočakávaná odpoveď FastShare.");
                    data.write(buf,0,n);
                }
            }
            return parseSession(data.toString("UTF-8"));
        }finally{Arrays.fill(body,(byte)0);c.disconnect();}
    }
    static boolean dataHost(URI u){
        String host=u.getHost();
        return "https".equals(u.getScheme())&&u.getRawUserInfo()==null&&u.getPort()==-1&&u.getFragment()==null&&
            host!=null&&host.matches("data[0-9]{0,3}\\.fastshare\\.(cloud|cz)");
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
