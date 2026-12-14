package sk.fsd.v11;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;

/** One TV sign-in attempt. The phone interface never handles the account. */
final class WebLogin {
    static final String ORIGIN="https://fastshare.cloud";
    static final URI PAGE=URI.create(ORIGIN+"/login"), FORM=URI.create(Fast.LOGIN);
    interface Connector { HttpsURLConnection open(URL url) throws IOException; }
    private final Connector connector;
    private final AtomicBoolean cancelled;
    private final CookieManager cookies=new CookieManager(null,CookiePolicy.ACCEPT_ORIGINAL_SERVER);
    private String trace="";

    WebLogin(Connector connector,AtomicBoolean cancelled){
        this.connector=connector;this.cancelled=cancelled;
    }
    static String signIn(String user,String password,AtomicBoolean cancelled)throws Exception{
        return new WebLogin(url->(HttpsURLConnection)url.openConnection(),cancelled).run(user,password);
    }
    private Fast.Problem error(String code,String text){
        return new Fast.Problem(code+" · "+trace+" · "+text);
    }
    private String header(URI uri)throws IOException{
        List<String> values=cookies.get(uri,Collections.emptyMap()).get("Cookie");
        if(values==null)return "";
        StringBuilder s=new StringBuilder();
        for(String v:values){
            if(v==null||v.isEmpty())continue;
            if(v.indexOf('\r')>=0||v.indexOf('\n')>=0||v.length()+s.length()>16384)
                throw error("W18","Neplatná odpoveď webu.");
            if(s.length()>0)s.append("; ");
            s.append(v);
        }
        return s.toString();
    }
    private void checkActive()throws InterruptedIOException{
        if(cancelled.get())throw new InterruptedIOException();
    }
    private HttpsURLConnection open(URI uri,boolean post)throws Exception{
        checkActive();
        HttpsURLConnection c=connector.open(uri.toURL());
        try{
            if(!uri.toASCIIString().equals(c.getURL().toExternalForm())||(post&&!FORM.equals(uri)))
                throw error("W00","Neplatná adresa formulára.");
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(8000);c.setReadTimeout(12000);
            c.setUseCaches(false);c.setRequestProperty("Cache-Control","no-store");
            c.setRequestMethod(post?"POST":"GET");
            String cookie=header(uri);
            if(!cookie.isEmpty())c.setRequestProperty("Cookie",cookie);
            if(post){
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/x-www-form-urlencoded");
                c.setRequestProperty("Referer",PAGE.toString());
                c.setRequestProperty("Origin",ORIGIN);
            }
            return c;
        }catch(Exception e){c.disconnect();throw e;}
    }
    private void send(HttpsURLConnection c,String user,String password)throws Exception{
        byte[] body=Fast.encode(user,password);
        try{
            c.setFixedLengthStreamingMode(body.length);
            checkActive();
            try(OutputStream out=c.getOutputStream()){checkActive();out.write(body);}
        }finally{Arrays.fill(body,(byte)0);}
    }
    private void start()throws Exception{
        HttpsURLConnection c=open(PAGE,false);
        try{
            int status=c.getResponseCode();
            trace="HTTP "+status;
            if(status==429)throw error("W29","Skús to až neskôr.");
            if(status!=200)throw error("W10","Web sa neotvoril. Heslo sa neodoslalo.");
            cookies.put(PAGE,c.getHeaderFields());
            trace=header(FORM).contains("PHPSESSID=")?"S1":"S0";
        }finally{c.disconnect();}
    }
    // Only visit known account pages. Never copy a query, fragment, password
    // or the POST method to a redirect. Do not follow links to a second site.
    private URI landing(URI base,String location)throws Fast.Problem{
        if(location==null||location.isEmpty()||location.length()>2048)
            throw error("W11","Chýba platný cieľ presmerovania.");
        URI dest;
        try{dest=base.resolve(new URI(location));}
        catch(IllegalArgumentException|URISyntaxException ex){throw error("W11","Neplatné presmerovanie.");}
        if(!"https".equalsIgnoreCase(dest.getScheme())||!"fastshare.cloud".equalsIgnoreCase(dest.getRawAuthority())){
            if("fastshare.cz".equalsIgnoreCase(dest.getRawAuthority()))
                throw error("W16","Presmerovanie na českú doménu zastavené.");
            throw error("W14","Presmerovanie mimo webu zastavené.");
        }
        String path=dest.getRawPath();
        if(path==null||path.isEmpty())path="/";
        if(!path.matches("/(?:(?:login|account|ucet|konto|profil|user|home|index)(?:\\.php)?/?)?"))
            throw error("W17","Neznáma cieľová stránka.");
        return URI.create(ORIGIN+path);
    }
    String run(String user,String password)throws Exception{
        try{
            start();
            Set<URI> visited=new HashSet<>();
            URI uri=FORM;
            for(int step=0;step<=3;step++){
                boolean post=step==0;
                HttpsURLConnection c=open(uri,post);
                try{
                    if(post)send(c,user,password);
                    int status=c.getResponseCode();
                    trace+=(post?" · HTTP ":"→")+status;
                    Map<String,List<String>> fields=c.getHeaderFields();
                    String token=Fast.webSession(status,fields);
                    if(token!=null)return token;
                    if(status==200){
                        if(uri.getPath().matches("/login(?:\\.php)?/?"))
                            throw error("W12","Návrat na prihlásenie bez relácie pre video.");
                        throw error("W13","Web neposkytol reláciu pre video.");
                    }
                    // webSession has rejected every status except 200/302/303.
                    cookies.put(uri,fields);
                    uri=landing(uri,c.getHeaderField("Location"));
                    if(!visited.add(uri)||step==3)throw error("W15","Príliš veľa presmerovaní.");
                }finally{c.disconnect();}
            }
            throw error("W15","Príliš veľa presmerovaní.");
        }finally{cookies.getCookieStore().removeAll();}
    }
}
