package sk.fsd.v11;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;
import org.json.*;

final class Cards {
    static final Pattern YEAR=Pattern.compile("(?<![0-9])(?:19[2-9][0-9]|20[0-3][0-9])(?![0-9])");
    static final Pattern EP=Pattern.compile("(?<![a-z0-9])(?:s(\\d{1,2}) *e *(\\d{1,3})|(\\d{1,2}) *x *(\\d{1,3}))(?![0-9])");
    static final Pattern VIDEO=Pattern.compile("(?i).+\\.(mp4|mkv|avi|m4v|mov|webm|ts|wmv|mpg|mpeg)$");
    static final Pattern MARKS=Pattern.compile("\\p{M}+"),DELIMS=Pattern.compile("[^\\p{L}0-9]+");
    static final Pattern RES=Pattern.compile("^(?:[0-9]{2,5}[x×])?([0-9]{3,4})(?:p| px)?$");
    static String norm(String text){
        return DELIMS.matcher(MARKS.matcher(Normalizer.normalize(text,Normalizer.Form.NFD))
            .replaceAll("").toLowerCase(Locale.ROOT)).replaceAll(" ").trim();
    }
    static String encode(String name,Integer year,Integer season,Integer episode){
        return encode(name,year,season,episode,null);
    }
    static String encode(String name,Integer year,Integer season,Integer episode,Integer minutes){
        return encode(name,year,season,episode,minutes,0,null,null);
    }
    static String encode(String name,Integer year,Integer season,Integer episode,Integer minutes,int id,String episodeName,Long date){
        return encode(name,year,season,episode,minutes,id,episodeName,date,-1);
    }
    static String encode(String name,Integer year,Integer season,Integer episode,Integer minutes,int id,String episodeName,Long date,long titleMs){
        if(name==null||name.trim().isEmpty()||name.length()>140)return "FSD14:";
        if((season==null)!=(episode==null))return "FSD14:";
        int airYear=0;
        if(date!=null&&date>0){
            Calendar cal=Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            cal.setTimeInMillis(date);airYear=cal.get(Calendar.YEAR);
        }
        if(episodeName==null||episodeName.length()>150)episodeName="";
        return "FSD14:"+new JSONArray().put(name).put(year==null?0:year.intValue())
            .put(season==null?-1:season.intValue()).put(episode==null?-1:episode.intValue()).put(minutes==null?0:minutes.intValue()).put(0).put(id).put(episodeName).put(airYear).put(titleMs);
    }
    static final class Target {
        final String title,key;
        final long titleMs;
        String recent="";
        final int year,season,episode,minutes,id,airYear;
        final Map<String,String> names=new LinkedHashMap<>();
        final Map<String,Set<Integer>> totals=new HashMap<>();
        final Set<String> episodeNames=new LinkedHashSet<>();
        void alias(String title){
            if(title==null||title.length()>140)return;
            String k=norm(title);
            if(!k.isEmpty()&&!names.containsKey(k)&&names.size()<5)names.put(k,title.trim());
        }
        void episodeName(String name){
            if(name==null||name.length()>150)return;
            String k=norm(name);
            if(k.length()>=3&&!k.matches("(?:episode|epizoda|diel|cast) [0-9]+"))episodeNames.add(k);
        }
        Target(String data)throws Exception{
            if(!data.startsWith("FSD14:")||data.length()>1024)throw new IllegalArgumentException();
            JSONArray a=new JSONArray(data.substring(6));
            title=a.getString(0).trim();key=norm(title);year=a.getInt(1);minutes=a.optInt(4,0);
            season=a.getInt(2);episode=a.getInt(3);
            // Position 5 is reserved for old V11.6 cards.
            id=a.optInt(6,0);airYear=a.optInt(8,0);titleMs=a.optLong(9,-1);
            alias(title);episodeName(a.optString(7,""));
            if(episode<0)alias(EpisodeEdit.alternate(title));
            else {
                // SK/CZ releases often spell an ampersand as a conjunction.
                if(title.contains("&"))alias(title.replaceAll("(?<=\\p{L}) *& *(?=\\p{L})"," a "));
                AnimatedBean.aliases(this);
            }
            if(key.isEmpty()||title.length()>140||season< -1||episode< -1||(season<0)!=(episode<0))
                throw new IllegalArgumentException();
        }
        String query(){return query(title);}
        String query(String name){
            return episode<0?name:name+String.format(Locale.ROOT," S%02dE%02d",season,episode);
        }
    }
    static final class Pick {
        final Fast.Video video;
        int quality; final int base;
        Target wsTarget;String wsStem;boolean needsDuration;
        final String page,ext;
        final MediaInfo hint;
        MediaInfo detail,index;
        long duration(){return video.seconds>0?video.seconds:detail==null?0:detail.seconds;}
        String copyName(){return norm(video.title.replace("+"," plus "));}
        final Set<String> providers=new LinkedHashSet<>();
        String name,label,episode="";
        int languageRank,soundRank,sourceRank;
        boolean hidden,last;
        Pick(Fast.Video v,int height,int points,String slug,String rest){
            video=v;quality=height;base=points;
            providers.add(v.provider);
            ext=v.title.substring(v.title.lastIndexOf('.')+1).toUpperCase(Locale.ROOT);
            hint=MediaInfo.hints(rest);
            if(hint.hdr.equals("HDR10")&&MediaInfo.dynamicRange(v.title.toLowerCase(Locale.ROOT)).equals("HDR10+"))
                hint.hdr="HDR10+";
            String id=v.url.substring(v.url.lastIndexOf('=')+1);
            page=v.webshare()?"ws:"+v.url:slug.matches("[a-zA-Z0-9._-]{1,290}")&&!slug.startsWith(".")?
                "https://fastshare.cloud/"+id+"/"+slug:"";
            // Only the language hints affect ranking before the final metadata pass.
            rankLanguage(hint.audio);
        }
        private String rankLanguage(List<String> audio){
            String preferred=audio.contains("SK")?"SK":audio.contains("CZ")?"CZ":audio.contains("EN")?"EN":"";
            languageRank=preferred.equals("SK")?3:preferred.equals("CZ")?2:preferred.equals("EN")?1:0;
            return preferred;
        }
        void describe(MediaInfo web,MediaInfo file,boolean filter,boolean codecs,boolean original){
            if(web==null)web=new MediaInfo();
            boolean indexed=file!=null&&file.embedded;
            detail=web;index=indexed?file:null;
            boolean reported=!web.audio.isEmpty();
            MediaInfo chosen=indexed?file:reported?web:hint;
            List<String> audio=chosen.audio;
            boolean fromName=!indexed&&!reported;
            boolean ambiguous=audio.contains("?")||chosen.fromTitle;
            boolean conflict=(reported&&!Language.hide(web.audio,true))||
                (!hint.audio.isEmpty()&&!Language.hide(hint.audio,true));
            hidden=filter&&indexed&&!conflict&&!ambiguous&&Language.hide(audio,indexed);
            if(indexed)audio=CardText.languages(file,web);
            String preferred=rankLanguage(audio);
            sourceRank=fromName?0:ambiguous?1:indexed?3:2;
            soundRank=0;
            for(int i=0;i<audio.size();i++){
                if(!preferred.isEmpty()&&!preferred.equals(audio.get(i)))continue;
                String layout=i<chosen.layouts.size()?chosen.layouts.get(i):audio.size()==1?chosen.layout:"";
                String codec=i<chosen.codecs.size()?chosen.codecs.get(i):audio.size()==1?chosen.sound:"";
                int channels=layout.startsWith("7.1")||layout.startsWith("8 ")?8:
                    layout.startsWith("5.1")||layout.startsWith("6 ")?6:layout.equals("2.0")?2:layout.equals("1.0")?1:0;
                int format=codec.equals("TrueHD")||codec.equals("FLAC")?3:
                    codec.equals("DTS")||codec.equals("E-AC-3")?2:codec.isEmpty()?0:1;
                soundRank=Math.max(soundRank,channels*10+format);
            }
            if(!hidden)CardText.render(this,web,indexed?file:null,codecs,original);
        }
        double rate(){return duration()<=0?0:video.bytes/(double)duration();}
    }
    // A year or an exact runtime promotes a film above uncertain yearless matches.
    // Once verified, language wins over cosmetic differences in release naming.
    static final Comparator<Pick> ORDER=Comparator
        .comparingInt((Pick p)->p.last?1:0)
        .thenComparingInt(p->p.needsDuration?0:1)
        .thenComparingInt(p->p.episode.isEmpty()&&p.base<55?0:1)
        .thenComparingInt(p->p.languageRank)
        .thenComparingInt(p->p.quality)
        .thenComparingInt(p->p.soundRank)
        .thenComparingInt(p->p.base)
        .thenComparingInt(p->p.sourceRank)
        .thenComparingDouble(Pick::rate).reversed();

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

