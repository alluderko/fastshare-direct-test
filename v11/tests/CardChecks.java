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
    static Cards.Pick source(String provider,String filename,String digest,long bytes){
        Fast.Video v=new Fast.Video(filename,StreamChecks.URL_TEXT,bytes,5400,provider,digest);
        return new Cards.Pick(v,1080,65,"","sk");
    }
    static void copies(){
        String digest=String.join("",Collections.nCopies(64,"a"));
        Cards.Pick last=source("Webshare","Film SK.mkv",digest,9000);
        last.last=true;
        Cards.Pick alternate=source("FastShare","Film.2020.Dabing.mkv",digest.toUpperCase(Locale.ROOT),9000);
        Cards.Pick different=source("SKTorrent","Film SK.mkv",digest,9001);
        List<Cards.Pick> merged=Cards.unique(Arrays.asList(last,alternate,different));
        check(merged.size()==2&&merged.get(0)==last);
        last.describe(null,null,true,false,false);
        check(last.name.startsWith("🟢 NAPOSLEDY")&&last.label.endsWith("🟠 Webshare / 🔵 FastShare"));
        Cards.Pick fast=source("FastShare","Film SK.mkv","",9000);
        Cards.Pick web=source("Webshare","Film SK.mkv","",9000);
        Cards.Pick copy=source("FastShare","Film.SK.mkv","",9000);
        Cards.Pick other=source("FastShare","Film EN.mkv","",9000);
        check(Cards.unique(Arrays.asList(fast,web,copy,other)).size()==3);
        check(Cards.unique(Arrays.asList(source("FastShare","Film HDR10.mkv","",9000),
            source("FastShare","Film HDR10+.mkv","",9000))).size()==2);
    }
    static void run()throws Exception{
        copies();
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
        List<Cards.Pick> films=Cards.select(film,raw);
        check(films.size()==3&&films.get(0).video.title.contains("SK-RU"));
        check(films.stream().anyMatch(p->p.video.title.contains("[Audio: RU only]")));
        Cards.Target show=new Cards.Target(Cards.encode("Test",null,1,2));
        check(show.query().equals("Test S01E02")&&Cards.select(show,raw).size()==2);
        String[] cases={"Dexter.S01E02.CZ","Dexter New Blood S01E02","Dexter.S01E02-E03",
            "Dexter S01E02E03","Dexter S01E02 S01E03","Dexter (2021) S01E02","Dexter S02E02",
            "Dexter 1x02-03","Dexter 1x02 SK","Dexter (2006) S01.E02 CZ","Dexter S01E20",
            "Dexter S01E02 trailer","New Dexter S01E02","Dexter S01E02 1080p",
            "Dexter S01E02 sample","Dexter s01e02 e03","Dexter S01E02 720p","Dexter Original Sin S01E02"};
        JSONArray shows=new JSONArray();
        for(int i=0;i<cases.length;i++)shows.put(file(i+100,cases[i]+".mkv",50));
        String series=new JSONObject().put("search",new JSONObject().put("file",shows)).toString();
        Cards.Target dexter=new Cards.Target(Cards.encode("Dexter",2006,1,2));
        List<Cards.Pick> matches=Cards.select(dexter,series);
        Set<String> expected=new HashSet<>();
        for(int i:new int[]{0,8,9,13,16})expected.add(cases[i]+".mkv");
        for(Cards.Pick p:matches){
            check(expected.remove(p.video.title));
            p.describe(null,null,true,true,true);
            check(p.name.startsWith("S01E02")&&!p.label.contains("TMDB")&&!p.label.contains("⭐")&&!p.label.endsWith("\n"));
        }
        check(expected.isEmpty());
        // A cached V11.6 request may still include the old rating field.
        Cards.Target old=new Cards.Target("FSD14:[\"Test\",2020,-1,-1,90,82]");
        check(old.titleMs==-1);
        Cards.Target timed=new Cards.Target(Cards.encode("Test",2020,null,null,90,10,null,null,732));
        check(timed.titleMs==732&&timed.id==10);
        for(Cards.Pick p:Cards.select(old,raw)){
            p.describe(null,null,true,true,true);
            check(!p.label.contains("TMDB")&&!p.label.contains("⭐")&&!p.label.endsWith("\n"));
        }
        String[] bad={"Test 2020 2019","Test 2020 CAMRip","Test S01E02 2020","Test 2020 teaser",
            "Test III 2020","Another Test","Test Other","Test 2019","Test (2020) trailer"};
        for(String name:bad){
            String data=new JSONObject().put("search",new JSONObject().put("file",file(70,name+".mkv",90))).toString();
            check(Cards.select(film,data).isEmpty());
        }
        JSONArray lengths=new JSONArray();
        for(int i=0;i<6;i++){
            JSONObject row=file(300+i,"Test S01E02 "+(char)('a'+i)+".mkv",i==5?42:54);
            row.getJSONObject("data").put("value",1000000+i);
            lengths.put(row);
        }
        String different=new JSONObject().put("search",new JSONObject().put("file",lengths)).toString();
        check(Cards.select(show,different).size()==5);
        String m=Recent.key(new Cards.Target(Cards.encode("Test",2020,null,null,90,10,null,null)));
        String ep=Recent.key(new Cards.Target(Cards.encode("Test",2020,1,1,90,10,null,null)));
        String other=Recent.key(new Cards.Target(Cards.encode("Test",2020,1,2,90,10,null,null)));
        String second=Recent.file(films.stream().filter(p->p.video.title.equals("Test 2020.mkv")).findFirst().get().video);
        String saved=Recent.mark(Recent.mark("",ep,"3/123"),m,second);
        check(Recent.get(saved,ep).equals("3/123")&&Recent.get(saved,other).isEmpty());
        check(!saved.contains("http")&&!saved.contains("Test")&&Recent.key(film).isEmpty());
        film.recent=Recent.get(saved,m);
        Cards.Pick top=Cards.select(film,raw).get(0);
        top.describe(null,null,true,false,false);
        check(top.last&&Recent.file(top.video).equals(second)&&top.name.startsWith("🟢 NAPOSLEDY"));
        MediaInfo ru=new MediaInfo();ru.embedded=true;ru.audio.add("RU");
        top.describe(null,ru,true,false,false);check(top.hidden);
        for(int i=1;i<=100;i++)saved=Recent.mark(saved,"s"+i+"/1/2",second);
        check(saved.split("\n").length==80&&Recent.get(saved,m).isEmpty());
        StreamChecks.Origin o=new StreamChecks.Origin();
        int len=StreamChecks.video.length;
        Fast.Video v=new Fast.Video("Test.mp4",StreamChecks.URL_TEXT,len);
        try(Bridge b=new Bridge(f->new Reader(f,StreamChecks.SESSION,o))){
            java.util.concurrent.atomic.AtomicInteger hits=new java.util.concurrent.atomic.AtomicInteger();
            String link=b.add(v,hits::incrementAndGet);
            http(link,"HEAD",null,200,0,len);
            http(link+"x","GET",null,404,0,0);
            http(link,"POST",null,404,0,0);
            http(link,"GET","bytes="+len+"-",416,0,0);
            check(o.calls==0);
            http(link,"GET","bytes=100-2099",206,100,2000);
            http(link,"GET","bytes=-21",206,len-21,21);
            http(link,"GET","bytes="+(len-1000)+"-",206,len-1000,1000);
            check(hits.get()==0);
            http(link,"GET",null,200,0,len);
            check(hits.get()==1);
            check(o.calls==4);
            String split=b.add(v,hits::incrementAndGet);
            for(int i=0;i<4;i++){
                int start=i*262144;
                http(split,"GET","bytes="+start+"-"+(start+262143),206,start,262144);
                check(hits.get()==(i==3?2:1));
            }
        }
        System.out.println("Card ranking, episodes, local HEAD, full playback and Range requests OK");
    }
}
