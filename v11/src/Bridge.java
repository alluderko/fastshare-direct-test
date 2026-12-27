package sk.fsd.v11;
import java.io.*;
import java.util.*;
import java.net.*;
import java.util.concurrent.*;
import java.util.regex.*;

// Native playback is local to this TV. The player gets a short-lived URL for
// one file, never the upstream URL, account cookie or a generic proxy.
final class Bridge implements Closeable {
    interface Source { Reader open(Fast.Video file)throws Exception; }
    private static Bridge current;
    static synchronized void stop(){if(current!=null)current.close();current=null;}
    static synchronized Bridge obtain(Source source)throws IOException{
        if(current==null||current.closed)current=new Bridge(source);
        return current;
    }
    private static final long IDLE=TimeUnit.MINUTES.toNanos(20);
    private static final class Entry {
        final Fast.Video video;
        volatile long used=System.nanoTime();
        final Runnable played;
        private int pending;
        private long previous;
        // A player may request many short ranges for one playback. Count only
        // bytes actually written for this card, forgetting isolated old probes.
        synchronized boolean delivered(int bytes,long now){
            if(now-previous>TimeUnit.SECONDS.toNanos(30))pending=0;
            previous=now;
            pending+=bytes;
            if(pending<1048576)return false;
            pending=0;
            return true;
        }
        Entry(Fast.Video v,Runnable r){video=v;played=r;}
    }
    private final Map<String,Entry> files=new LinkedHashMap<>();
    private final ServerSocket server;
    private final String host;
    private final Source source;
    private final Semaphore slots=new Semaphore(4);
    private volatile boolean closed;
    private final Set<Socket> clients=Collections.newSetFromMap(new ConcurrentHashMap<Socket,Boolean>());
    Bridge(Source factory)throws IOException{
        source=factory;
        server=new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"));
        server.setSoTimeout(2000);host="127.0.0.1:"+server.getLocalPort();
        new Thread(this::listen,"FSD-card").start();
    }
    String add(Fast.Video file)throws IOException{return add(file,null);}
    synchronized String add(Fast.Video file,Runnable played)throws IOException{
        if(closed||(!Fast.allowed(file.url)&&!file.webshare()&&!file.skt())||file.bytes<=0||!Cards.VIDEO.matcher(file.title).matches())throw new IOException();
        String path="/"+Local.randomId(24)+file.title.substring(file.title.lastIndexOf('.')).toLowerCase(Locale.ROOT);
        if(files.size()>=144)files.remove(files.keySet().iterator().next());
        files.put(path,new Entry(file,played));return "http://"+host+path;
    }
    private synchronized void expire(){
        long now=System.nanoTime();
        Iterator<Entry> it=files.values().iterator();
        while(it.hasNext())if(now-it.next().used>IDLE)it.remove();
        if(files.isEmpty()&&clients.isEmpty())close();
    }
    private void listen(){
        try{
            while(!closed){
                Socket socket;
                try{socket=server.accept();}catch(SocketTimeoutException e){expire();continue;}
                if(!socket.getInetAddress().isLoopbackAddress()||!slots.tryAcquire()){socket.close();continue;}
                clients.add(socket);
                new Thread(()->{
                    try(Socket client=socket){if(!closed)serve(client);}
                    catch(Exception ignored){}finally{clients.remove(socket);slots.release();}
                },"FSD-card-read").start();
            }
        }catch(IOException ignored){}finally{close();}
    }
    private void respond(OutputStream out,int code,long n,String extra)throws IOException{
        String status=code==200?"OK":code==206?"Partial Content":code==416?"Range Not Satisfiable":code==502?"Bad Gateway":"Not Found";
        out.write(("HTTP/1.1 "+code+" "+status+"\r\nConnection: close\r\nCache-Control: no-store\r\n"+
            "Accept-Ranges: bytes\r\nContent-Length: "+n+"\r\nX-Content-Type-Options: nosniff\r\n"+extra+"\r\n").getBytes("US-ASCII"));
        out.flush();
    }
    private void serve(Socket client)throws Exception{
        client.setSoTimeout(3500);
        InputStream input=new BufferedInputStream(client.getInputStream());
        OutputStream out=client.getOutputStream();
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        int tail=0;
        while(tail!=0x0d0a0d0a){
            int b=input.read();if(b<0||data.size()>=16384||closed)return;
            data.write(b);tail=tail<<8|b;
        }
        String[] lines=data.toString("US-ASCII").split("\r\n"),req=lines[0].split(" ");
        Map<String,String> headers=new HashMap<>();
        for(int i=1;i<lines.length;i++){
            int sep=lines[i].indexOf(':');if(sep<1)return;
            String k=lines[i].substring(0,sep).trim().toLowerCase(Locale.ROOT);
            if(headers.put(k,lines[i].substring(sep+1).trim())!=null)return;
        }
        Entry e;
        synchronized(this){e=req.length==3?files.get(req[1]):null;}
        if(e==null||System.nanoTime()-e.used>IDLE||!host.equals(headers.get("host"))||
           !("HEAD".equals(req[0])||"GET".equals(req[0]))||headers.containsKey("origin")||headers.containsKey("transfer-encoding")){
            respond(out,404,0,"");return;
        }
        long size=e.video.bytes,at=0,end=size-1;
        String range=headers.get("range");
        if(range!=null){
            Matcher m=Pattern.compile("bytes=([0-9]{0,16})-([0-9]{0,16})",Pattern.CASE_INSENSITIVE).matcher(range);
            if(!m.matches()||m.group(1).isEmpty()&&m.group(2).isEmpty())at=size;
            else if(m.group(1).isEmpty())at=Math.max(0,size-Long.parseLong(m.group(2)));
            else{
                at=Long.parseLong(m.group(1));
                if(!m.group(2).isEmpty())end=Math.min(end,Long.parseLong(m.group(2)));
            }
            if(at>end){respond(out,416,0,"Content-Range: bytes */"+size+"\r\n");return;}
        }
        int code=range==null?200:206;
        String type=req[1].endsWith(".mkv")?"x-matroska":req[1].endsWith(".mp4")?"mp4":req[1].endsWith(".webm")?"webm":"";
        String extra="Content-Type: "+(type.isEmpty()?"application/octet-stream":"video/"+type)+"\r\n";
        if(range!=null)extra+="Content-Range: bytes "+at+"-"+end+"/"+size+"\r\n";
        if("HEAD".equals(req[0])){respond(out,code,end-at+1,extra);return;}
        boolean started=false;
        boolean marked=false;
        try(Reader reader=source.open(e.video)){
            byte[] buf=new byte[65536];
            while(!closed&&at<=end){
                int n=reader.read(at,buf,0,(int)Math.min(buf.length,end-at+1));
                if(n<=0||reader.length()!=size)throw new IOException();
                if(!started){respond(out,code,end-at+1,extra);started=true;}
                out.write(buf,0,n);at+=n;e.used=System.nanoTime();
                if(!marked&&e.played!=null&&e.delivered(n,e.used)){
                    marked=true;
                    try{e.played.run();}catch(RuntimeException ignored){}
                }
            }
            out.flush();
        }catch(Exception ex){if(!started)respond(out,502,0,"");}
    }
    @Override public synchronized void close(){
        closed=true;files.clear();
        try{server.close();}catch(IOException ignored){}
        for(Socket s:clients)try{s.close();}catch(IOException ignored){}
    }
}