    static List<Pick> select(Target target,String raw)throws Exception{
        return select(target,Collections.singletonList(raw));
    }
    static List<Pick> select(Target target,List<String> pages)throws Exception{
        return select(target,pages,Collections.emptyList());
    }
    static List<Pick> select(Target target,List<String> pages,List<String> wsPages)throws Exception{
        AnimatedBean.aliases(target);
        List<Pick> result=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        if(target.episode>0)target.totals.clear();
        collectPages(target,pages,result,seen,false);
        collectPages(target,wsPages,result,seen,true);
        if(target.episode>=0)episodeLengths(result);
        result.sort(ORDER);
        return unique(result);
    }
    static void collectPages(Target target,List<String> pages,List<Pick> result,Set<String> seen,boolean ws){
        for(String raw:pages){
            JSONObject s;
            try{s=new JSONObject(raw).getJSONObject("search");}catch(JSONException malformed){continue;}
            JSONArray files=s.optJSONArray("file");
            if(files==null){files=new JSONArray();if(s.optJSONObject("file")!=null)files.put(s.optJSONObject("file"));}
            if(target.episode>0)EpisodeEdit.observe(target,files);
            collect(target,files,result,seen,ws);
        }
    }

    // Input is ranked, so playback always uses the first (including last-played) copy.
    static List<Pick> unique(List<Pick> ranked){
        List<Pick> selected=new ArrayList<>();
        Map<String,Pick> copies=new HashMap<>();
        Set<String> considered=new HashSet<>();
        List<Pick> deferred=new ArrayList<>();
        Pick uhd=null,firstWs=null,firstFast=null;
        for(Pick p:ranked){
            Fast.Video v=p.video;
            String key=null;
            if(!v.sha256.isEmpty()){
                key="sha256/"+v.bytes+"/"+v.sha256;
            }else if(v.seconds>0&&p.quality>0){
                // Metadata is only a same-provider heuristic. Keep language and edition tags.
                key="local/"+v.provider+"/"+v.bytes+"/"+v.seconds+"/"+p.quality+"/"+p.ext+"/"+p.copyName();
            }
            if(key!=null){
                Pick first=copies.putIfAbsent(key,p);
                if(first!=null){
                    first.providers.addAll(p.providers);
                    continue;
                }
            }
            if(p.video.webshare()){if(firstWs==null)firstWs=p;}
            else if(firstFast==null)firstFast=p;
            if(p.quality>=2160&&uhd==null)uhd=p;
            if(selected.size()<12){
                // Webshare often supplies duration only in the detail response.
                // Keep room for distinct releases before inspecting possible repeats.
                if(v.seconds<=0&&!considered.add(v.provider+"/"+v.bytes+"/"+p.copyName())){
                    if(deferred.size()<12)deferred.add(p);
                }else selected.add(p);
            }
        }
        if(!deferred.isEmpty()&&selected.size()<12){
            selected.addAll(deferred.subList(0,Math.min(deferred.size(),12-selected.size())));
            selected.sort(ORDER);
        }
        if(uhd!=null&&selected.size()==12&&!selected.contains(uhd))selected.set(11,uhd);
        if(selected.size()==12&&firstWs!=null&&firstFast!=null){
            Pick missing=!selected.contains(firstWs)?firstWs:!selected.contains(firstFast)?firstFast:null;
            if(missing!=null){
                selected.set(selected.get(11)==uhd?10:11,missing);
                selected.sort(ORDER);
            }
        }
        return selected;
    }
    static void collect(Target target,JSONArray files,List<Pick> result,Set<String> seen,boolean ws){
        for(int i=0;i<files.length();i++){
            JSONObject f=files.optJSONObject(i);if(f==null)continue;
            String name=f.optString("filename","").replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
            String url=f.optString("download_url","");
            if(name.length()>300||!VIDEO.matcher(name).matches()||(ws?!Webshare.id(url):!Fast.allowed(url)))continue;

            JSONObject data=f.optJSONObject("data"),dur=f.optJSONObject("duration");
            long bytes=data==null?0:data.optLong("value",0),seconds=dur==null?0:dur.optLong("value",0);
            if(bytes<=0||bytes>1000000000000L||(!ws&&Fast.mislabeled(url,bytes,name)))continue;
            String id=ws?"ws:"+url:url.substring(url.lastIndexOf('=')+1);
            if(seen.contains(id)||seconds<0||seconds>604800)continue;
            String stem=norm(name.substring(0,name.lastIndexOf('.')));
            Match match=Match.file(target,name,stem,seconds);
            // A yearless film can only be offered after file_info confirms its runtime.
            boolean needsDuration=match==null&&ws&&seconds==0&&target.episode<0&&target.minutes>0;
            if(needsDuration)match=Match.identify(target,stem,60L*target.minutes);
            // Some listings omit runtime. Admit exact story names provisionally,
            // then require an independent length from file_info before display.
            if(match==null&&ws&&seconds==0&&target.episode>0&&target.minutes>0&&!EP.matcher(stem).find()){
                match=EpisodeEdit.story(target,stem,60L*target.minutes);
                needsDuration=match!=null;
            }
            if(match==null)continue;
            String res=f.optString("resolution","").replace("coded_","");
            Matcher m=RES.matcher(res);
            int height=m.matches()?Integer.parseInt(m.group(1)):0;
            if(height>0&&res.matches("[0-9]{2,5}[x×].*")){
                int width=Integer.parseInt(res.split("[x×]")[0]);
                if(width>=3800&&height>=1400)height=2160;
                else if(width>=1880&&height>=750&&height<=1080)height=1080;
                else if(width>=1260&&height>=500&&height<=720)height=720;
            }
            Pick pick=new Pick(new Fast.Video(name,url,bytes,seconds,ws?Webshare.NAME:"FastShare",f.optString("sha256","")),height,needsDuration?0:match.points,f.optString("url",""),match.rest);
            if(ws){pick.wsTarget=target;pick.wsStem=stem;pick.needsDuration=needsDuration;}
            if(target.episode>=0)pick.episode=String.format(Locale.ROOT,"S%02dE%02d",target.season,target.episode);
            if(match.part>0)pick.episode+=" · "+match.part+". príbeh z 2";
            pick.last=!target.recent.isEmpty()&&target.recent.equals(Recent.file(pick.video));
            seen.add(id);result.add(pick);
        }
    }
}
