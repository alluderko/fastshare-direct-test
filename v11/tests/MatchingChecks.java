package sk.fsd.v11;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.json.*;
import static sk.fsd.v11.Checks.check;
import static sk.fsd.v11.CardChecks.file;

final class MatchingChecks {
    static String response(JSONObject... items)throws Exception{
        return new JSONObject().put("search",new JSONObject().put("file",new JSONArray(Arrays.asList(items)))).toString();
    }
    static void alternateNumbering()throws Exception{
        Cards.Target film=new Cards.Target(Cards.encode("Journey II",2010,null,null,90));
        check(Cards.select(film,response(file(1,"Journey 2 2010.mkv",90),file(2,"Journey III 2010.mkv",90),
            file(3,"Journey 2 2012.mkv",90),file(4,"Journey 2010.mkv",90))).size()==1);
        Cards.Target t=new Cards.Target(Cards.encode("Space Stories",2018,2,4,22,789,"The Red Planet",null));
        t.alias("Vesmírne príbehy");t.episodeName("Červená planéta");
        for(String good:new String[]{"Space Stories II (4) CZ","Space Stories 2 (04) The Red Planet",
            "Space Stories Season II Episode 04","Vesmírne príbehy séria 2 diel 4",
            "Space Stories S02E04-12 The Red Planet","Space Stories S02E04-12 2018 CZ dab 720p - The Red Planet"})
            check(Cards.select(t,response(file(10,good+".mkv",22))).size()==1);
        for(String bad:new String[]{"Space Stories III (4)","Space Stories II (3)","Space Stories II (4) Other Story",
            "Space Stories Season III Episode 4","Space Stories S02E04-E05 The Red Planet",
            "Space Stories S02E04-12","Space Stories New II (4) The Red Planet","Space Stories II (4) trailer"})
            check(Cards.select(t,response(file(10,bad+".mkv",22))).isEmpty());
        JSONObject penultimate=file(81,"Space Stories S02E11-12 The Red Planet.mkv",22);
        JSONObject early=file(82,"Space Stories S02E01-12 First Light.mkv",22);
        check(Cards.select(t,response(penultimate,early,early)).isEmpty());
        check(Cards.select(t,response(penultimate,early,file(83,"Space Stories S02E03-12 Venus.mkv",22))).size()==1);
        check(Cards.select(t,response(penultimate)).isEmpty());
        String doubleBill="Vesmírne príbehy III (1) Iný svet - Červená planéta (720p_25fps).mp4";
        check(Cards.select(t,response(file(11,doubleBill,44))).get(0).episode.endsWith("2. príbeh z 2"));
        check(Cards.select(t,response(file(11,doubleBill,5))).isEmpty());
        check(Cards.select(t,response(file(12,"Space Stories S02E03-E04 Another World - The Red Planet.mkv",44))).size()==1);
    }
    static void storyOnly()throws Exception{
        Cards.Target t=new Cards.Target(Cards.encode("Mr. Bean: The Animated Series",2002,1,6,11,45,"Bean's Bounty",null));
        String title="Mr.-Bean-animovaný---04-Beans-bounty.avi";
        String raw=response(file(51,title,11),file(52,title,43),file(53,"Mr Bean 04 Beans bounty.avi",11),
            file(54,"Mr Bean animovaný 04 Another Story.avi",11),file(55,"Mr Bean animovaný S01E04 Beans bounty.avi",11),
            file(56,"Mr Bean animovaný 04 Beans bounty trailer.avi",11),file(57,title,0));
        Lookup lookup=new Lookup(new Lookup.Source(){
            public String search(String q)throws Exception{return q.equalsIgnoreCase("Mr Bean animovany")?raw:response();}
            public List<String> titles(String p,String lang){return Collections.emptyList();}
        });
        try{
            List<Cards.Pick> hits=lookup.find(t);
            check(hits.size()==1&&hits.get(0).video.url.endsWith("=51")&&hits.get(0).episode.equals("S01E06"));
        }finally{lookup.clear();}
        Cards.Target other=new Cards.Target(Cards.encode("Space Stories",2018,2,4,22,789,"The Red Planet",null));
        check(Cards.select(other,response(file(58,"Space Stories - The Red Planet.mkv",22),
            file(59,"Space Stories - 04 - The Red Planet Returns.mkv",22))).size()==1);
    }
    static void bean()throws Exception{
        String pair="Mr. Bean_ Animované příběhy III (1) Konec hry - Zvláštní zásilka (576p_25fps_H264).mp4";
        String single="Mr. Bean - Animované příběhy S03E01-26 2004 CZ dab 1080p - Konec hry.mp4";
        String raw=response(file(21,pair,22),file(22,single,11),file(23,"Mr Bean S01E01 1990.mkv",25));
        Cards.Target game=new Cards.Target(Cards.encode("Mr. Bean: The Animated Series",2002,5,1,11,1,"Game Over",null));
        Cards.Target delivery=new Cards.Target(Cards.encode("Mr. Bean: The Animated Series",2002,5,2,11,1,"Special Delivery",null));
        List<Cards.Pick> a=Cards.select(game,raw),b=Cards.select(delivery,raw);
        check(a.size()==2&&a.stream().anyMatch(p->p.episode.endsWith("1. príbeh z 2")));
        check(b.size()==1&&b.get(0).episode.equals("S05E02 · 2. príbeh z 2"));
        check(Cards.select(new Cards.Target(Cards.encode("Mr. Bean",1990,3,1,11,1,"Game Over",null)),raw).isEmpty());
        check(Cards.select(new Cards.Target(Cards.encode(game.title,2002,3,1,11,1,"Unrelated",null)),raw).isEmpty());
        check(Cards.select(game,response(file(28,pair,45))).isEmpty());
        Lookup lookup=new Lookup(new Lookup.Source(){
            public String search(String q){throw new AssertionError();}
            public String webshare(String q)throws Exception{
                return q.equals("Mr Bean animovane pribehy")?Webshare.results(Webshare.parse(WebshareChecks.xml(
                    WebshareChecks.item("abc1",pair)))):response();
            }
            public List<String> titles(String p,String l){return Collections.emptyList();}
        });
        try{check(lookup.find(delivery,false,true,null).size()==1);}finally{lookup.clear();}
    }
    static void lateRecent()throws Exception{
        String early=response(file(81,"Film 2020 SK.mkv",90));
        String late=response(file(82,"Film 2020 EN.mkv",90));
        Lookup lookup=new Lookup(new Lookup.Source(){
            public String search(String q){return early;}
            public String webshare(String q)throws Exception{
                Thread.sleep(1250);
                return late.replace("https://data1.fastshare.cloud/download.php?id=82","ws82");
            }
            public List<String> titles(String p,String lang){return Collections.emptyList();}
        });
        try{
            Cards.Target film=new Cards.Target(Cards.encode("Film",2020,null,null,90,10,null,null));
            film.recent="ws/ws82/"+StreamChecks.video.length;
            List<Cards.Pick> list=lookup.find(film,true,true,null);
            check(list.size()==2&&list.get(0).last&&list.get(0).video.webshare());
        }finally{lookup.clear();}
    }
    static void run()throws Exception{
        lateRecent();
        bean();
        alternateNumbering();
        storyOnly();
        String title="Lucy Shimmers and the Prince of Peace";
        Cards.Target lucy=new Cards.Target(Cards.encode(title,2020,null,null,88));
        JSONObject badCopy=file(34714413,title+" (2020) CZ Dabing.mp4",87);
        badCopy.getJSONObject("data").put("value",434389092);
        badCopy.getJSONObject("duration").put("value",5225);
        check(Cards.select(lucy,response(badCopy)).isEmpty());
        check(!Search.render(response(badCopy),new HashMap<>()).contains(title));
        badCopy.put("download_url","https://data9.fastshare.cloud/download.php?id=34714414");
        check(Cards.select(lucy,response(badCopy)).size()==1);
        badCopy.put("download_url","https://data9.fastshare.cloud/download.php?id=34714413");
        badCopy.getJSONObject("data").put("value",434389093);
        check(Cards.select(lucy,response(badCopy)).size()==1);
        Cards.Target film=new Cards.Target(Cards.encode("Test Film",1994,null,null,90));
        film.alias("Iný názov");
        check(Match.identify(film,"test film 1994 cz",5400).points==85);
        check(Match.identify(film,"iny nazov 1994 sk",5400).points==80);
        check(Match.duration(90,5520)==20&&Match.duration(90,5521)==10&&Match.duration(90,5700)==10&&Match.duration(90,5701)==0);
        for(String bad:new String[]{"test film 2019","test film 2 1994","test film ii 1994","test film 1994 bonus",
            "test film 1994 s01e02","test film 1994 trailer","test film sequel 1994","other test film 1994","iny nazov 1994 part 2"})
            check(Match.identify(film,bad,5400)==null);
        check(Match.identify(film,"test film 1994 1920x1080",5400)!=null);
        check(Match.identify(film,"test film 1994",80)==null);
        String data=Cards.encode("Series A",2011,1,2,55,123,"The Crossing",null);
        Cards.Target ep=new Cards.Target(data);
        ep.alias("Seriál A");ep.episodeName("Prechod cez rieku");
        Titles.remember(123,1,3,"Another Chapter");
        check(Match.identify(ep,"series a s01e02 the crossing",3300).points==75);
        check(Match.identify(ep,"serial a 2011 1x02 prechod cez rieku",3300).points==95);
        check(Match.identify(ep,"s01e02 serial a sk",3300)!=null);
        check(Match.identify(ep,"series a s01e02 another chapter cz",3300)==null);
        check(Match.identify(ep,"series a s01e02 iny preklad",3300)!=null);
        for(String bad:new String[]{"series a s01e03","series a s01e02 03","series a 1990 s01e02","series a s02e02",
            "series a new s01e02","other series a s01e02","series a 1x02 1x03","series a s01e02 trailer"})
            check(Match.identify(ep,bad,3300)==null);
        String html="<link rel=\"canonical\" href=\"https://www.themoviedb.org/tv/123-test\">"+
            "<meta property=\"og:title\" content=\"A &amp; B\"><p><strong>Původní název</strong> C&#39;s</p>";
        check(Titles.parse(html,"/tv/123").equals(Arrays.asList("A & B","C's")));
        check(Titles.parse(html,"/movie/123").isEmpty()&&Titles.parse(html,"/tv/12").isEmpty());
        String path="/tv/123/season/1/episode/2/translations";
        String translated=html.replace("123-test","123-test/season/1/episode/2/translations")+
            "<div id=\"cs-CZ\"><table><h3>Prechod</h3></table></div>";
        check(Titles.parse(translated,path).equals(Collections.singletonList("Prechod")));
        check(Titles.parse(translated,path.replace("2/","3/")).isEmpty());
        check(Titles.parse(translated.replace("Prechod","<span>&mdash;</span>"),path).isEmpty());
        check(!Titles.same("/tv/1234-x","/tv/123")&&!Titles.same("/tv/123-x/season/1","/tv/123"));
        JSONObject local=file(11,"Seriál A S01E02 SK.mkv",55);
        JSONObject en=file(12,"Series A S01E02 EN.mkv",55);
        JSONObject second=file(13,"Seriál A S01E02 SK.mkv",55);
        JSONObject wrong=file(14,"Series A S02E02 SK.mkv",55);
        String first=response(en,wrong),alt=response(local,second,en);
        List<Cards.Pick> picks=Cards.select(ep,Arrays.asList(first,alt,"broken"));
        check(picks.size()==2&&picks.get(0).video.title.contains("SK"));
        MediaInfo stereo=new MediaInfo(),surround=new MediaInfo();
        for(MediaInfo m:Arrays.asList(stereo,surround)){m.audio.add("SK");m.sound="AC-3";}
        stereo.layout="2.0";surround.layout="5.1";
        picks.get(0).describe(stereo,null,true,true,true);picks.get(1).describe(surround,null,true,true,true);
        check(Cards.ORDER.compare(picks.get(0),picks.get(1))>0);
        AtomicInteger queries=new AtomicInteger(),loads=new AtomicInteger();
        Lookup lookup=new Lookup(new Lookup.Source(){
            public String search(String q)throws Exception{
                queries.incrementAndGet();
                check(q.equals("Series A S01E02")||q.equals("Serial A S01E02"));
                if(q.equals("Series A S01E02"))throw new java.io.IOException();
                return alt;
            }
            public List<String> titles(String p,String lang){
                loads.incrementAndGet();
                return Arrays.asList(lang.isEmpty()?"Prechod cez rieku":"Seriál A");
            }
        });
        try{
            lookup.warm(123,true);
            for(int i=0;i<2;i++)check(lookup.find(new Cards.Target(data)).size()==2);
            check(queries.get()==2&&loads.get()==3);
            lookup.clear();check(lookup.find(new Cards.Target(data)).size()==2);
            check(queries.get()==4&&loads.get()==6);
        }finally{lookup.clear();lookup.fs.shutdownNow();lookup.meta.shutdownNow();}
        // A slow translation must not hold up the initial list, and its
        // alternative public query must be available on the next refresh.
        CountDownLatch release=new CountDownLatch(1),fetched=new CountDownLatch(1);
        AtomicInteger hits=new AtomicInteger();
        Lookup slow=new Lookup(new Lookup.Source(){
            public String search(String q)throws Exception{
                hits.incrementAndGet();
                if(q.equals("Series A S01E02"))return first;
                fetched.countDown();
                return alt;
            }
            public List<String> titles(String p,String lang)throws Exception{
                if(lang.isEmpty())return Collections.emptyList();
                if(!release.await(6,TimeUnit.SECONDS))throw new AssertionError();
                return Collections.singletonList("Seriál A");
            }
        });
        try{
            AtomicInteger early=new AtomicInteger();
            check(slow.find(new Cards.Target(data),list->early.addAndGet(list.size())).size()==1);
            check(early.get()==1);
            release.countDown();
            check(fetched.await(2,TimeUnit.SECONDS));
            check(slow.find(new Cards.Target(data)).size()==2&&hits.get()==2);
        }finally{
            release.countDown();slow.clear();slow.fs.shutdownNow();slow.meta.shutdownNow();
        }
        System.out.println("V12 alias merging, matching, episode checks, audio order, partial failure and cache OK");
    }
}
