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
    private final boolean ws,skt;
    private final String sktRef,sktCookie;
    final String bitrate;
    interface Connector { HttpsURLConnection open(URL url)throws IOException; }
    private final Connector connector;
    private String session;
    private volatile boolean closed;
    private HttpsURLConnection conn;
    private InputStream input;
    private long position=-1;
    private volatile long size;
    private byte[] sample;
    volatile String failure;
    Reader(Fast.Video file,String token)throws Fast.Problem{
        this(file,token,url->(HttpsURLConnection)url.openConnection());
    }
    Reader(Fast.Video file,String token,Connector connector)throws Fast.Problem{
        this.connector=connector;
        this.bitrate=file.bitrate();
        ws=Webshare.NAME.equals(file.provider);
        skt=file.skt();sktRef=file.sktRef;sktCookie=file.sktCookie;
        if(skt){
            try{if(token!=null||!Skt.host(new URI(file.url)))throw new IOException();}
            catch(Exception e){throw new Fast.Problem("Neplatná adresa SKTorrent Online.");}
        }else if(ws){
            try{if(token!=null||!Webshare.host(new URI(file.url)))throw new IOException();}
            catch(Exception e){throw new Fast.Problem("Neplatná adresa Webshare.");}
        }else if(!(DEMO.equals(file.url)&&token==null)&&!(Fast.allowed(file.url)&&Fast.validSession(token)))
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
        throw new Fast.Problem("P10 · Server poslal neplatný rozsah videa.");
    }
    private void connect(long at)throws Exception{
        disconnect();
        URI target=new URI(url);
        for(int hops=0;hops<4;hops++){
            if(closed)throw new IOException();
            if(skt?!Skt.host(target):ws?!Webshare.host(target):session!=null?!Fast.dataHost(target):!DEMO.equals(target.toString()))
                throw new Fast.Problem("P11 · Presmerovanie mimo povoleného servera. Prehrávanie zastavené.");
            conn=connector.open(target.toURL());
            conn.setInstanceFollowRedirects(false);conn.setUseCaches(false);
            conn.setConnectTimeout(8000);conn.setReadTimeout(12000);
            conn.setRequestProperty("Accept-Encoding","identity");
            conn.setRequestProperty("Range","bytes="+at+"-");
            if(skt)Skt.headers(conn,sktRef,sktCookie);
            if(session!=null)conn.setRequestProperty("Cookie","FASTSHARE="+session);
            requests++;int code=conn.getResponseCode();lastStatus=code;
            if(code>=300&&code<400){
                String loc=conn.getHeaderField("Location");disconnect();
                if(loc==null)throw new Fast.Problem("P12 · Chýba cieľ presmerovania.");
                target=target.resolve(loc);continue;
            }
            if(code!=200&&code!=206)throw new Fast.Problem("P13 · Video · HTTP "+code+". Skontroluj účet a dostupnosť videa.");
            String type=conn.getContentType();
            if(type!=null&&type.toLowerCase(Locale.ROOT).matches("(text/.*|application/(json|xml).*|.*html.*)"))
                throw new Fast.Problem("P14 · Server neposlal video. Skontroluj prihlásenie a kredit.");
            if(code==206)size=checkRange(conn.getHeaderField("Content-Range"),at);
            else{
                long len=conn.getContentLengthLong();
                if(len>0)size=len;
                if(at>2097152)throw new Fast.Problem("P15 · Server nepodporuje posun vo videu.");
            }
            input=new BufferedInputStream(conn.getInputStream(),131072);
            if(code==200)for(long remaining=at;remaining>0;){
                long n=input.skip(remaining);
                if(n<=0)throw new IOException();remaining-=n;
            }
            position=at;oldest=at;
            return;
        }
        throw new Fast.Problem("P16 · Príliš veľa presmerovaní.");
    }
    // Playback buffering is handled by Media3. These bytes allow a parser
    // or the Android fallback to look backwards without another HTTP request.
    private final byte[] history=new byte[1024*1024],prefix=new byte[128*1024];
    private long oldest;
    private int prefixLength;
    private volatile long received;
    private volatile int requests;
    private volatile int lastStatus;
    private volatile long elapsed;
    private volatile long activeSince;
    String stats(){
        long start=activeSince;
        long ns=elapsed+(start==0?0:Math.max(0,System.nanoTime()-start));
        String rate=ns<200000000L?"–":String.format(Locale.ROOT,"%.1f Mb/s",received*8000.0/ns);
        return "Príjem "+rate+"   ·   HTTP "+(lastStatus==0?"–":lastStatus)+"   ·   požiadavky "+requests;
    }
    private void save(byte[] buf,int off,int n){
        if(position<=prefixLength&&position<prefix.length){
            int end=(int)Math.min(prefix.length,position+n);
            System.arraycopy(buf,off,prefix,(int)position,end-(int)position);
            prefixLength=Math.max(prefixLength,end);
        }
        int index=(int)(position%history.length);
        int part=Math.min(n,history.length-index);
        System.arraycopy(buf,off,history,index,part);
        if(n>part)System.arraycopy(buf,off+part,history,0,n-part);
        position+=n;received+=n;
        oldest=Math.max(oldest,position-history.length);
    }
    private int fetch(byte[] buf,int off,int len)throws IOException{
        int n=input.read(buf,off,len);
        if(n>0)save(buf,off,n);
        return n;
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
        if(at<prefixLength){
            int n=Math.min(len,prefixLength-(int)at);
            System.arraycopy(prefix,(int)at,buffer,offset,n);return n;
        }
        if(at>=oldest&&at<position){
            int index=(int)(at%history.length);
            int n=(int)Math.min(position-at,Math.min(len,history.length-index));
            System.arraycopy(history,index,buffer,offset,n);return n;
        }
        activeSince=System.nanoTime();
        try{
            if(input!=null&&at>position&&at-position<=128*1024){
                while(at>position&&!closed){
                    int n=fetch(gap,0,(int)Math.min(gap.length,at-position));
                    if(n<=0)break;
                }
            }
            if(closed)throw new IOException();
            if(input==null||position!=at)connect(at);
            int count=Math.min(len,65536);
            if(size>=0)count=(int)Math.min(count,Math.max(0,size-at));
            if(count==0)return -1;
            int n;
            try{n=fetch(buffer,offset,count);}
            catch(EOFException|SocketTimeoutException|SocketException e){
                if(closed||Thread.currentThread().isInterrupted()||position<=0)throw e;
                n=-1;
                if(size<0)throw e;
            }
            if(n<0 && position<size && !closed && !Thread.currentThread().isInterrupted()){
                connect(at);
                n=fetch(buffer,offset,count);
                if(n<0)throw new Fast.Problem("P06 · Prenos sa predčasne ukončil.");
            }
            failure=null;return n;
        }catch(Exception e){
            failure=e instanceof Fast.Problem?Fast.message(e):"P07 · "+Fast.message(e);
            disconnect();throw new IOException("FSD11");
        }finally{
            elapsed+=System.nanoTime()-activeSince;activeSince=0;
        }
    }
    private final byte[] gap=new byte[16384];
    // Load the first byte through the cache to establish the actual file size
    // before ExoPlayer creates the seek map, even if the listing was inaccurate.
    synchronized long prepare(long at)throws IOException{
        if(closed)throw new IOException();
        if(sample==null&&input==null&&at==0&&prefixLength==0){
            if(read(0,new byte[1],0,1)<0){
                failure="P08 · Prázdne video.";throw new IOException("FSD11");
            }
        }
        if(size>=0&&at>size){failure="P09 · Posun mimo videa.";throw new IOException("FSD11");}
        return size<0?-1:size-at;
    }
    void cancel(){closed=true;}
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
