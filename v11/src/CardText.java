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
    private static String tag(String lang){
        if(lang.equals("?"))return "Neznámy";
        String icon=flag(lang);
        return icon.equals(lang)?lang:icon+" "+lang;
    }
    private static String tags(List<String> codes){
        List<String> values=new ArrayList<>();
        for(String code:new LinkedHashSet<>(codes))values.add(tag(code));
        return String.join(" · ",values);
    }
    static String audio(MediaInfo file,MediaInfo web,MediaInfo hint,boolean showCodecs){
        boolean detailed=file!=null;
        MediaInfo tracks=detailed?file:web;
        List<String> langs=detailed?languages(file,web):web.audio;
        if(langs.isEmpty()||(!detailed&&tracks.layouts.isEmpty()&&tracks.codecs.isEmpty())){
            String label=langs.isEmpty()?(hint.audio.isEmpty()?"Neznámy":tags(hint.audio)+"*"):tags(langs);
            String format=((showCodecs?web.sound:"")+" "+web.layout).trim();
            return langs.size()==1?(label+" "+format).trim():row(label,format);
        }
        // Per-track API data and container tracks share one formatter. A count
        // alone cannot establish 5.1/7.1, even if the speaker count fits.
        int layoutIndex=detailed?compatible(file,web):-1;
        List<String> rows=new ArrayList<>();
        for(int i=0;i<langs.size();i++){
            String codec=i<tracks.codecs.size()?tracks.codecs.get(i):"";
            String channels=i<tracks.layouts.size()?tracks.layouts.get(i):"";
            if(i==layoutIndex)channels=web.layout;
            if(codec.isEmpty())codec=tracks.sound;
            if(codec.equals("MP4A"))codec="";
            if(codec.isEmpty()&&langs.size()==1)codec=web.sound;
            rows.add((tag(langs.get(i))+" "+(showCodecs?codec:"")+" "+channels).trim().replace("  "," "));
        }
        if(langs.contains("?")){
            boolean guess=web.audio.isEmpty()||!detailed;
            List<String> extra=new ArrayList<>(guess?hint.audio:web.audio);
            extra.removeAll(langs);
            if(!extra.isEmpty())rows.add(tags(extra)+(guess?"*":""));
        }
        return String.join(" · ",rows);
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
        String rate=v.bitrate(seconds).replace('.',',');
        if(rate.isEmpty())rate=web.rate;
        List<String> subs=file!=null&&(file.embedded||!file.subs.isEmpty())?languagesForSubs(file,web):web.subs;
        boolean guess=file==null&&subs.isEmpty()&&!web.hasSubs&&!p.hint.subs.isEmpty();
        if(guess)subs=p.hint.subs;
        String titles=!subs.isEmpty()?"Titulky "+MediaInfo.languages(subs,4)+(guess?"*":""):
            (file==null||!file.embedded)&&web.hasSubs?"Titulky áno":"";
        // Use the playback order from Copies, including the last-played provider.
        List<String> services=new ArrayList<>();
        for(String service:p.providers){
            String mark=service.equals("FastShare")?"🔵 ":service.equals("Webshare")?"🟠 ":"";
            services.add(mark+service);
        }
        String header=row(p.last?"🟢 NAPOSLEDY":"",p.episode,String.join(" / ",services));
        p.name=row(header,picture.isEmpty()?p.ext:picture);
        // Only this format triggers the original NuvioCine Fusion badge pack.
        p.fusionName=row(header,picture.isEmpty()?p.ext:"📺 ["+picture+"]");
        p.label="🎧 "+sound+"\n"+(titles.isEmpty()?"":titles+"\n")+row("📦 "+size,rate.isEmpty()?"":"⚡ "+rate,time.isEmpty()?"":"⏱ "+time,picture.isEmpty()?"":p.ext,web.fps)
            +(original?"\n"+v.title:"");
    }
    static List<String> languagesForSubs(MediaInfo file,MediaInfo web){
        if(!file.subs.contains("?")||web.subs.isEmpty())return file.subs;
        List<String> all=new ArrayList<>(file.subs);
        for(String code:web.subs)if(!all.contains(code))all.add(code);
        return all;
    }
}
