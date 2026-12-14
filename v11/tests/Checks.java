package sk.fsd.v11;
import java.util.*;
import org.json.*;
public final class Checks {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        String fake="aaaaaaaaaaaaaaa1";
        check(Fast.parseSession("{\"user\":{\"hash\":\""+fake+"\"}}").equals(fake));
        for(String body:new String[]{"{}","{\"user\":{}}","{\"user\":{\"hash\":\"abc;defghijklmnop\"}}"}){
            try{Fast.parseSession(body);throw new AssertionError();}
            catch(Fast.Problem expected){}
        }
        check(new String(Fast.encode("a+b","t&= ?"),"UTF-8").equals("login=a%2Bb&password=t%26%3D+%3F"));
        String url="https://data1.fastshare.cloud/download.php?id=12345678";
        check(Fast.allowed(url));
        for(String bad:new String[]{"http://data.fastshare.cz/download.php?id=4",url+"&extra=1",
            "https://data1.fastshare.cloud.example.org/download.php?id=1","https://www.example.org/download.php?id=1",
            "https://test@data1.fastshare.cloud/download.php?id=1",Reader.DEMO}){
            check(!Fast.allowed(bad));
            try{new Reader(new Fast.Video("test",bad,1),fake);throw new AssertionError();}
            catch(Fast.Problem expected){}
        }
        check(Reader.checkRange("bytes 12-55/127",12)==127);
        try{Reader.checkRange("bytes 0-5/100",1);throw new AssertionError();}catch(Fast.Problem expected){}
        JSONObject f=new JSONObject().put("filename","<x> SK RU.mp4").put("download_url",url);
        JSONObject s=new JSONObject().put("search",new JSONObject().put("file",f));
        Map<String,Fast.Video> choices=new HashMap<>();
        String page=Search.render(s.toString(),true,choices);
        check(page.contains("&lt;x&gt;")&&!page.contains("download.php")&&choices.size()==1);
        check(!Page.html("test",true,"","","").contains("type=password"));
        System.out.println("Session parsing, video host, range and UI checks OK");
    }
}
