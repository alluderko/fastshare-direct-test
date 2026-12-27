package sk.fsd.v11;

import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.json.*;
import sk.fsd.v11.codec.Md5Crypt;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Webshare {
    static final String NAME="Webshare";
    static boolean id(String s){return s!=null&&s.matches("[a-zA-Z0-9_-]{1,64}");}
    static boolean host(URI u){
        String h=u.getHost();
        return "https".equals(u.getScheme())&&u.getRawUserInfo()==null&&u.getFragment()==null&&
            (u.getPort()==-1||u.getPort()==443)&&h!=null&&
            (h.endsWith(".webshare.cz")||h.endsWith(".wsfiles.cz")||h.equals("webshare.cz"));
    }
    static Element parse(String xml)throws Exception{
        // Reject declarations before parsing, including on Android's DOM implementation.
        if(xml.contains("<!DOCTYPE")||xml.contains("<!ENTITY")||xml.indexOf(0)>=0)throw new IOException();
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();
        f.setExpandEntityReferences(false);
        Element root=f.newDocumentBuilder().parse(new org.xml.sax.InputSource(new StringReader(xml))).getDocumentElement();
        if(!"response".equals(root.getTagName())||!"OK".equals(field(root,"status")))throw new IOException();
        return root;
    }
    static String field(Element e,String key){
        for(Node n=e.getFirstChild();n!=null;n=n.getNextSibling())
            if(key.equals(n.getNodeName()))return n.getTextContent().trim();
        return "";
    }
    private static volatile long retry;
    private static Element post(String method,String... args)throws Exception{
        if(System.nanoTime()-retry<0&&retry!=0&&("search".equals(method)||"file_info".equals(method)))throw new IOException();
        StringJoiner body=new StringJoiner("&");
        for(int i=0;i<args.length;i+=2)body.add(args[i]+"="+URLEncoder.encode(args[i+1],"UTF-8"));
        HttpsURLConnection c=(HttpsURLConnection)new URL("https://webshare.cz/api/"+method+"/").openConnection();
        c.setConnectTimeout(4000);c.setReadTimeout(5500);
        c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setDoOutput(true);
        c.setRequestMethod("POST");
        c.setRequestProperty("Accept","text/xml");
        c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
        try{
            try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(UTF_8));}
            int code=c.getResponseCode();
            if(code==429)retry=System.nanoTime()+120000000000L;
            if(code!=200)throw new IOException();
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;){
                    if(bytes.size()+n>1048576)throw new IOException();
                    bytes.write(buf,0,n);
                }
                return parse(bytes.toString("UTF-8"));
            }
        }finally{c.disconnect();}
    }
    static String digest(String secret,String salt)throws Exception{
        if(!salt.matches("[a-zA-Z0-9./]{1,64}"))throw new IOException();
        String crypt=Md5Crypt.md5Crypt(secret.getBytes(UTF_8),"$1$"+salt);
        StringBuilder hex=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-1").digest(crypt.getBytes(UTF_8)))
            hex.append(String.format(Locale.ROOT,"%02x",b&255));
        return hex.toString();
    }
    static String login(String user,String pass,java.util.concurrent.atomic.AtomicBoolean cancelled)throws Exception{
        String salt=field(post("salt","username_or_email",user),"salt");
        if(cancelled.get())throw new IOException();
        String token=field(post("login","username_or_email",user,"password",digest(pass,salt),"keep_logged_in","1"),"token");
        if(!Fast.validSession(token))throw new IOException();
        return token;
    }
    static Fast.Video resolve(Fast.Video v,String token)throws Exception{
        if(!v.webshare()||!Fast.validSession(token))throw new IOException();
        String link=field(post("file_link","ident",v.url,"wst",token,"download_type","video_stream","force_https","1"),"link");
        if(!host(new URI(link)))throw new IOException();
        return new Fast.Video(v.title,link,v.bytes,v.seconds,NAME,v.sha256);
    }
    private static final int SEARCH_LIMIT=200;
    static String search(String q)throws Exception{
        return results(post("search","what",q,"category","video","limit",Integer.toString(SEARCH_LIMIT),"offset","0"));
    }
    private static final Pattern RES=Pattern.compile("(?i)(?<![a-z0-9])(8k|4k|uhd|4320|2160|1440|1080|720|576|540|480|360)p?(?![a-z0-9])");
    static String results(Element root)throws Exception{
        JSONArray files=new JSONArray();
        NodeList list=root.getElementsByTagName("file");
        for(int i=0;i<Math.min(SEARCH_LIMIT,list.getLength());i++){
            Element item=(Element)list.item(i);
            String ident=field(item,"ident"),name=field(item,"name");
            if(!id(ident)||!"0".equals(field(item,"password"))||"1".equals(field(item,"removed"))||
               "0".equals(field(item,"available"))||name.length()>300||!Cards.VIDEO.matcher(name).matches())continue;
            Matcher m=RES.matcher(name);
            String h=m.find()?m.group(1).toLowerCase(Locale.ROOT):"";
            if(h.equals("8k"))h="4320";
            if(h.equals("4k")||h.equals("uhd"))h="2160";
            files.put(new JSONObject().put("filename",name).put("download_url",ident).put("resolution",h)
                .put("data",new JSONObject().put("value",field(item,"size")))
                .put("duration",new JSONObject().put("value",field(item,"length")))
                .put("sha256",field(item,"sha256")));
        }
        return new JSONObject().put("search",new JSONObject().put("file",files)).toString();
    }
    static MediaInfo detail(Fast.Video v)throws Exception{
        if(!v.webshare())throw new IOException();
        return info(post("file_info","ident",v.url),v.bytes);
    }
    private static int number(Element e,String key){
        String raw=field(e,key);
        return raw.matches("[0-9]{1,9}")?Integer.parseInt(raw):0;
    }
    static MediaInfo info(Element e,long size)throws Exception{
        if(!Long.toString(size).equals(field(e,"size")))throw new IOException();
        MediaInfo m=new MediaInfo();
        m.unavailable="0".equals(field(e,"available"))||"1".equals(field(e,"password"))||"1".equals(field(e,"removed"));
        m.seconds=number(e,"length");
        int w=number(e,"width"),h=number(e,"height");
        m.height=w>=3800&&h>=1400&&h<=2160?2160:w>=1880&&h>=750&&h<=1080?1080:
            w>=1260&&h>=500&&h<=720?720:h<=4320?h:0;
        m.video=MediaInfo.codec(field(e,"format").replace("MPEG4","MPEG-4"),true);
        int rate=number(e,"bitrate");
        if(rate>0)m.rate=String.format(Locale.ROOT,"%.1f Mb/s",rate/1e6).replace('.',',');
        String fps=field(e,"fps");
        if(fps.matches("[0-9]{1,3}([.][0-9]{1,15})?")){
            long frames=Math.round(Double.parseDouble(fps));
            if(frames>0)m.fps=frames+" fps";
        }
        NodeList streams=e.getElementsByTagName("stream");
        for(int i=0;i<Math.min(64,streams.getLength());i++){
            Element stream=(Element)streams.item(i);
            String type=stream.getParentNode().getNodeName(),lang=MediaInfo.lang(field(stream,"language"));
            if(type.equals("audio")){
                m.audio.add(lang);
                m.codecs.add(MediaInfo.codec(field(stream,"format"),false));
                m.layouts.add(MediaInfo.channels(String.valueOf(number(stream,"channels"))));
            }else if(type.matches("subtitle[s]?|text"))m.subs.add(lang);
        }
        return m;
    }
}
