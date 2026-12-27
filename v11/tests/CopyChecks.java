package sk.fsd.v11;
import java.util.*;
import static sk.fsd.v11.Checks.check;
import sk.fsd.v11.Cards.Pick;

final class CopyChecks {
    static final long SIZE=2231258824L;
    static final String TITLE="Vianočný škriatok 2003 1080p SK.mkv";
    static Pick pick(boolean ws,String id,long bytes,int seconds,String hash){
        Fast.Video v=new Fast.Video(TITLE,ws?id:"https://data1.fastshare.cloud/download.php?id="+id,
            bytes,ws?0:seconds,ws?"Webshare":"FastShare",hash);
        Pick p=new Pick(v,1080,80,"elf.mkv","1080p sk");
        MediaInfo m=new MediaInfo();
        m.video="H.264";m.fps="24 fps";m.audio.addAll(Arrays.asList("SK","EN"));
        if(ws){
            m.seconds=seconds;
            m.layouts.addAll(Arrays.asList("2.0","6 kan."));
            m.codecs.addAll(Arrays.asList("AC-3","AC-3"));
        }else{
            m.sound="AC-3";m.layout="5.1";
        }
        p.describe(m,null,true,false,false);
        return p;
    }
    static void run(){
        Pick a=pick(false,"1",SIZE,5804,""),b=pick(true,"2",SIZE,5804,""),c=pick(true,"3",SIZE,5804,"");
        Pick small=pick(false,"4",1952514668L,5804,"");
        check(b.label.contains("🇸🇰 SK 2.0 · 🇬🇧 EN 6 kan."));
        c.last=true;
        List<Pick> all=Arrays.asList(a,b,c,small);
        all.sort(Cards.ORDER);
        List<Pick> result=Copies.group(all,false,false);
        check(result.size()==2&&result.get(0)==c&&result.get(1)==small);
        check(c.name.equals("🟢 NAPOSLEDY · 🟠 Webshare / 🔵 FastShare · 1080p · H.264"));
        check(c.label.equals("🎧 🇸🇰 SK 2.0 · 🇬🇧 EN 5.1\n📦 2,23 GB · ⚡ 3,1 Mb/s · ⏱ 97 min · MKV · 24 fps"));
        check(c.detail.layouts.get(1).equals("6 kan."));
        MediaInfo file=new MediaInfo();
        file.embedded=true;file.fromTitle=true;
        file.audio.addAll(b.detail.audio);file.codecs.addAll(b.detail.codecs);file.layouts.addAll(b.detail.layouts);
        a.describe(a.detail,file,true,false,false);
        Copies.group(Arrays.asList(a,b),true,true);
        check(a.name.equals("🔵 FastShare / 🟠 Webshare · 1080p · H.264")&&a.label.startsWith("🎧 🇸🇰 SK AC-3 2.0 · 🇬🇧 EN AC-3 5.1\n"));
        check(a.label.endsWith("24 fps\n"+TITLE));
        check(c.fusionName.equals("🟢 NAPOSLEDY · 🟠 Webshare / 🔵 FastShare · 📺 [1080p · H.264]"));
        check(!a.label.contains("FastShare")&&!a.name.contains("📺")&&!a.name.contains("NAPOSLEDY"));
        check(Copies.group(Arrays.asList(b,pick(true,"5",SIZE+1,5804,""),pick(true,"6",SIZE,5805,"")),false,false).size()==3);
        Pick different=pick(true,"7",SIZE,5804,"");
        different.detail.audio.set(1,"CZ");
        check(Copies.group(Arrays.asList(b,different),false,false).size()==2);
        different.detail.audio.set(1,"EN");different.detail.video="HEVC";
        check(Copies.group(Arrays.asList(b,different),false,false).size()==2);
        List<Pick> many=new ArrayList<>();
        for(int i=0;i<14;i++)many.add(pick(true,"a"+i,SIZE,0,""));
        Pick separate=pick(true,"b",SIZE+1,0,"");
        many.add(separate);
        List<Pick> limited=Cards.unique(many);
        check(limited.size()==12&&limited.contains(separate)&&Copies.group(limited,false,false).size()==2);
        String h=String.join("",Collections.nCopies(64,"a"));
        check(Copies.group(Arrays.asList(b,pick(true,"8",SIZE,5804,h),pick(true,"9",SIZE,5804,h.replace('a','b'))),false,false).size()==2);
    }
}
