package sk.fsd.v11;
import java.net.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.security.cert.Certificate;
import static sk.fsd.v11.Checks.check;

// Local, in-memory transport. No request can leave the test process.
final class LoginChecks {
    private static final String FAKE="test_session_123456";
    private static final String ACCEPTED="FASTSHARE="+FAKE+"; Domain=.fastshare.cloud; Path=/; Secure; HttpOnly; SameSite=Lax";
    private static final class Mock extends HttpsURLConnection {
        final ByteArrayOutputStream body=new ByteArrayOutputStream();
        int calls=0;
        boolean closed;
        final int status;
        final String location;
        final String[] cookies;
        Mock(String url,int status,String location,String... cookies)throws Exception{
            super(new URL(url));this.status=status;this.location=location;this.cookies=cookies;
        }
        public String getHeaderField(String key){return "Location".equalsIgnoreCase(key)?location:null;}
        public void connect(){throw new AssertionError();}
        public void disconnect(){closed=true;}
        public boolean usingProxy(){return false;}
        public Certificate[] getLocalCertificates(){return null;}
        public Certificate[] getServerCertificates(){return null;}
        public String getCipherSuite(){return "TEST";}
        public OutputStream getOutputStream(){calls++;return body;}
        public int getResponseCode(){return status;}
        public Map<String,List<String>> getHeaderFields(){return headers(cookies);}
    }
    static Map<String,List<String>> headers(String... values){
        Map<String,List<String>> m=new LinkedHashMap<>();
        m.put(null,Collections.singletonList("HTTP/1.1 302 Found"));
        m.put("set-cookie",Arrays.asList(values));
        return m;
    }
    static void denied(int code,String expected,String... values)throws Exception{
        try{Fast.webSession(code,headers(values));throw new AssertionError("Unexpected session");}
        catch(Fast.Problem e){check(e.display.startsWith(expected)&&!e.display.contains(FAKE));}
    }
    static final String HOME="https://fastshare.cloud/",PAGE=HOME+"login";
    static Mock initial()throws Exception{
        return new Mock(PAGE,200,null,"PHPSESSID=example; Path=/; Domain=fastshare.cloud; HttpOnly","other=private; Path=/unrelated");
    }
    static Mock redirect(String path)throws Exception{
        return new Mock(Fast.LOGIN,302,path,"PHPSESSID=renewed; Path=/; Domain=fastshare.cloud");
    }
    static String attempt(Mock... steps)throws Exception{
        Deque<Mock> q=new ArrayDeque<>(Arrays.asList(steps));
        WebLogin flow=new WebLogin(url->{
            check(!q.isEmpty());
            Mock m=q.removeFirst();
            check(m.getURL().toString().equals(url.toString()));
            return m;
        },new java.util.concurrent.atomic.AtomicBoolean());
        try{return flow.run("a+b@example.invalid","t&= ?č");}
        finally{
            check(q.isEmpty());
            for(int i=0;i<steps.length;i++){
                Mock m=steps[i];
                check(m.closed&&!m.getInstanceFollowRedirects()&&!m.getUseCaches());
                check(m.getURL().getQuery()==null&&m.getURL().getRef()==null);
                check(i==1?m.calls==1&&m.getRequestMethod().equals("POST"):
                      m.calls==0&&m.body.size()==0&&m.getRequestMethod().equals("GET"));
                if(i==0)check(m.getRequestProperty("Cookie")==null);
            }
        }
    }
    static void failed(String code,Mock... steps)throws Exception{
        try{attempt(steps);throw new AssertionError();}
        catch(Fast.Problem e){
            check(e.display.startsWith(code)&&!e.display.contains(FAKE)&&!e.display.contains("example")&&
                  !e.display.contains("renewed")&&!e.display.contains("t&=")&&!e.display.contains("http:"));
        }
    }
    static void run()throws Exception{
        Mock form=redirect("/"),home=new Mock(HOME,200,null,ACCEPTED);
        check(FAKE.equals(attempt(initial(),form,home)));
        check(form.getRequestProperty("Cookie").equals("PHPSESSID=example"));
        check(home.getRequestProperty("Cookie").equals("PHPSESSID=renewed"));
        check(form.body.toString("UTF-8").equals("login=a%2Bb%40example.invalid&heslo=t%26%3D+%3F%C4%8D"));
        check(form.getRequestProperty("Content-Type").equals("application/x-www-form-urlencoded"));
        check(FAKE.equals(attempt(initial(),new Mock(Fast.LOGIN,302,"/",ACCEPTED))));
        check(FAKE.equals(attempt(initial(),new Mock(Fast.LOGIN,303,HOME+"?unused="+FAKE),new Mock(HOME,302,"login"),new Mock(PAGE,200,null,ACCEPTED))));
        failed("W10",new Mock(PAGE,503,null));
        failed("W29",new Mock(PAGE,429,null));
        failed("W01",initial(),new Mock(Fast.LOGIN,307,HOME));
        failed("W01",initial(),new Mock(Fast.LOGIN,308,HOME));
        failed("W11",initial(),redirect(null));
        failed("W12 · S1 · HTTP 302→200",initial(),redirect("/login?u="+FAKE),new Mock(PAGE,200,null));
        failed("W13 · S0",new Mock(PAGE,200,null,ACCEPTED),new Mock(Fast.LOGIN,200,null));
        failed("W13 · S1",initial(),redirect(HOME),new Mock(HOME,200,null,"PHPSESSID=renewed; Path=/"));
        for(String target:new String[]{"http://fastshare.cloud/","https://fastshare.cloud:8443/","//example.invalid/","https://example.invalid@fastshare.cloud/","https://fastshare.cloud.example.org/"})
            failed("W14",initial(),redirect(target));
        failed("W15",initial(),redirect("/"),new Mock(HOME,302,"/"));
        failed("W15",initial(),redirect("/"),new Mock(HOME,302,"/login"),new Mock(PAGE,302,"/account"),new Mock(HOME+"account",302,"/index.php"));
        failed("W16",initial(),redirect("https://fastshare.cz/login"));
        failed("W17",initial(),redirect("/sql.php"));
        failed("W17",initial(),redirect("/download.php?id=8"));
        java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean();
        Mock first=initial();
        try{
            new WebLogin(url->{check(url.toString().equals(PAGE));stop.set(true);return first;},stop).run("test","test");
            throw new AssertionError();
        }catch(InterruptedIOException e){check(first.closed&&first.calls==0);}
        Mock other=new Mock("https://example.invalid/sql.php",200,null);
        try{new WebLogin(url->other,new java.util.concurrent.atomic.AtomicBoolean()).run("test","test");throw new AssertionError();}
        catch(Fast.Problem e){check(other.calls==0&&other.closed);}
        for(int code:new int[]{200,302,303})
            check(FAKE.equals(Fast.webSession(code,headers("PHPSESSID=temporary; Path=/",ACCEPTED))));
        check(Fast.webSession(200,headers("PHPSESSID="+FAKE))==null);
        check(Fast.webSession(302,headers())==null);
        denied(400,"W01",ACCEPTED);
        denied(429,"W29",ACCEPTED);
        denied(307,"W01",ACCEPTED);
        denied(303,"W03",ACCEPTED+"; Max-Age=0");
        denied(302,"W03",ACCEPTED.replace(FAKE,"x"));
        denied(302,"W04",ACCEPTED.replace(".fastshare.cloud",".example.org"));
        denied(302,"W04",ACCEPTED.replace("Path=/","Path=/login"));
        denied(302,"W04","FASTSHARE="+FAKE+"; Path=/");
        denied(302,"W05",ACCEPTED,ACCEPTED.replace(FAKE,FAKE+"2"));
        check(!Fast.allowed("https://data1.fastshare.cz/download.php?id=1234"));
        System.out.println("Web sign-in checks OK (offline)");
    }
}
