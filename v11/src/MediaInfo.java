package sk.fsd.v11;
import java.util.*;
import java.util.regex.*;
import java.text.Normalizer;

// Parsed descriptions only. No raw HTML, account data or URLs in the UI.
final class MediaInfo {
    final List<String> audio=new ArrayList<>(), subs=new ArrayList<>();
    final List<String> codecs=new ArrayList<>(), layouts=new ArrayList<>();
    String video="",hdr="",sound="",layout="",fps="",rate="";
    int seconds,height; boolean unavailable;
    boolean embedded,hasSubs,fromTitle;
    static String plain(String s){
        return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);
    }
    static String lang(String input){
        String tag=plain(input.trim()).split("[-_]",2)[0];
        switch(tag){
            case "sk":case "slo":case "slk":case "slovak":case "slovensky":case "slovencina":return "SK";
            case "cs":case "cz":case "ces":case "cze":case "cesky":case "czech":case "cestina":return "CZ";
            case "eng":case "en":case "english":case "anglicky":return "EN";
            case "ru":case "rus":case "russian":case "rusky":return "RU";
            case "uk":case "ua":case "ukr":case "ukrainian":case "ukrajinsky":return "UA";
            case "hu":case "hun":case "madarsky":case "hungarian":return "HU";
            case "de":case "ger":case "deu":case "nemecky":case "german":return "DE";
            case "pl":case "pol":case "polsky":case "polish":return "PL";
            case "fr":case "fra":case "fre":case "francouzsky":case "francuzsky":case "french":return "FR";
            case "ja":case "jpn":case "japonsky":case "japanese":return "JA";
            case "es":case "spa":case "spanelsky":case "spanish":return "ES";
            case "it":case "ita":case "italsky":case "italian":return "IT";
            case "ko":case "kor":case "korejsky":return "KO";
            case "zh":case "zho":case "chi":case "cinsky":return "ZH";
            case "pt":case "por":case "portugalsky":return "PT";
            case "und":case "mul":case "zxx":case "ano":case "yes":case "ne":case "nez":return "?";
            default:return tag.matches("[a-z]{2,3}")?tag.toUpperCase(Locale.ROOT):"?";
        }
    }
    // Descriptions are free text. Never accept arbitrary short words as ISO tags here.
    static String trackName(String name){
        String value="?";
        for(String token:Cards.norm(name).split(" ")){
            if(!token.matches("sk|slk|slo|slovak|slovensky|slovencina|cs|cz|ces|cze|czech|cesky|cestina|en|eng|english|anglicky|rus|ru|russian|rusky|ua|ukr|ukrainian|ukrajinsky|deu|ger|german|fra|fre|french|ita|italian|spa|spanish|pol|polish|hun|hungarian|jpn|japanese"))continue;
            String code=lang(token);
            if(!value.equals("?")&&!value.equals(code))return "?";
            value=code;
        }
        return value;
    }
    static String codec(String input,boolean video){
        String s=input.toLowerCase(Locale.ROOT);
        if(video){
            if(s.contains("hevc")||s.contains("265")||s.contains("hev1")||s.contains("hvc1"))return "HEVC";
            if(s.contains("avc")||s.contains("264"))return "H.264";
            if(s.contains("av1")||s.contains("av01"))return "AV1";
            if(s.contains("vp9")||s.contains("vp09"))return "VP9";
            if(s.contains("mpeg-4")||s.contains("mp4v"))return "MPEG-4";
            if(s.contains("mpeg-2"))return "MPEG-2";
        }else{
            if(s.contains("truehd"))return "TrueHD";
            if(s.contains("e-ac-3")&&s.contains("(ac-3,"))return "AC-3 / E-AC-3";
            if(s.contains("e-ac-3")||s.contains("eac3")||s.contains("ec-3"))return "E-AC-3";
            if(s.contains("ac-3")||s.contains("ac3"))return "AC-3";
            if(s.contains("aac"))return "AAC";
            if(s.contains("mp4a"))return "MP4A";
            if(s.contains("dts"))return "DTS";
            if(s.contains("flac"))return "FLAC";
            if(s.contains("opus"))return "Opus";
            if(s.contains("mp3"))return "MP3";
            if(s.contains("vorbis"))return "Vorbis";
        }
        return "";
    }
    static String find(String s,String pattern){
        Matcher m=Pattern.compile(pattern).matcher(s);
        return m.find()?m.group(1).trim():"";
    }
    private static final Pattern DOLBY_VISION=Pattern.compile("\\b(?:dolby[ ._-]+vision|dovi|dv)\\b");
    private static final Pattern HDR10_PLUS=Pattern.compile("\\bhdr10(?:[ ._-]*\\+|[ ._-]*plus\\b)");
    private static final Pattern DYNAMIC_RANGE=Pattern.compile("\\b(hdr10|hlg|hdr|sdr)\\b");
    private static final Pattern RELEASE_CODEC=Pattern.compile("\\b(hevc|[xh] ?26[45]|avc|av0?1|vp0?9|mpeg [24])\\b");
    static String dynamicRange(String text){
        if(DOLBY_VISION.matcher(text).find())return "Dolby Vision";
        if(HDR10_PLUS.matcher(text).find())return "HDR10+";
        Matcher m=DYNAMIC_RANGE.matcher(text);
        return m.find()?m.group(1).toUpperCase(Locale.ROOT):"";
    }
    private static void languages(List<String> list,String s){
        if(!s.isEmpty())for(String token:s.split("[,;/|+]",-1)){
            if(list.size()>=48){list.add("?");break;}
            list.add(lang(token));
        }
    }
    static MediaInfo parse(String html){
        MediaInfo info=new MediaInfo();
        int i=html.indexOf("vf-resdur\"");
        if(i<0)i=html.indexOf("Audio stopy:");
        if(i<0)return info;
        String s=html.substring(i,Math.min(html.length(),i+4500));
        s=plain(s.replaceAll("(?i)<(?:br\\s*/?|/div)>","\n").replaceAll("<[^>]{1,400}>","")
            .replace("&nbsp;"," ").replace("&#160;"," ").replaceAll("[ \\t]+"," "));
        languages(info.audio,find(s,"audio stopy: *([^\\n]{1,480})"));
        String subs=find(s,"titulky: *([^\\n]{1,480})");
        info.hasSubs=subs.equals("ano")||subs.equals("yes");
        if(!info.hasSubs&&!subs.equals("ne"))languages(info.subs,subs);
        int start=s.indexOf("video:"),split=s.indexOf("audio:");
        String v=start<0?"":s.substring(start,split>start?split:s.length());
        String a=split<0?"":s.substring(split);
        info.video=codec(find(v,"kodek: *([^\\n]{1,160})"),true);
        info.hdr=dynamicRange(find(v,"(?:format hdr|hdr format|hdr|dynamic range): *([^\\n]{1,160})"));
        info.sound=codec(find(a,"kodek: *([^\\n]{1,160})"),false);
        String fps=find(v,"(?:pocet snimku za vterinu|fps): *(\\d{1,3}(?:[.,]\\d{1,3})?)");
        if(!fps.isEmpty())info.fps=fps.replace('.',',')+" fps";
        String rate=find(v,"bitrate: *(\\d{2,6}) kbps");
        if(!rate.isEmpty())info.rate=String.format(Locale.ROOT,"%.1f Mb/s",Integer.parseInt(rate)/1000d).replace('.',',');
        String layer=find(a,"layout: *(stereo|mono|[1-9]\\.[01])");
        if(!layer.isEmpty())info.layout=layer.equals("stereo")?"2.0":layer.equals("mono")?"1.0":layer;
        else info.layout=channels(find(a,"pocet kanalu: *(\\d{1,2})"));
        return info;
    }
    static String channels(String n){return n.equals("1")?"1.0":n.equals("2")?"2.0":n.isEmpty()||n.equals("0")?"":n+" kan.";}
    static MediaInfo hints(String title){
        MediaInfo info=new MediaInfo();
        String s=Cards.norm(title.replaceFirst("\\.[a-zA-Z0-9]{2,4}$","")).replaceAll("\\b(cz|sk|cs|en|eng)(tit(?:ulky)?|subs?|dab(?:ing)?)\\b","$1 $2");
        s=s.replaceAll("\\b(cz|sk|en|eng)(cz|sk|en|eng)\\b","$1 $2");
        Matcher video=RELEASE_CODEC.matcher(s);
        if(video.find()){
            String tag=video.group(1);
            info.video=codec(tag.startsWith("mpeg ") ? tag.replace(' ','-') : tag.replace(" ",""),true);
        }
        info.hdr=dynamicRange(s);
        String[] parts=s.split(" ");
        for(int i=0;i<parts.length;i++){
            if(!parts[i].matches("cz|cs|ces|sk|slk|slo|en|eng|de|ger|hu|pl|ru|rus|ua|ukr|cesky|slovensky|anglicky"))continue;
            String code=lang(parts[i]);
            boolean sub=(i+1<parts.length&&parts[i+1].matches("tit|titulky|subs?|titulki"))||
                (i>0&&parts[i-1].matches("titulky|subs?")&&(i<2||!parts[i-2].matches("sk|cz|cs|en|eng")));
            List<String> add=sub?info.subs:info.audio;
            if(!add.contains(code))add.add(code);
        }
        return info;
    }
    boolean useful(){return !audio.isEmpty()||!subs.isEmpty()||hasSubs||!video.isEmpty()||!sound.isEmpty();}
    static String languages(List<String> codes,int cap){
        Set<String> unique=new LinkedHashSet<>(codes);
        List<String> shown=new ArrayList<>();
        for(String code:new String[]{"SK","CZ","EN"})if(unique.remove(code))shown.add(code);
        shown.addAll(unique);
        int n=shown.size();
        return String.join(" / ",shown.subList(0,Math.min(n,cap)))+(n>cap?" +"+(n-cap):"");
    }
    static String row(String... items){
        List<String> text=new ArrayList<>();
        for(String s:items)if(s!=null&&!s.isEmpty())text.add(s);
        return String.join(" · ",text);
    }
}
