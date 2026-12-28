package sk.fsd.v11;
import java.util.*;
import java.util.regex.*;
import static sk.fsd.v11.Cards.*;

// Broadcast edits. Keep punctuation until the episode boundary has been found.
final class EpisodeEdit {
    private static final String[] ROMAN={"","i","ii","iii","iv","v","vi","vii","viii","ix","x","xi","xii","xiii","xiv","xv","xvi","xvii","xviii","xix","xx"};
    static int number(String value){
        if(value.matches("[0-9]{1,2}"))return Integer.parseInt(value);
        return Arrays.asList(ROMAN).indexOf(value.toLowerCase(Locale.ROOT));
    }
    static String alternate(String name){
        int space=name.lastIndexOf(' ');
        if(space<1)return "";
        String token=name.substring(space+1);
        int n=number(token);
        if(n<2||n>=ROMAN.length||token.startsWith("0"))return "";
        return name.substring(0,space+1)+(token.matches("[0-9]+")?ROMAN[n].toUpperCase(Locale.ROOT):Integer.toString(n));
    }
    private static final Pattern ANIMATION=Pattern.compile(" (?:the animated series|animated series|animated|animovany(?: serial)?|animovane pribehy)$");
    static String animationBase(Target t){
        if(t.season>0)for(String alias:t.names.keySet()){
            Matcher m=ANIMATION.matcher(alias);
            if(m.find()&&m.start()>=3)return alias.substring(0,m.start());
        }
        return "";
    }
    private static final Pattern INFO=Pattern.compile(" animovan[ay] (?:komedie |komedia |rodinny |dobrodruzny |fantasy |drama )+[a-z ]{2,40} (?:19|20)[0-9]{2} id [0-9]+$");
    // A bare upload number is not a season/episode identifier. Require a full
    // story title and a compatible single-episode runtime instead.
    static Match story(Target t,String stem,long seconds){
        if(t.season<=0||t.episode<=0||t.episodeNames.isEmpty()||t.minutes<=0||seconds<=0||
            Math.abs(seconds-60L*t.minutes)>Math.max(75,10L*t.minutes)||
            Match.BAD.matcher(stem).find()||Match.TV.matcher(stem).find()||Match.year(stem,t.year,t.airYear)<0)return null;
        String base=animationBase(t);
        String clean=INFO.matcher(stem).replaceFirst("");
        String head="";
        for(String alias:t.names.keySet()){
            if(alias.length()>head.length()&&clean.startsWith(alias+" ")&&
               (base.isEmpty()||!alias.equals(base)))head=alias;
        }
        if(!base.isEmpty()&&clean.startsWith(base+" ")){
            String shortTitle=base+" animovany";
            if(clean.startsWith(shortTitle+" ")&&head.length()<shortTitle.length())head=shortTitle;
            if(head.isEmpty()&&clean.matches(".* animovany(?: by [a-z0-9]+)?$")){
                head=base;clean=clean.replaceFirst(" animovany(?: by [a-z0-9]+)?$","");
            }
        }
        if(head.isEmpty()||clean.length()<=head.length())return null;
        String tail=clean.substring(head.length()+1).replaceFirst("^[0-9]{1,3} +","");
        for(String story:t.episodeNames){
            if(story.length()<4||story.matches("[0-9 ]+")||Titles.conflict(t,story)||Titles.ambiguous(t,story))continue;
            String name=story.replace(" s ","s ");
            if(tail.equals(story)||tail.equals(name))return new Match(55," ");
        }
        return null;
    }
    private static final Pattern EDIT=Pattern.compile(
        "(?i)^(.+?)[ ._–-]+(?:([ivx]{1,5}|[0-9]{1,2})[ ._]*[(]([0-9]{1,3})[)]|s([0-9]{1,2})e([0-9]{1,3})[-–]e?([0-9]{1,3}))(?:[ ._–-]+(.*))?$");
    private static final Pattern CUT=Pattern.compile(" +[-–] +| +/ +");
    private static final Pattern TECH=Pattern.compile("(?i) *[(\\[]?[0-9]{3,4}p(?:[ ._–-].*)?[)\\]]?$");
    // A repeated suffix on different episode numbers is evidence of a season
    // total. Repeated uploads of a single file are not independent evidence.
    private static final Pattern TOTAL=Pattern.compile("(?i)^(.+?)[ ._–-]+s([0-9]{1,2})e([0-9]{1,3})[-–]([0-9]{1,3})(?:[ ._–-].*)$");
    private static String key(Matcher m){return norm(m.group(1))+"/"+m.group(2)+"/"+m.group(4);}
    static void observe(Target t,org.json.JSONArray rows){
        for(int i=0;i<rows.length();i++){
            org.json.JSONObject row=rows.optJSONObject(i);
            if(row==null)continue;
            String name=row.optString("filename","");
            if(name.length()>300||name.indexOf('-')<0&&name.indexOf('–')<0||!VIDEO.matcher(name).matches())continue;
            Matcher m=TOTAL.matcher(name);
            if(!m.matches()||!t.names.containsKey(norm(m.group(1))))continue;
            int ep=Integer.parseInt(m.group(3)),end=Integer.parseInt(m.group(4));
            if(ep>0&&ep<end-1)t.totals.computeIfAbsent(key(m),k->new HashSet<>()).add(ep);
        }
    }
    static Match identify(Target t,String filename,long seconds){
        if(t.season<1||t.episode<1)return null;
        Matcher m=EDIT.matcher(filename.substring(0,filename.lastIndexOf('.')));
        if(!m.matches()||!t.names.containsKey(norm(m.group(1))))return null;
        boolean bracket=m.group(2)!=null;
        int season=number(m.group(bracket?2:4)),ep=Integer.parseInt(m.group(bracket?3:5));
        if(season<=0||ep<=0)return null;
        String tail=m.group(7)==null?"":m.group(7).trim();
        String tech="";
        int split=tail.indexOf(" - ");
        if(split>=0){
            String prefix=norm(tail.substring(0,split));
            String tags=YEAR.matcher(prefix).replaceAll(" ").trim();
            if(Match.tags(tags)){tech=prefix;tail=tail.substring(split+3);}
        }
        Matcher format=TECH.matcher(tail);
        if(format.find()){tech+=" "+norm(format.group());tail=tail.substring(0,format.start());}
        String[] parts=CUT.split(tail,-1);
        if(parts.length>2||Match.BAD.matcher(norm(tail)).find()||EP.matcher(norm(tail)).find())return null;
        boolean pair=parts.length==2;
        String a=norm(parts[0]),b=pair?norm(parts[1]):"";
        if(pair&&(a.isEmpty()||b.isEmpty()||a.equals(b)))return null;
        boolean exact=season==t.season&&ep==t.episode;
        boolean first=t.episodeNames.contains(a),second=pair&&t.episodeNames.contains(b);
        boolean whole=pair&&t.episodeNames.contains(a+" "+b);
        if(!whole&&!first&&!second){
            // Only explicit season (episode) without a conflicting story name.
            if(!bracket||!exact||pair||!Match.tags(a))return null;
            tech+=" "+a;
        }
        if(!exact&&!whole&&Math.max(first?a.length():0,second?b.length():0)<5)return null;
        if(!whole&&(first&&Titles.conflict(t,a)||second&&Titles.conflict(t,b)))return null;
        if(!exact&&t.year<=0&&seconds<=0)return null;
        if(Match.year(tech,t.year,t.airYear)<0&&(bracket||!first&&!second&&!whole))return null;
        if(!bracket){
            int end=Integer.parseInt(m.group(6));
            if(end<ep)return null;
            boolean explicit=m.group().toLowerCase(Locale.ROOT).matches(".*[-–]e[0-9]+(?:[ ._–-].*)?");
            Matcher numbered=TOTAL.matcher(filename);
            boolean seasonTotal=end==ep+1&&numbered.matches()&&
                t.totals.getOrDefault(key(numbered),Collections.emptySet()).size()>=2;
            if(explicit||end==ep+1&&!seasonTotal){
                if(!pair||end!=ep+1||season!=t.season||(!whole&&t.episode!=(first?ep:end)))return null;
            }
        }
        if(seconds>0&&t.minutes>0){
            long expected=t.minutes*60L*(pair&&!whole?2:1);
            if(Math.abs(seconds-expected)>Math.max(150,expected/5))return null;
        }
        int part=pair&&!whole?(first?1:2):0;
        return new Match(part>0?60:exact?80:65," "+tech+" ",part);
    }
}
