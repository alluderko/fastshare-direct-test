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
    // Match the multiset, never assume that the site preserves track order.
    static List<String> languages(MediaInfo file,MediaInfo web){
        List<String> a=file.audio;
        int missing=a.indexOf("?");
        if(missing<0||missing!=a.lastIndexOf("?")||web.audio.size()!=a.size()||web.audio.contains("?"))return a;
        List<String> rest=new ArrayList<>(web.audio);
        for(String code:a)if(!code.equals("?")&&!rest.remove(code))return a;
        List<String> result=new ArrayList<>(a);
        result.set(missing,rest.get(0));
        return result;
    }
    static int compatible(MediaInfo file,MediaInfo web){
        if(!web.layout.matches("[1-9]\\.[01]"))return -1;
        String count=(web.layout.charAt(0)-'0'+web.layout.charAt(2)-'0')+" kan.";
        int match=-1;
        for(int i=0;i<file.audio.size();i++){
            String codec=i<file.codecs.size()?file.codecs.get(i):"";
            if(!web.sound.isEmpty()&&!codec.isEmpty()&&!codec.equals("MP4A")&&!web.sound.equals(codec))continue;
            String layout=i<file.layouts.size()?file.layouts.get(i):"";
            if(!layout.isEmpty()&&!layout.equals(count)&&!layout.equals(web.layout))continue;
            if(match>=0)return -1;
            match=i;
        }
        return match;
    }
    static String audio(MediaInfo file,MediaInfo web,MediaInfo hint,boolean showCodecs){
        if(file==null&&!web.audio.isEmpty()&&web.layouts.size()==web.audio.size()&&web.codecs.size()==web.audio.size()){
            List<String> rows=new ArrayList<>();
            for(int i=0;i<web.audio.size();i++){
                String code=web.audio.get(i);
                rows.add((("?".equals(code)?"Neznámy":code)+" "+(showCodecs?web.codecs.get(i):"")+" "+web.layouts.get(i)).trim().replace("  "," "));
            }
            String hints=web.audio.contains("?")&&!hint.audio.isEmpty()?" · "+MediaInfo.languages(hint.audio,3)+" (názov)":"";
            return String.join(" · ",rows)+hints;
        }
        if(file==null){
            boolean guess=web.audio.isEmpty();
            String langs=MediaInfo.languages(guess?hint.audio:web.audio,5);
            if(langs.isEmpty())langs="Jazyk neuvedený";
            else if(guess)langs+=" (názov)";
            String format=((showCodecs?web.sound:"")+" "+web.layout).trim();
            return web.audio.size()==1?(langs+" "+format).trim():row(langs,format);
        }
        List<String> tracks=new ArrayList<>(),langs=languages(file,web);
        int layoutIndex=compatible(file,web);
        for(int i=0;i<langs.size();i++){
            String lang=langs.get(i);
            String codec=i<file.codecs.size()?file.codecs.get(i):"";
            String channels=i<file.layouts.size()?file.layouts.get(i):"";
            if(i==layoutIndex)channels=web.layout;
            if(codec.isEmpty())codec=file.sound;
            if(codec.equals("MP4A"))codec="";
            if(codec.isEmpty()&&langs.size()==1)codec=web.sound;
            if(!showCodecs)codec="";
            String graphic=flag(lang);
            String tag=lang.equals("?")?"Neznámy":graphic.equals(lang)?lang:graphic+" "+lang;
            tracks.add((tag+" "+codec+" "+channels).trim().replace("  "," ")+
                (lang.equals(file.audio.get(i))?"":" (web)"));
        }
        String suffix=file.fromTitle?" (názov stopy)":!file.audio.contains("?")?" ✓":"";
        if(langs.contains("?")){
            List<String> extra=new ArrayList<>(web.audio);
            extra.removeAll(langs);
            if(!extra.isEmpty())suffix+=" · "+MediaInfo.languages(extra,4)+" (web)";
            else if(web.audio.isEmpty()&&!hint.audio.isEmpty())suffix+=" · "+MediaInfo.languages(hint.audio,3)+" (názov)";
        }
        return String.join(" · ",tracks)+suffix;
    }
    static void render(Cards.Pick p,MediaInfo web,MediaInfo file,boolean codecs,boolean original){
        Fast.Video v=p.video;
        String codec=file!=null&&!file.video.isEmpty()?file.video:!web.video.isEmpty()?web.video:p.hint.video;
        String hdr=!web.hdr.isEmpty()?web.hdr:p.hint.hdr;
        String quality=p.quality==2160?"4K":p.quality==4320?"8K":p.quality>0?p.quality+"p":"";
        String picture=row(quality,hdr,codec);
        String sound=audio(file,web,p.hint,codecs);
        String size=String.format(Locale.ROOT,"%.2f GB",v.bytes/1e9).replace('.',',');
        long seconds=v.seconds>0?v.seconds:web.seconds;
        String time=seconds>0?((seconds+30)/60)+" min":"";
        String rate=v.bitrate().replace('.',',');
        if(rate.isEmpty())rate=web.rate;
        List<String> subs=file!=null?languagesForSubs(file,web):web.subs;
        boolean guess=file==null&&subs.isEmpty()&&!web.hasSubs&&!p.hint.subs.isEmpty();
        if(guess)subs=p.hint.subs;
        String titles=!subs.isEmpty()?"Titulky "+MediaInfo.languages(subs,4)+(guess?" (názov)":""):
            file==null&&web.hasSubs?"Titulky áno":"";
        // Nuvio's Fusion rules match this segment and can place the graphics above the text.
        p.name=row(p.last?"▶ Naposledy":"",p.episode,sound,picture.isEmpty()?"":"📺 ["+picture+"]");
        p.label=(titles.isEmpty()?"":titles+"\n")+row(size,rate,time,p.ext,web.fps,String.join(" / ",p.providers))
            +(original?"\n"+v.title:"");
    }
    static List<String> languagesForSubs(MediaInfo file,MediaInfo web){
        if(!file.subs.contains("?")||web.subs.isEmpty())return file.subs;
        List<String> all=new ArrayList<>(file.subs);
        for(String code:web.subs)if(!all.contains(code))all.add(code);
        return all;
    }
}
