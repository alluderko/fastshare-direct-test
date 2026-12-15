package sk.fsd.v11;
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
     System.out.println("Language tests OK");
 }
}
