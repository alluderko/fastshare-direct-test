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
    private static final Pattern EDIT=Pattern.compile(
        "(?i)^(.+?)[ ._–-]+(?:([ivx]{1,5}|[0-9]{1,2})[ ._]*[(]([0-9]{1,3})[)]|s([0-9]{1,2})e([0-9]{1,3})[-–]e?([0-9]{1,3}))(?:[ ._–-]+(.*))?$");
    private static final Pattern CUT=Pattern.compile(" +[-–] +| +/ +");
    private static final Pattern TECH=Pattern.compile("(?i) *[(\\[]?[0-9]{3,4}p(?:[ ._–-].*)?[)\\]]?$");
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
            if(explicit||end==ep+1){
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
