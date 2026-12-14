package sk.fsd.v11;
import java.io.*;
import java.util.*;
import java.net.*;
import org.json.*;
import static sk.fsd.v11.Checks.check;

final class CardChecks {
    static JSONObject file(int id,String name,int min)throws Exception{
        return new JSONObject().put("filename",name).put("download_url","https://data1.fastshare.cloud/download.php?id="+id)
            .put("data",new JSONObject().put("value",StreamChecks.video.length))
            .put("duration",new JSONObject().put("value",min*60)).put("resolution","coded_1080p");
    }
    static void http(String link,String method,String range,int code,int at,int n)throws Exception{
        URL url=new URL(link);
        check(url.getHost().equals("127.0.0.1")&&!link.contains(StreamChecks.SESSION)&&!link.contains("download"));
        HttpURLConnection c=(HttpURLConnection)url.openConnection(Proxy.NO_PROXY);
        c.setRequestMethod(method);c.setConnectTimeout(2000);c.setReadTimeout(3000);
        if(range!=null)c.setRequestProperty("Range",range);
        try{
            check(c.getResponseCode()==code);
            check(!c.getHeaderFields().toString().contains(StreamChecks.SESSION));
            if(code>=400)return;
            check(c.getContentLengthLong()==n);
            if(code==206)check(("bytes "+at+"-"+(at+n-1)+"/"+StreamChecks.video.length).equals(c.getHeaderField("Content-Range")));
            try(InputStream input=new BufferedInputStream(c.getInputStream())){
                if(!method.equals("HEAD"))for(int i=0;i<n;i++)check(input.read()==(StreamChecks.video[at+i]&255));
                check(input.read()==-1);
            }
        }finally{c.disconnect();}
    }
    static void run()throws Exception{
        JSONArray list=new JSONArray()
            .put(file(1,"Test 2020 [Audio: RU only].mp4",90))
            .put(file(2,"Test 2020 SK-RU.mkv",90)).put(file(2,"Test 2020 SK-RU.mkv",90))
            .put(file(3,"Test 2019 SK.mp4",90)).put(file(4,"Test 2 2020.mkv",90))
            .put(file(5,"Test.S01E02.CZ.mp4",43)).put(file(6,"Test.1x02.SK.mp4",44))
            .put(file(7,"Test S01E03 SK.mp4",43)).put(file(8,"Test 2020 trailer.mp4",2))
            .put(file(9,"Test 2020 SK.mp4",21)).put(file(10,"Test 2020.mkv",91))
            .put(file(11,"Testing 2020 SK.mp4",90));
        String raw=new JSONObject().put("search",new JSONObject().put("file",list)).toString();
        Cards.Target film=new Cards.Target(Cards.encode("Test",2020,null,null,90));
        List<Cards.Pick> films=Cards.select(film,raw,true);
        check(films.size()==2&&films.get(0).video.title.contains("SK-RU"));
        check(Cards.select(film,raw,false).size()==3);
        Cards.Target show=new Cards.Target(Cards.encode("Test",null,1,2));
        check(show.query().equals("Test S01E02")&&Cards.select(show,raw,true).size()==2);
        StreamChecks.Origin o=new StreamChecks.Origin();
        int len=StreamChecks.video.length;
        Fast.Video v=new Fast.Video("Test.mp4",StreamChecks.URL_TEXT,len);
        try(Bridge b=new Bridge(f->new Reader(f,StreamChecks.SESSION,o))){
            String link=b.add(v);
            http(link,"HEAD",null,200,0,len);
            http(link+"x","GET",null,404,0,0);
            http(link,"POST",null,404,0,0);
            http(link,"GET","bytes="+len+"-",416,0,0);
            check(o.calls==0);
            http(link,"GET","bytes=100-2099",206,100,2000);
            http(link,"GET","bytes=-21",206,len-21,21);
            http(link,"GET","bytes="+(len-1000)+"-",206,len-1000,1000);
            http(link,"GET",null,200,0,len);
            check(o.calls==4);
        }
        System.out.println("Card ranking, episodes, local HEAD, full playback and Range requests OK");
    }
}
