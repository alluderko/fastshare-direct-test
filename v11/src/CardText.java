package sk.fsd.v11;
import java.util.*;
import static sk.fsd.v11.MediaInfo.row;

final class CardText {
    static String flag(String code){
        switch(code){
            case "SK":return "🇸🇰";
            case "CZ":return "🇨🇿";
            case "EN":return "🇬🇧";
            case "DE":return "🇩🇪";
            case "FR":return "🇫🇷";
            case "PL":return "🇵🇱";
            case "HU":return "🇭🇺";
            case "JA":return "🇯🇵";
            case "ES":return "🇪🇸";
            case "IT":return "🇮🇹";
            case "RU":return "🇷🇺";
            case "UA":return "🇺🇦";
            default:return code;
        }
    }
    static String layout(String s){
        return s.equals("6 kan.")?"≈5.1":s.equals("8 kan.")?"≈7.1":s;
    }
    static String audio(MediaInfo file,MediaInfo web,MediaInfo hint){
        if(file==null){
            boolean guess=web.audio.isEmpty();
            String langs=MediaInfo.languages(guess?hint.audio:web.audio,5);
            if(langs.isEmpty())langs="Jazyk neuvedený";
            else if(guess)langs+=" (názov)";
            // A single public layout must not be assigned to every language.
            return "🎧 "+row(langs,(web.sound+" "+layout(web.layout)).trim());
        }
        List<String> tracks=new ArrayList<>();
        boolean known=false;
        for(int i=0;i<file.audio.size();i++){
            String lang=file.audio.get(i);
            known|=!lang.equals("?");
            String codec=i<file.codecs.size()?file.codecs.get(i):"";
            String channels=i<file.layouts.size()?layout(file.layouts.get(i)):"";
            if(codec.equals("MP4A")||!file.sound.isEmpty())codec="";
            tracks.add((flag(lang)+" "+codec+" "+channels).trim().replace("  "," "));
        }
        String common=file.sound.equals("MP4A")?"":file.sound;
        String suffix=known?" ✓":"";
        if(!known&&!hint.audio.isEmpty())suffix+=" · "+MediaInfo.languages(hint.audio,3)+" (názov)";
        return "🎧 "+row(String.join(" · ",tracks)+suffix,common);
    }
    static void render(Cards.Pick p,MediaInfo web,MediaInfo file,boolean original){
        Fast.Video v=p.video;
        String codec=file!=null&&!file.video.isEmpty()?file.video:web.video;
        String quality=p.quality==2160?"4K":p.quality==4320?"8K":p.quality>0?p.quality+"p":"";
        p.name=row(p.episode,quality,codec,p.ext,web.fps);
        List<String> lines=new ArrayList<>();
        if(original)lines.add(v.title);
        lines.add(audio(file,web,p.hint));
        String size=String.format(Locale.ROOT,"%.2f GB",v.bytes/1e9).replace('.',',');
        String time=v.seconds>0?"⏱ "+((v.seconds+30)/60)+" min":"";
        String rate=v.bitrate().replace('.',',');
        if(rate.isEmpty())rate=web.rate;
        lines.add(row("📦 "+size,rate.isEmpty()?"":"⚡ "+rate,time));
        List<String> subs=file!=null?file.subs:web.subs;
        boolean guess=file==null&&subs.isEmpty()&&!web.hasSubs&&!p.hint.subs.isEmpty();
        if(guess)subs=p.hint.subs;
        String titles=!subs.isEmpty()?"Titulky "+MediaInfo.languages(subs,4)+(guess?" (názov)":""):
            file==null&&web.hasSubs?"Titulky áno":"";
        String extra=row(titles,p.rating);
        if(!extra.isEmpty())lines.add(extra);
        p.label=String.join("\n",lines);
    }
}
