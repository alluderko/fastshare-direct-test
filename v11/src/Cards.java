package sk.fsd.v11;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class Cards {
    static final Pattern YEAR=Pattern.compile("(?<![0-9])(?:19[2-9][0-9]|20[0-3][0-9])(?![0-9])");
    static final Pattern EP=Pattern.compile("(?<![a-z0-9])(?:s(\\d{1,2}) *e *(\\d{1,3})|(\\d{1,2}) *x *(\\d{1,3}))(?![0-9])");
    static final Pattern VIDEO=Pattern.compile("(?i).+\\.(mp4|mkv|avi|m4v|mov|webm|ts|wmv|mpg|mpeg)$");
    static String norm(String text){
        return Normalizer.normalize(text,Normalizer.Form.NFD).replaceAll("\\p{M}+","")
            .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}0-9]+"," ").trim();
    }
    static String encode(String name,Integer year,Integer season,Integer episode){
        return encode(name,year,season,episode,null);
    }
    static String encode(String name,Integer year,Integer season,Integer episode,Integer minutes){
        return encode(name,year,season,episode,minutes,0);
    }
    static String encode(String name,Integer year,Integer season,Integer episode,Integer minutes,double tmdb){
        if(name==null||name.trim().isEmpty()||name.length()>140)return "FSD14:";
        if((season==null)!=(episode==null))return "FSD14:";
        return "FSD14:"+new JSONArray().put(name).put(year==null?0:year.intValue())
            .put(season==null?-1:season.intValue()).put(episode==null?-1:episode.intValue()).put(minutes==null?0:minutes.intValue()).put(tmdb>0&&tmdb<=10?(int)Math.round(tmdb*10):0);
    }
    static final class Target {
        final String title,key,rating;
        final int year,season,episode,minutes;
        Target(String data)throws Exception{
            if(!data.startsWith("FSD14:")||data.length()>1024)throw new IllegalArgumentException();
            JSONArray a=new JSONArray(data.substring(6));
            title=a.getString(0).trim();key=norm(title);year=a.getInt(1);minutes=a.optInt(4,0);
            int points=a.optInt(5,0);
            rating=points>0&&points<=100?"⭐ TMDB "+(points/10)+","+(points%10)+"/10":"";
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
        final int quality,base;
        final String page,ext;
        final MediaInfo hint;
        String name,label,episode="",rating="";
        int score;
        boolean hidden;
        Pick(Fast.Video v,int height,int points,String slug,String rest){
            video=v;quality=height;base=points;
            ext=v.title.substring(v.title.lastIndexOf('.')+1).toUpperCase(Locale.ROOT);
            hint=MediaInfo.hints(rest);
            String id=v.url.substring(v.url.lastIndexOf('=')+1);
            page=slug.matches("[a-zA-Z0-9._-]{1,290}")&&!slug.startsWith(".")?
                "https://fastshare.cloud/"+id+"/"+slug:"";
            describe(null,null,false,false);
        }
        void describe(MediaInfo web,MediaInfo file,boolean filter,boolean original){
            if(web==null)web=new MediaInfo();
            boolean indexed=file!=null&&file.embedded;
            boolean reported=!web.audio.isEmpty();
            MediaInfo chosen=indexed?file:reported?web:hint;
            List<String> audio=chosen.audio;
            boolean fromName=!indexed&&!reported;
            boolean ambiguous=audio.contains("?");
            boolean conflict=!indexed&&reported&&!hint.audio.isEmpty()&&!Language.hide(hint.audio,true);
            hidden=filter&&((!fromName&&!conflict&&Language.hide(audio,true))||
                (fromName&&Language.exclusiveLabel(video.title)));
            CardText.render(this,web,indexed?file:null,original);
            int language=audio.contains("SK")?46:audio.contains("CZ")?34:audio.contains("EN")?12:0;
            score=base+language+(fromName?0:ambiguous?1:indexed?21:15);
        }
    }

    static boolean tags(String text,int year){
        if(text.isEmpty())return true;
        for(String token:text.split(" ")){
            if(token.matches("hd|uhd|fullhd|4k|cz|sk|cs|en|dabing|dual|multi|1080p|720p|2160p|web|dl|webrip|bluray|hdtv"))continue;
            if(year!=0&&YEAR.matcher(token).matches()&&(year<0||Integer.toString(year).equals(token)))continue;
            return false;
        }
        return true;
    }

    // Only trim outliers when several distinct releases agree on episode length.
    static void episodeLengths(List<Pick> list){
        Map<Long,Long> lengths=new HashMap<>();
        for(Pick p:list)if(p.video.seconds>0)lengths.put(p.video.bytes,p.video.seconds);
        if(lengths.size()<5)return;
        List<Long> times=new ArrayList<>(lengths.values());
        Collections.sort(times);
        long mid=times.get(times.size()/2);
        int agree=0;
        for(long time:times)if(Math.abs(time-mid)<=mid*0.06)agree++;
        if(agree*5>=times.size()*4)
            list.removeIf(p->p.video.seconds>0&&Math.abs(p.video.seconds-mid)>Math.max(100,mid*0.09));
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

            JSONObject data=f.optJSONObject("data"),dur=f.optJSONObject("duration");
            long bytes=data==null?0:data.optLong("value",0),seconds=dur==null?0:dur.optLong("value",0);
            if(bytes<=0||bytes>1000000000000L)continue;
            String stem=" "+norm(name.substring(0,name.lastIndexOf('.')))+" ";
            String needle=" "+target.key+" ";
            int where=stem.indexOf(needle);
            if(where<0)continue;
            if(target.key.length()<=3&&where>0&&stem.indexOf(needle,where+1)<0&&
               !stem.substring(0,where).trim().matches("(?:[0-9]{1,3}|hd|uhd|4k|cz|sk|1080p|720p)"))continue;
            String rest=stem.substring(0,where)+" "+stem.substring(where+needle.length());
            Matcher ep=EP.matcher(rest);
            boolean has=ep.find();
            int score=0;
            if(target.episode>=0){
                Matcher marker=EP.matcher(stem);
                marker.region(where+needle.length()-1,stem.length());
                if(!marker.find())continue;
                int group=marker.group(1)==null?3:1;
                if(Integer.parseInt(marker.group(group))!=target.season||
                   Integer.parseInt(marker.group(group+1))!=target.episode)continue;
                String prefix=stem.substring(0,where).trim();
                String afterTitle=stem.substring(where+needle.length()-1,marker.start()).trim();
                if(!tags(prefix,0)||!tags(afterTitle,target.year==0?-1:target.year))continue;
                String tail=stem.substring(marker.end()).trim();
                if(marker.find()||tail.matches("^(?:(?:e|x|ep|episode) *[0-9]{1,3}|[0-9]{1,3})(?: .*|$)")||
                   tail.matches(".*\\b(?:s\\d{1,2}|e\\d{1,3}|sample|trailer|teaser|bonus|ukazka)\\b.*"))continue;
                if(target.year>0&&YEAR.matcher(afterTitle).find())score+=25;
                score+=90;
            }else{
                if(has||rest.matches(".* (?:s\\d{1,2}|e\\d{1,3}|s\\d{1,2}e\\d{1,3}) .*"))continue;
                String tail=stem.substring(where+needle.length());
                if(rest.matches(".*\\b(?:cam|camrip|hdcam|telesync|hdts|hdcamrip|screener|dvdscr|tsrip)\\b.*"))continue;
                if(tail.matches("^(?:[2-9]|[1-9]\\d|ii|iii|iv|v|vi|vii|viii|ix|x)(?: .*|$)"))continue;
                if(rest.matches(".* (?:trailer|ukazka|teaser|sample|bonus|making of|behind the scenes|soundtrack|videoklip|featurette|concert|hollywood bowl) .*"))continue;
                if(rest.matches(".* (?:part|cast|diel|vol|volume|dil) (?:[2-9]|ii|iii|iv|v) .*"))continue;
                if(target.minutes>0&&seconds>0){
                    long diff=Math.abs(seconds-60L*target.minutes);
                    if(diff>Math.max(360L,target.minutes*7L))continue;
                    if(diff<=300)score+=24;
                }
                Matcher y=YEAR.matcher(rest.replaceAll("\\b[0-9]{3,4} *x *[0-9]{3,4}\\b"," "));
                if(y.find()&&target.year>0){
                    if(Integer.parseInt(y.group())!=target.year)continue;
                    while(y.find())if(Integer.parseInt(y.group())!=target.year){score=-1;break;}
                    if(score<0)continue;
                    score+=80;
                }else if(target.year>0){
                    if(target.key.length()<=3||seconds<=0||target.minutes<=0||Math.abs(seconds-60L*target.minutes)>300)continue;
                    // With no year, runtime alone cannot validate a title fragment.
                    if(!tags(stem.substring(0,where).trim(),0)||
                       !tail.matches("^(?:1 |i )?(?:[0-9]{3,4}p|cz|sk|en|cs|eng|czen|czsk|skcz|czdabing|dabing|dual|multi|hd|fullhd|4k|bluray|bdrip|webrip|web|x26[45]|h|hevc|dvd|dvdrip|animovany|anim|rozpravka|dab|audio|$)(?: .*|$)"))continue;
                    score+=44;
                }
            }
            String res=f.optString("resolution","").replace("coded_","");
            Matcher m=Pattern.compile("^(?:[0-9]{2,5}[x×])?([0-9]{3,4})(?:p| px)?$").matcher(res);
            int height=m.matches()?Integer.parseInt(m.group(1)):0;
            if(height>0&&res.matches("[0-9]{2,5}[x×].*")){
                int width=Integer.parseInt(res.split("[x×]")[0]);
                if(width>=3800&&height>=1400)height=2160;
                else if(width>=1880&&height>=750&&height<=1080)height=1080;
                else if(width>=1260&&height>=500&&height<=720)height=720;
            }
            score+=height==1080?10:height>=2160?11:height>=720?6:0;
            if(name.toLowerCase(Locale.ROOT).endsWith(".avi"))score-=8;
            Pick pick=new Pick(new Fast.Video(name,url,bytes,seconds),height,score,f.optString("url",""),rest);
            if(target.episode>=0)pick.episode=String.format(Locale.ROOT,"S%02dE%02d",target.season,target.episode);
            pick.rating=target.rating;
            if(filter&&Language.exclusiveLabel(name))continue;
            if(seen.add(url))result.add(pick);
        }
        if(target.episode>=0)episodeLengths(result);
        Collections.sort(result,(a,b)->Integer.compare(b.score,a.score));
        List<Pick> selected=new ArrayList<>();
        Set<String> copies=new HashSet<>();
        Pick uhd=null;
        for(Pick p:result){
            String key=p.video.bytes+"/"+p.video.seconds+"/"+p.quality+"/"+p.ext+"/"+norm(p.video.title);
            if(!copies.add(key))continue;
            if(p.quality>=2160&&uhd==null)uhd=p;
            if(selected.size()<12)selected.add(p);
        }
        if(uhd!=null&&selected.size()==12&&!selected.contains(uhd))selected.set(11,uhd);
        return selected;
    }
}
