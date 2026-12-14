package sk.fsd.v11;

import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

final class Local implements Closeable, Runnable {
    interface Settings { void choose(Fast.Video v); boolean filter(); boolean save(boolean filter); String marker(); }
    private final ServerSocket server;
    private final Settings settings;
    private final Map<String,Fast.Video> choices=new HashMap<>();
    private final String origin,path;
    private final AtomicBoolean closed=new AtomicBoolean();
    final long deadline=System.nanoTime()+TimeUnit.MINUTES.toNanos(4);

    Local(InetAddress addr, Settings prefs) throws IOException {
        settings=prefs;
        path="/"+randomId(16);
        server=new ServerSocket(0,4,addr);
        server.setSoTimeout(900);
        origin="http://"+addr.getHostAddress()+":"+server.getLocalPort();
    }
    static String randomId(int bytes) {
        byte[] b=new byte[bytes]; new SecureRandom().nextBytes(b);
        StringBuilder out=new StringBuilder();
        for(byte v:b)out.append(String.format(Locale.US,"%02x",v&255));
        return out.toString();
    }
    String link(){return origin+path;}
    void start(){new Thread(this,"FSD11-test").start();}
    public void close(){closed.set(true);try{server.close();}catch(IOException ignored){}}
    private boolean active(){return !closed.get() && System.nanoTime()<deadline;}
    public void run(){
        try{
            while(active()){
                try(Socket client=server.accept()){
                    InetAddress ip=client.getInetAddress();
                    if(!ip.isSiteLocalAddress() && !ip.isLoopbackAddress())continue;
                    client.setSoTimeout(1800);
                    serve(client);
                }catch(Exception ignored){/* no local URLs or searches in logs */}
            }
        }finally{close();}
    }
    private void serve(Socket client)throws Exception {
        InputStream input=new BufferedInputStream(client.getInputStream());
        ByteArrayOutputStream head=new ByteArrayOutputStream();
        int tail=0;
        do{
            int b=input.read(); if(b<0 || head.size()>=8192 || !active())return;
            head.write(b);tail=(tail<<8)|b;
        }while(tail!=0x0d0a0d0a);
        String[] lines=head.toString("US-ASCII").split("\r\n");
        String[] req=lines[0].split(" ");
        Map<String,String> headers=new HashMap<>();
        for(int i=1;i<lines.length;i++){
            int sep=lines[i].indexOf(':');if(sep<=0)return;
            String key=lines[i].substring(0,sep).toLowerCase(Locale.ROOT);
            if(headers.put(key,lines[i].substring(sep+1).trim())!=null)return;
        }
        if(req.length!=3|| !origin.equals("http://"+headers.get("host"))||!path.equals(req[1])||
           headers.containsKey("transfer-encoding")){send(client,404,"Neplatný alebo neaktuálny QR kód.");return;}
        String msg="",results="",q="";
        if("POST".equals(req[0])){
            if(!origin.equals(headers.get("origin"))||!"application/x-www-form-urlencoded".equals(headers.get("content-type"))){
                send(client,403,"Otvorte QR kód v prehliadači.");return;
            }
            int len=Integer.parseInt(headers.get("content-length"));
            if(len<1||len>1024)return;
            byte[] body=new byte[len];new DataInputStream(input).readFully(body);
            Map<String,String> p=new HashMap<>();
            for(String part:new String(body,"UTF-8").split("&")){
                int sep=part.indexOf('='); if(sep>0)p.put(part.substring(0,sep),URLDecoder.decode(part.substring(sep+1),"UTF-8"));
            }
            if(!active())return;
            if("choose".equals(p.get("action"))){
                Fast.Video v=choices.get(p.get("key"));
                if(v==null)msg="Výber už neplatí. Zopakuj vyhľadávanie.";
                else{
                    settings.choose(v);
                    msg="Výber je na TV. Prehrávanie potvrď ovládačom. Na výber iného videa použi Späť.";
                }
            }else if("save".equals(p.get("action"))){
                msg=settings.save("1".equals(p.get("filter")))?"Uložené v TV boxe.":"Uloženie zlyhalo.";
            }else if("search".equals(p.get("action"))){
                q=p.containsKey("q")?p.get("q").trim():"";
                if(q.length()==0||q.length()>70)msg="Zadaj názov do 70 znakov.";
                else try{choices.clear();results=Search.search(q,settings.filter(),choices);}
                catch(UnknownHostException e){msg="Sieť nenašla fastshare.cz. Skontroluj pripojenie TV boxu.";}
                catch(SocketTimeoutException e){msg="FastShare neodpovedal včas. Skús to znova.";}
                catch(javax.net.ssl.SSLException e){msg="TV box neoveril zabezpečené spojenie s FastShare.";}
                catch(Exception e){msg="FastShare neodpovedal alebo vrátil neočakávané údaje.";}
            }else{send(client,400,"Neplatná voľba.");return;}
        }else if(!"GET".equals(req[0])){send(client,405,"Nepodporovaná požiadavka.");return;}
        send(client,200,Page.html(settings.marker(),settings.filter(),msg,Search.escape(q),results));
    }
    private void send(Socket client,int code,String text)throws IOException{
        byte[] body=text.getBytes("UTF-8");
        OutputStream out=client.getOutputStream();
        String h="HTTP/1.1 "+code+(code==200?" OK":" Error")+"\r\nContent-Type: text/html; charset=utf-8\r\n"+
            "Content-Length: "+body.length+"\r\nCache-Control: no-store\r\nReferrer-Policy: same-origin\r\n"+
            "X-Content-Type-Options: nosniff\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'\r\nConnection: close\r\n\r\n";
        out.write(h.getBytes("US-ASCII"));out.write(body);out.flush();
    }
}
