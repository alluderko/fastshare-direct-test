package sk.fsd.v11;
import java.util.*;
import java.util.regex.*;
import static sk.fsd.v11.Cards.*;

// Decide identity before consulting language, resolution or the bitrate.
final class Match {
    static final Pattern BAD=Pattern.compile("\\b(?:trailer|ukazka|teaser|sample|bonus|making of|behind the scenes|soundtrack|videoklip|featurette|concert|hollywood bowl|cam|camrip|hdcam|telesync|hdts|hdcamrip|screener|dvdscr|tsrip)\\b");
    static final Pattern TV=Pattern.compile("\\b(?:s\\d{1,2}|e\\d{1,3}|s\\d{1,2}e\\d{1,3}|season \\d+|serie \\d+|epizoda \\d+)\\b");
    static final Pattern NEXT=Pattern.compile("^(?:(?:part|cast|diel|vol|volume|dil|chapter|kapitola) )?(?:[2-9]|[1-9]\\d|ii|iii|iv|v|vi|vii|viii|ix|x)(?: |$)");
    static final Pattern OTHER=Pattern.compile("\\b(?:part|cast|diel|vol|volume|dil|chapter|kapitola) (?:[2-9]|ii|iii|iv|v|vi|vii|viii|ix|x)\\b");
    static final Pattern RANGE=Pattern.compile("^(?:(?:e|x|ep|episode) *[0-9]{1,3}|[0-9]{1,3})(?: |$)");
    static final Pattern DIM=Pattern.compile("\\b[0-9]{3,4} *x *[0-9]{3,4}\\b");
    static final Pattern TAG=Pattern.compile("hd|uhd|fullhd|fhd|4k|cz|sk|cs|en|de|pl|dabing|dual|multi|[0-9]{3,4}p|web|dl|webrip|bluray|hdtv|bdrip|brrip|dab|eng|czen|czsk|skcz|czdabing|skdabing|czdab|skdab|hevc|hdr|x26[45]|aac|ac3|dts");
    static final Pattern MOVIE_TAG=Pattern.compile("^(?:1 |i )?(?:[0-9]{3,4}p?|cz|sk|en|cs|eng|czen|czsk|skcz|czdabing|skdabing|czdab|skdab|dabing|dual|multi|hd|fullhd|4k|fhd|bluray|bdrip|webrip|web|x26[45]|h|hevc|dvd|dvdrip|animovany|anim|rozpravka|dab|audio|$)(?: |$)");
    final int points;
    final String rest;
    final int part;
    Match(int p,String r){this(p,r,0);}
    Match(int p,String r,int position){points=p;rest=r;part=position;}
    private static final Pattern LONG_EP=Pattern.compile(
        "(?:^| )(?:season|serie|seria|rada) ([0-9]{1,2}|[ivx]{1,5}) (?:episode|epizoda|diel|dil|cast|ep) ([0-9]{1,3})(?= |$)");
    static Match file(Target t,String filename,String stem,long seconds){
        Match edit=EpisodeEdit.identify(t,filename,seconds);
        if(edit!=null)return edit;
        if(t.episode>=0&&!EP.matcher(stem).find()){
            Matcher verbose=LONG_EP.matcher(stem);
            if(verbose.find()){
                int season=EpisodeEdit.number(verbose.group(1));
                if(season<=0)return null;
                stem=stem.substring(0,verbose.start())+" s"+season+"e"+verbose.group(2)+stem.substring(verbose.end());
                stem=stem.trim();
            }else return EpisodeEdit.story(t,stem,seconds);
        }
        return identify(t,stem,seconds);
    }
    static boolean tags(String text){
        if(text.isEmpty())return true;
        for(String token:text.split(" "))if(!TAG.matcher(token).matches())return false;
        return true;
    }
    static int duration(int minutes,long seconds){
        if(minutes<=0||seconds<=0)return 0;
        long diff=Math.abs(seconds-60L*minutes);
        return diff<=120?20:diff<=300?10:0;
    }
    // Return a negative value on any conflicting year, including a second year.
    static int year(String s,int wanted,int airYear){
        if(wanted<=0)return 0;
        Matcher y=YEAR.matcher(DIM.matcher(s).replaceAll(" "));
        boolean found=false;
        while(y.find()){
            int value=Integer.parseInt(y.group());
            if(value!=wanted&&value!=airYear)return -1;
            found=true;
        }
        return found?25:0;
    }
    static boolean contains(String hay,String key){return (" "+hay+" ").contains(" "+key+" ");}
    static String stripTitles(String s,Target t){
        String padded=" "+s+" ";
        for(String alias:t.names.keySet())padded=padded.replace(" "+alias+" "," ");
        return padded.trim();
    }
    static Match identify(Target t,String stem,long seconds){
        Matcher ep=EP.matcher(stem);
        boolean has=ep.find();
        if(has!=(t.episode>=0))return null;
        String head=stem,tail="";
        if(has){
            int group=ep.group(1)==null?3:1;
            if(Integer.parseInt(ep.group(group))!=t.season||Integer.parseInt(ep.group(group+1))!=t.episode)return null;
            head=stem.substring(0,ep.start()).trim();
            tail=stem.substring(ep.end()).trim();
            if(ep.find()||RANGE.matcher(tail).find()||TV.matcher(tail).find())return null;
            if(head.isEmpty()){
                // Also support S01E02 Show.Name.CZ when the title immediately follows.
                String best="";
                for(String k:t.names.keySet())if((tail+" ").startsWith(k+" ")&&k.length()>best.length())best=k;
                if(best.isEmpty())return null;
                head=best;tail=tail.substring(best.length()).trim();
            }
        }
        String padded=" "+head+" ";
        Match best=null;
        for(String key:t.names.keySet()){
            int at=padded.indexOf(" "+key+" ");
            if(at<0)continue;
            String before=padded.substring(0,at).trim();
            String after=padded.substring(at+key.length()+1).trim();
            String prefix=stripTitles(before,t),suffix=stripTitles(after,t);
            int points=key.equals(t.key)?40:35;
            String rest=(prefix+" "+suffix).trim();
            if(has){
                int y=year(rest,t.year,0);
                if(y<0||!tags(YEAR.matcher(rest).replaceAll(" ").replaceAll(" +"," ").trim()))continue;
                String other=tail;boolean hit=false;
                for(String title:t.episodeNames)if(contains(tail,title)){
                    hit=true;other=(" "+tail+" ").replace(" "+title+" "," ").trim();break;
                }
                if(!hit&&Titles.conflict(t,tail))continue;
                int post=year(other,t.year,t.airYear);
                if(post<0||BAD.matcher(other).find())continue;
                if(t.minutes>0&&seconds>0&&Math.abs(seconds-60L*t.minutes)>Math.max(300L,t.minutes*9L))continue;
                points+=Math.max(y,post)+(hit?15:0);
                rest+=" "+other;
            }else{
                if(TV.matcher(rest).find()||BAD.matcher(rest).find()||NEXT.matcher(after).find()||
                   NEXT.matcher(suffix).find()||OTHER.matcher(rest).find())continue;
                if(t.minutes>0&&seconds>0&&Math.abs(seconds-60L*t.minutes)>Math.max(300L,t.minutes*4L))continue;
                int y=year(rest,t.year,0);
                if(y<0)continue;
                if(!tags(prefix)&&!prefix.matches("[0-9]{1,3}")&&!prefix.endsWith(" o")&&
                    !contains(after,key)&&!contains(before,key))continue;
                if(!suffix.isEmpty()&&!MOVIE_TAG.matcher(suffix).find()&&!contains(after,key)&&
                    !suffix.matches("(?:1 |i )?(?:anim |animovany )?(?:19|20)[0-9]{2}(?: .*|$)"))continue;
                if(y==0&&(key.length()<=3||duration(t.minutes,seconds)==0))continue;
                points+=y;
            }
            points+=duration(t.minutes,seconds);
            if(best==null||points>best.points)best=new Match(points," "+rest+" ");
        }
        return best;
    }
}
