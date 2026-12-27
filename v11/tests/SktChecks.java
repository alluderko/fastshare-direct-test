package sk.fsd.v11;
import java.util.*;
import java.util.concurrent.*;
import static sk.fsd.v11.Checks.check;
import static sk.fsd.v11.Cards.*;

final class SktChecks {
    static final String media=Skt.BASE+"/media/42.mp4";
    static final String html="<a href=\"/video/42/demo\"><div class=\"duration\"> 01:32:45 </div>"+
        "<span class=\"video-title title-truncate\">Vanocni skritek / Elf (2003)(CZ)</span></a>";
    static class Mock extends Skt.Session {
        int count;
        String get(String url){
            count++;
            return url.contains("search_query")?html+html:
                "<source src='https://invalid.example/1.mp4'><source src='"+media+"' label='720p'>";
        }
        long size(String url){check(url.equals(media));return StreamChecks.video.length;}
    }
    static void run()throws Exception{
        String data=encode("Elf",2003,null,null,97,42,null,null);
        Target film=new Target(data);
        Skt.Hit hit=Skt.parse(html).get(0);
        check(hit.seconds==5565&&Skt.match(film,hit)!=null);
        check(Skt.match(new Target(encode("Elf",2024,null,null,97)),hit)==null);
        Target ep=new Target(encode("Test Show",2011,2,3,22,12,null,null));
        check(Skt.match(ep,new Skt.Hit("","4","Test Show S02E03 CZ",1320))!=null);
        check(Skt.match(ep,new Skt.Hit("","4","Test Show S02E04 CZ",1320))==null);
        check(!Recent.key(ep).equals(Recent.key(new Target(encode("Test Show",2011,2,4,22,12,null,null)))));
        check(Skt.sources("<source src='http://online.sktorrent.eu/a.mp4'><source src='https://sktorrent.eu.invalid/a.mp4'>").isEmpty());
        Mock mock=new Mock();
        Skt skt=new Skt();
        Skt.Task task=skt.start(data,"","Elf",mock);
        check(task.get(2,TimeUnit.SECONDS).size()==1&&mock.count==2);
        check(Skt.diagnostic(Arrays.asList(task)).contains("SKT OK"));
        check(skt.start(data,"","Elf",mock)==task);
        film.recent="skt/42/"+StreamChecks.video.length;
        Pick fast=new Pick(new Fast.Video(hit.title+".mp4",StreamChecks.URL_TEXT,StreamChecks.video.length,5565),720,75,"","cz");
        fast.describe(null,null,true,false,false);
        Pick other=CopyChecks.pick(false,"7",CopyChecks.SIZE,5804,"");
        List<Pick> all=Skt.merge(film,Arrays.asList(other,fast),Arrays.asList(task,task),false,false);
        check(all.size()==2&&all.get(0).last&&all.get(0).video.skt());
        Pick first=all.get(0);
        check(first.label.endsWith("🟢 SKT / 🔵 FS")&&first.name.startsWith("🟢 NAPOSLEDY"));
        check(!other.label.contains("24 fps"));
        CardText.format(other);
        check(other.label.endsWith("\nMKV · 24 fps"));
        StreamChecks.Origin o=new StreamChecks.Origin();o.expectedUrl=media;o.cookie=null;
        try(Reader r=new Reader(first.video,null,o)){StreamChecks.exact(r,123,128);}
        check(Skt.search(film,"Elf",new Mock(){long size(String url){return 0;}}).isEmpty());
        Skt.Task slow=new Skt.Task(()->{throw new AssertionError();},new Skt.Session());
        long begin=System.nanoTime();
        Skt.await(Collections.singletonList(slow),begin,false,"ws/42/2");
        long ms=TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-begin);
        check(ms<100&&!slow.isDone());
        check(Skt.merge(film,all,Arrays.asList(slow),false,false)==all);
        skt.clear();
        System.out.println("SKT matching, deduplication, recent, cache, range, format OK. Slow SKT wait with existing results: "+ms+" ms");
    }
}
