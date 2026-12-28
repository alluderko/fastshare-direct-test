package sk.fsd.v11;
import java.util.*;
import static sk.fsd.v11.Checks.check;

final class StoryChecks {
    static final Details.Access access=new Details.Access(){
        public int mode(){return 1;}
        public String session(){throw new AssertionError();}
    };
    static void run()throws Exception{
        String raw=Webshare.results(Webshare.parse(WebshareChecks.xml(
            WebshareChecks.item("pat01","Pat a Mat 02 Tapety.mp4")+
            WebshareChecks.item("pat02","Pat a Mat 01.mp4")+
            WebshareChecks.item("pat03","Pat a Mat 02 Koberec.mp4")+
            WebshareChecks.item("pat04","Pat a Mat 02 Tapety a Koberec.mp4")+
            WebshareChecks.item("pat05","Pat a Mat S01E02 Tapety.mp4"))));
        Cards.Target t=new Cards.Target(Cards.encode("Pat & Mat",1976,1,1,8,601,"Tapety",null));
        Lookup lookup=new Lookup(new Lookup.Source(){
            public String search(String q){throw new AssertionError();}
            public String webshare(String q)throws Exception{return q.equals("Pat a Mat")?raw:MatchingChecks.response();}
            public List<String> titles(String p,String l){return Collections.emptyList();}
        });
        try{
            for(int seconds:new int[]{0,4500,518}){
                Details.clear();
                List<Cards.Pick> picks=lookup.find(t,false,true,null);
                check(picks.size()==1&&picks.get(0).needsDuration&&picks.get(0).video.url.equals("pat01"));
                List<Cards.Pick> result=new Details.Batch(access,(pick,until)->{
                    MediaInfo d=new MediaInfo();d.seconds=seconds;return d;
                }).finish(picks,true,false,false);
                check(result.size()==(seconds==518?1:0));
            }
            Titles.remember(601,1,1,"Tapety");Titles.remember(601,4,2,"Tapety");
            check(Cards.select(t,Collections.emptyList(),Collections.singletonList(raw)).isEmpty());
            Cards.Target movie=new Cards.Target(Cards.encode("Buurman & Buurman: Bakken en Grillen",2021,null,null,60));
            check(Cards.select(movie,Collections.emptyList(),Collections.singletonList(raw)).isEmpty());
            System.out.println("Story aliases, independent runtime, ambiguous titles, episode and movie boundaries OK");
        }finally{lookup.clear();Details.clear();}
    }
}
