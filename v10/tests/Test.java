package sk.fsd.v10;
import java.util.*;
public class Test {
 public static void main(String[] args) {
     String[] cases={"RU","uk","RU,UA","rus,ukr","ru-RU,uk-UA","SK,RU","CZ,UA","EN,RU,UA","de,RU","ru,und","und","SK","JA,UA","UA,fr","RU,","unknown"};
     int i=0;
     for(String s:cases){
       List<String> list=Arrays.asList(s.split(",",-1));
       if(Language.hide(list,true)!=(i++<5)||Language.hide(list,false))throw new AssertionError(s);
     }
     if(Language.hide(Collections.emptyList(),true))throw new AssertionError();
     for(String s:new String[]{"Movie [Audio: RU only].mkv","Film (only audio: ua).mp4","Film [iba zvuk: RU+UA].avi"})
         if(!Language.exclusiveLabel(s))throw new AssertionError(s);
     for(String s:new String[]{"Movie EN [Audio: RU only].mkv","Film RU UA.mp4","Movie.2019.uk.mp4","Movie [subs: ru].mp4","Film [Audio: CZ RU only].mkv","Film [Audio: RU only] MULTI.mkv","Film.1080p.RU.SK.mkv"})
         if(Language.exclusiveLabel(s))throw new AssertionError(s);
     System.out.println("Language tests OK");
 }
}
