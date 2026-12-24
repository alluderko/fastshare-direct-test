package sk.fsd.v11;
import java.io.*;
import java.util.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.security.cert.Certificate;
import static sk.fsd.v11.Checks.check;

final class StreamChecks {
    static final String URL_TEXT="https://data1.fastshare.cloud/download.php?id=42";
    static final byte[] video=new byte[4*1024*1024+53];
    static final String SESSION="test_playback_session";
    static class Origin implements Reader.Connector {
        String expectedUrl=URL_TEXT,cookie="FASTSHARE="+SESSION;
        int calls,closed,limit=Integer.MAX_VALUE,status=206;
        boolean html;
        public HttpsURLConnection open(URL url){
            check(expectedUrl.equals(url.toString()));
            calls++;
            return new HttpsURLConnection(url){
                boolean done;
                public void connect(){throw new AssertionError();}
                public void disconnect(){check(!done);done=true;closed++;}
                public boolean usingProxy(){return false;}
                public Certificate[] getLocalCertificates(){return null;}
                public Certificate[] getServerCertificates(){return null;}
                public String getCipherSuite(){return "TEST";}
                private int start(){String s=getRequestProperty("Range");return Integer.parseInt(s.substring(6,s.length()-1));}
                public int getResponseCode(){
                    check(!getInstanceFollowRedirects()&&!getUseCaches());
                    check(Objects.equals(getRequestProperty("Cookie"),cookie));return status;
                }
                public String getHeaderField(String k){
                    if(k.equals("Location"))return "https://other.invalid/"+SESSION;
                    if(k.equals("Content-Range"))return "bytes "+start()+"-"+(video.length-1)+"/"+video.length;
                    return null;
                }
                public long getContentLengthLong(){return video.length;}
                public String getContentType(){return html?"text/html":"video/mp4";}
                public InputStream getInputStream(){
                    int at=status==200?0:start();
                    return new ByteArrayInputStream(video,at,Math.min(video.length-at,limit));
                }
            };
        }
        Reader reader()throws Exception{
            return new Reader(new Fast.Video("test",URL_TEXT,1,1),SESSION,this);
        }
    }
    static void exact(Reader r,int pos,int count)throws Exception{
        byte[] b=new byte[4100];
        while(count>0){
            int n=r.read(pos,b,2,Math.min(count,b.length-4));
            check(n>0&&n<=count);
            for(int j=0;j<n;j++)if(b[j+2]!=video[pos+j])throw new AssertionError("Wrong byte "+(pos+j));
            count-=n;pos+=n;
        }
    }
    static void error(Origin o,String prefix,int at)throws Exception{
        try(Reader r=o.reader()){
            try{r.prepare(0);exact(r,at,1);throw new AssertionError();}
            catch(IOException e){check(r.failure.startsWith(prefix)&&!r.failure.contains(SESSION)&&!r.failure.contains("http"));check(o.calls==1);}
        }
    }
    static void run()throws Exception{
        new Random(11).nextBytes(video);
        Origin o=new Origin();
        try(Reader r=o.reader()){
            check(r.prepare(0)==video.length);
            for(int i=0;i<100;i++){
                int pos=i*24576;
                exact(r,pos,24000);exact(r,pos+3000,3500);
            }
            check(o.calls==1);
            System.out.println("200 overlapping segments with small gaps: "+o.calls+" HTTP request");
            exact(r,0,32768);check(o.calls==1);
            exact(r,video.length-2048,2048);check(o.calls==2);
            check(r.read(video.length,new byte[1],0,1)==-1);
            exact(r,204800,56000);check(o.calls==3);
            r.cancel();
            try{r.read(0,new byte[1],0,1);throw new AssertionError();}catch(IOException ok){}
        }
        check(o.calls==o.closed);
        o=new Origin();o.limit=220001;
        try(Reader r=o.reader()){
            check(r.prepare(0)==video.length);exact(r,0,video.length);
            check(o.calls==20);
        }
        check(o.closed==o.calls);
        o=new Origin();o.status=302;error(o,"P11",0);
        o=new Origin();o.status=403;error(o,"P13",0);
        o=new Origin();o.html=true;error(o,"P14",0);
        o=new Origin();o.status=200;
        try(Reader r=o.reader()){
            check(r.prepare(0)==video.length);exact(r,0,140000);exact(r,450000,15000);
            try{exact(r,3300000,1024);throw new AssertionError();}
            catch(IOException e){check(r.failure.startsWith("P15"));}
        }
        check(new Fast.Video("","",3092678195L,5269).bitrate().equals("4.7 Mb/s"));
        System.out.println("Read cache, range, interrupted transfer, close and privacy checks OK");
    }
}
