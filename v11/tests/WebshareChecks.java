package sk.fsd.v11;
import java.io.*;
import java.util.*;
import static sk.fsd.v11.Checks.check;

final class WebshareChecks {
    static String xml(String body){return "<response><status>OK</status>"+body+"</response>";}
    static String item(String id,String name){
        return "<file><ident>"+id+"</ident><name>"+name+"</name><size>"+StreamChecks.video.length+"</size><password>0</password></file>";
    }
    static void deeperSearch()throws Exception{
        StringBuilder page=new StringBuilder();
        for(int i=1;i<=201;i++){
            boolean wanted=i==61||i==133||i==200||i==201;
            page.append(item("ws"+i,(wanted?"Night Sky S02E03":"Night Sky S02E04")+" "+i+"p.mkv"));
        }
        String raw=Webshare.results(Webshare.parse(xml(page.toString())));
        Cards.Target episode=new Cards.Target(Cards.encode("Night Sky",2021,2,3,44));
        List<Cards.Pick> matches=Cards.select(episode,Collections.emptyList(),Collections.singletonList(raw));
        Set<String> ids=new HashSet<>();
        for(Cards.Pick p:matches)ids.add(p.video.url);
        check(ids.equals(new HashSet<>(Arrays.asList("ws61","ws133","ws200"))));
    }
    static void run()throws Exception{
        deeperSearch();
        check(Webshare.digest("sample","testsalt").equals("00d32acf6f26ffa7ae53b5cdd80f61da099723d6"));
        for(String invalid:new String[]{"<!DOCTYPE response>"+xml(""),"<response><status>FATAL</status></response>"}){
            try{Webshare.parse(invalid);throw new AssertionError();}catch(IOException ok){}
        }
        String res=Webshare.results(Webshare.parse(xml(item("aB17","Test Film 1994 SK 1080p.mkv")+
            item("bB17","Test Film 1995 CZ.mkv")+item("abc","Test Film 1994.mkv").replace(">0<",">1<")+
            item("abc1","Series A S01E02 CZ.mkv")+item("abc2","Series A S01E03 CZ.mkv"))));
        String fast=MatchingChecks.response(CardChecks.file(21,"Test Film 1994 CZ.mp4",90));
        Lookup lookup=new Lookup(new Lookup.Source(){
            public String search(String q){return fast;}
            public String webshare(String q){return res;}
            public List<String> titles(String p,String l){return Collections.emptyList();}
        });
        try{
            Cards.Target film=new Cards.Target(Cards.encode("Test Film",1994,null,null,90));
            check(lookup.find(film,true,false,null).size()==1);
            List<Cards.Pick> picks=lookup.find(film,false,true,null);
            check(picks.size()==1);
            Cards.Pick w=picks.get(0);
            check(w.video.webshare()&&w.quality==1080&&w.video.url.equals("aB17"));
            film.recent=Recent.file(w.video);
            List<Cards.Pick> both=lookup.find(film,true,true,null);
            check(both.size()==2&&both.get(0).last&&both.get(0).video.webshare());
            Cards.Target ep=new Cards.Target(Cards.encode("Series A",2011,1,2,55));
            List<Cards.Pick> episodes=lookup.find(ep,false,true,null);
            check(episodes.size()==1&&episodes.get(0).video.url.equals("abc1"));
            MediaInfo info=Webshare.info(Webshare.parse(xml("<size>100</size><length>5400</length><height>800</height><width>1920</width>"+
                "<audio><stream><language>rus</language><channels>6</channels><format>AC3</format></stream>"+
                "<stream><language/><channels>2</channels></stream></audio><subtitle><stream><language>ces</language></stream></subtitle>")),100);
            w.describe(info,null,true,true,false);
            check(!w.hidden&&w.label.endsWith("🟠 Webshare")&&!w.name.contains("Webshare")&&w.label.contains("90 min")&&w.label.contains("CZ")&&
                w.label.contains("🇷🇺 RU AC-3 6 kan.")&&w.label.contains("Neznámy 2.0")&&info.height==1080);
            List<Cards.Pick> many=new ArrayList<>();
            for(int i=0;i<13;i++)many.add(Cards.select(film,MatchingChecks.response(CardChecks.file(100+i,"Test Film 1994 CZ "+(i+10)+".mkv",90))).get(0));
            many.add(w);
            List<Cards.Pick> limited=Cards.unique(many);
            check(limited.size()==12&&limited.contains(w));
            String link="https://1.dl.wsfiles.cz/abc";
            for(String url:new String[]{"http://dl.webshare.cz/abc","https://webshare.cz.fake.com/a","https://x@dl.webshare.cz/a"})
                check(!Webshare.host(new java.net.URI(url)));
            Fast.Video v=new Fast.Video("Film.mkv",link,StreamChecks.video.length,0,"Webshare","");
            StreamChecks.Origin origin=new StreamChecks.Origin();
            origin.expectedUrl=link;origin.cookie=null;
            try(Bridge bridge=new Bridge(file->new Reader(v,null,origin))){
                String local=bridge.add(w.video);
                CardChecks.http(local,"HEAD",null,200,0,StreamChecks.video.length);
                check(origin.calls==0);
                CardChecks.http(local,"GET","bytes=100-199",206,100,100);
                check(origin.calls==1);
            }
        }finally{lookup.clear();lookup.ws.shutdownNow();lookup.fs.shutdownNow();lookup.meta.shutdownNow();}
        System.out.println("Webshare login digest, XML, isolated providers, matching, metadata, history and playback ranges OK");
    }
}
