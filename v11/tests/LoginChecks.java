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
        Mock(String url)throws Exception{super(new URL(url));}
        public void connect(){throw new AssertionError();}
        public void disconnect(){closed=true;}
        public boolean usingProxy(){return false;}
        public Certificate[] getLocalCertificates(){return null;}
        public Certificate[] getServerCertificates(){return null;}
        public String getCipherSuite(){return "TEST";}
        public OutputStream getOutputStream(){calls++;return body;}
        public int getResponseCode(){return 302;}
        public Map<String,List<String>> getHeaderFields(){return headers(ACCEPTED);}
    }
    static Map<String,List<String>> headers(String... values){
        Map<String,List<String>> m=new LinkedHashMap<>();
        m.put(null,Collections.singletonList("HTTP/1.1 302 Found"));
        m.put("Location",Collections.singletonList("https://example.invalid/"));
        m.put("set-cookie",Arrays.asList(values));
        return m;
    }
    static void denied(int code,String expected,String... values)throws Exception{
        try{Fast.webSession(code,headers(values));throw new AssertionError("Unexpected session");}
        catch(Fast.Problem e){check(e.display.startsWith(expected)&&!e.display.contains(FAKE));}
    }
    static void run()throws Exception{
        Mock form=new Mock("https://fastshare.cloud/sql.php");
        check(FAKE.equals(Fast.submit(form,"a+b@example.invalid","t&= ?č")));
        check(form.closed&&form.calls==1&&form.getURL().getQuery()==null);
        check(form.body.toString("UTF-8").equals("login=a%2Bb%40example.invalid&heslo=t%26%3D+%3F%C4%8D"));
        check(!form.getInstanceFollowRedirects()&&!form.getUseCaches()&&"POST".equals(form.getRequestMethod()));
        check(form.getRequestProperty("Content-Type").equals("application/x-www-form-urlencoded"));
        Mock other=new Mock("https://example.invalid/sql.php");
        try{Fast.submit(other,"test","test");throw new AssertionError();}
        catch(Fast.Problem e){check(other.calls==0);}
        for(int code:new int[]{200,302,303})
            check(FAKE.equals(Fast.webSession(code,headers("PHPSESSID=temporary; Path=/",ACCEPTED))));
        denied(400,"W01",ACCEPTED);
        denied(429,"W29",ACCEPTED);
        denied(307,"W01",ACCEPTED);
        denied(200,"W02","PHPSESSID="+FAKE);
        denied(302,"W02");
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
