package sk.fsd.v11;
import java.io.*;
import java.net.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import java.util.regex.*;

// Reuse a single sequential connection between MediaDataSource reads.
// Only a seek (or the end of a partial response) opens another request.
final class Reader implements Closeable {
    static final String DEMO="https://developer.mozilla.org/shared-assets/videos/flower.mp4";
    private final String url;
    private String session;
    private volatile boolean closed;
    private HttpsURLConnection conn;
    private InputStream input;
    private long position=-1;
    private volatile long size;
    private byte[] sample;
    volatile String failure;
    Reader(Fast.Video file,String token)throws Fast.Problem{
        if(!(DEMO.equals(file.url)&&token==null)&&!(Fast.allowed(file.url)&&Fast.validSession(token)))
            throw new Fast.Problem("Neplatná adresa alebo relácia.");
        url=file.url;session=token;
        size=file.bytes>0?file.bytes:-1;
    }
    long length(){return size;}
    void bufferDemo()throws IOException{
        if(!DEMO.equals(url)||session!=null)throw new IOException();
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        try{
            byte[] buf=new byte[32768];int n;
            while((n=read(data.size(),buf,0,buf.length))>0){
                if(data.size()+n>2097152)throw new Fast.Problem("Neočakávaná veľkosť ukážky.");
                data.write(buf,0,n);
            }
            if(data.size()==0)throw new IOException();
            sample=data.toByteArray();size=sample.length;
        }finally{disconnect();}
    }
    static long checkRange(String s,long start)throws Fast.Problem{
        Matcher m=Pattern.compile("bytes ([0-9]{1,18})-([0-9]{1,18})/([0-9]{1,18})").matcher(s==null?"":s);
        if(m.matches()&&Long.parseLong(m.group(1))==start){
            long end=Long.parseLong(m.group(2)), total=Long.parseLong(m.group(3));
            if(end>=start && end<total)return total;
        }
        throw new Fast.Problem("Server poslal neplatný rozsah videa.");
    }
    private void connect(long at)throws Exception{
        disconnect();
        URI target=new URI(url);
        for(int hops=0;hops<4;hops++){
            if(closed)throw new IOException();
            if(session!=null?!Fast.dataHost(target):!DEMO.equals(target.toString()))
                throw new Fast.Problem("Presmerovanie mimo povoleného servera. Prehrávanie zastavené.");
            conn=(HttpsURLConnection)target.toURL().openConnection();
            conn.setInstanceFollowRedirects(false);conn.setUseCaches(false);
            conn.setConnectTimeout(8000);conn.setReadTimeout(12000);
            conn.setRequestProperty("Accept-Encoding","identity");
            conn.setRequestProperty("Range","bytes="+at+"-");
            if(session!=null)conn.setRequestProperty("Cookie","FASTSHARE="+session);
            int code=conn.getResponseCode();
            if(code>=300&&code<400){
                String loc=conn.getHeaderField("Location");disconnect();
                if(loc==null)throw new Fast.Problem("Chýba cieľ presmerovania.");
                target=target.resolve(loc);continue;
            }
            if(code!=200&&code!=206)throw new Fast.Problem("Video · HTTP "+code+". Skontroluj účet a dostupnosť videa.");
            String type=conn.getContentType();
            if(type!=null&&type.toLowerCase(Locale.ROOT).matches("(text/.*|application/(json|xml).*|.*html.*)"))
                throw new Fast.Problem("Server neposlal video. Skontroluj prihlásenie a kredit.");
            if(code==206)size=checkRange(conn.getHeaderField("Content-Range"),at);
            else{
                long len=conn.getContentLengthLong();
                if(len>0)size=len;
                if(at>2097152)throw new Fast.Problem("Server nepodporuje posun vo videu.");
            }
            input=new BufferedInputStream(conn.getInputStream(),131072);
            if(code==200)for(long remaining=at;remaining>0;){
                long n=input.skip(remaining);
                if(n<=0)throw new IOException();remaining-=n;
            }
            position=at;
            return;
        }
        throw new Fast.Problem("Príliš veľa presmerovaní.");
    }
    synchronized int read(long at,byte[] buffer,int offset,int len)throws IOException{
        if(closed||at<0)throw new IOException();
        if(len==0)return 0;
        if(size>=0&&at>=size)return -1;
        if(sample!=null){
            int n=(int)Math.min(size-at,len);
            System.arraycopy(sample,(int)at,buffer,offset,n);
            return n;
        }
        try{
            if(input==null||position!=at)connect(at);
            int n=input.read(buffer,offset,len);
            if(n<0 && position<size){
                connect(position);n=input.read(buffer,offset,len);
                if(n<0)throw new IOException();
            }
            if(n>0)position+=n;
            return n;
        }catch(Exception e){
            failure=Fast.message(e);disconnect();throw new IOException("FSD11");
        }
    }
    private void disconnect(){
        if(input!=null)try{input.close();}catch(IOException ignored){}
        if(conn!=null)conn.disconnect();
        conn=null;input=null;position=-1;
    }
    public void close(){
        closed=true;
        synchronized(this){session=null;disconnect();}
    }
}
