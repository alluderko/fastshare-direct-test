package sk.fsd.v11;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class Cards {
    static final Pattern YEAR=Pattern.compile("(?<![0-9])(?:19[2-9][0-9]|20[0-3][0-9])(?![0-9])");
    static final Pattern EP=Pattern.compile("(?<![a-z0-9])(?:s(\\d{1,2}) *e *(\\d{1,3})|(\\d{1,2}) *x *(\\d{1,3}))(?![0-9])");
    static final Pattern VIDEO=Pattern.compile("(?i).+\\.(mp4|mkv|avi|m4v|mov|webm|ts|wmv|mpg|mpeg)$");
    static final Pattern SK=Pattern.compile(" (sk|slo|slk|slovensky|skcz|czsk|sken|ensk) ");
    static final Pattern CZ=Pattern.compile(" (cz|cs|cze|cesky|czen|engcz|czeng|encz) ");
    static String norm(String text){
        return Normalizer.normalize(text,Normalizer.Form.NFD).replaceAll("\\p{M}+","")
            .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}0-9]+"," ").trim();
    }
    static String encode(String name,Integer year,Integer season,Integer episode){
        return encode(name,year,season,episode,null);
    }
    static String encode(String name,Integer year,Integer season,Integer episode,Integer minutes){
        if(name==null||name.trim().isEmpty()||name.length()>140)return "FSD14:";
        if((season==null)!=(episode==null))return "FSD14:";
        return "FSD14:"+new JSONArray().put(name).put(year==null?0:year.intValue())
            .put(season==null?-1:season.intValue()).put(episode==null?-1:episode.intValue()).put(minutes==null?0:minutes.intValue());
    }
    static final class Target {
        final String title,key;
        final int year,season,episode,minutes;
        Target(String data)throws Exception{
            if(!data.startsWith("FSD14:")||data.length()>1024)throw new IllegalArgumentException();
            JSONArray a=new JSONArray(data.substring(6));
            title=a.getString(0).trim();key=norm(title);year=a.getInt(1);minutes=a.optInt(4,0);
            season=a.getInt(2);episode=a.getInt(3);
            if(key.isEmpty()||title.length()>140||season< -1||episode< -1||(season<0)!=(episode<0))
                throw new IllegalArgumentException();
        }
        String query(){
            return episode<0?title:title+String.format(Locale.ROOT," S%02dE%02d",season,episode);
        }
    }
    static final class Pick {
        final Fast.Video video;
        final int quality,score;
        final String label;
        Pick(Fast.Video v,int height,int points){
            video=v;quality=height;score=points;
            label=v.title+String.format(Locale.ROOT," · %.2f GB",v.bytes/1e9)
                +(v.seconds>0?" · "+(v.seconds/60)+" min":"");
        }
    }
    static List<Pick> select(Target target,String raw,boolean filter)throws Exception{
        JSONObject s=new JSONObject(raw).getJSONObject("search");
        JSONArray files=s.optJSONArray("file");
        if(files==null){files=new JSONArray();if(s.optJSONObject("file")!=null)files.put(s.optJSONObject("file"));}
        List<Pick> result=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        for(int i=0;i<files.length();i++){
            JSONObject f=files.optJSONObject(i);if(f==null)continue;
            String name=f.optString("filename","").replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
            String url=f.optString("download_url","");
            if(name.length()>300||!VIDEO.matcher(name).matches()||!Fast.allowed(url))continue;
            if(filter&&Language.exclusiveLabel(name))continue;
            JSONObject data=f.optJSONObject("data"),dur=f.optJSONObject("duration");
            long bytes=data==null?0:data.optLong("value",0),seconds=dur==null?0:dur.optLong("value",0);
            if(bytes<=0||bytes>1000000000000L)continue;
            String stem=" "+norm(name.substring(0,name.lastIndexOf('.')))+" ";
            String needle=" "+target.key+" ";
            int where=stem.indexOf(needle);
            if(where<0)continue;
            String rest=stem.substring(0,where)+" "+stem.substring(where+needle.length());
            Matcher ep=EP.matcher(rest);
            boolean has=ep.find();
            int score=0;
            if(target.episode>=0){
                if(!has)continue;
                int group=ep.group(1)==null?3:1;
                if(Integer.parseInt(ep.group(group))!=target.season||
                   Integer.parseInt(ep.group(group+1))!=target.episode)continue;
                if(ep.find())continue;
            }else{
                if(has||rest.matches(".* (?:s\\d{1,2}|e\\d{1,3}|s\\d{1,2}e\\d{1,3}) .*"))continue;
                String tail=stem.substring(where+needle.length());
                if(tail.matches("^(?:[2-9]|[1-9]\\d|ii|iii|iv|vi)(?: .*|$)"))continue;
                if(rest.matches(".* (?:trailer|ukazka|teaser|sample) .*"))continue;
                if(target.minutes>0&&seconds>0){
                    long diff=Math.abs(seconds-60L*target.minutes);
                    if(diff>Math.max(600L,target.minutes*11L))continue;
                    if(diff<=300)score+=16;
                }
                Matcher y=YEAR.matcher(rest);
                if(y.find()&&target.year>0){
                    if(Integer.parseInt(y.group())!=target.year)continue;
                    score+=100;
                }
            }
            String res=f.optString("resolution","").replace("coded_","");
            Matcher m=Pattern.compile("^(?:[0-9]{2,5}[x×])?([0-9]{3,4})(?:p| px)?$").matcher(res);
            int height=m.matches()?Integer.parseInt(m.group(1)):0;
            if(SK.matcher(rest).find())score+=30;
            else if(CZ.matcher(rest).find())score+=20;
            else if(rest.matches(".* (en|eng) .*"))score+=5;
            if(rest.matches(".* (tit|subs|titulky|cztitulky) .*")&&!rest.contains(" dabing "))score-=12;
            score+=height==1080?9:height>=2160?8:height>=720?6:0;
            if(seen.add(url))result.add(new Pick(new Fast.Video(name,url,bytes,seconds),height,score));
        }
        Collections.sort(result,(a,b)->Integer.compare(b.score,a.score));
        return result.subList(0,Math.min(result.size(),12));
    }
}
