package sk.fsd.v11;
import java.net.*;
import java.nio.file.*;
public class WebTest {
 public static void main(String[] args) throws Exception {
   if(args.length>0){
     String sample=new String(Files.readAllBytes(Paths.get(args[0])),"UTF-8");
     String response=Search.render(sample,true,new java.util.HashMap<>());
     System.out.println(response.substring(0, Math.min(215,response.length())));
     if(response.contains("download_url") || !response.contains("Legenda o Mulan") || !response.contains("112"))throw new AssertionError();
   }
   Local server=new Local(InetAddress.getByName("127.0.0.1"),new Local.Settings(){
       volatile boolean state=true;
       public void choose(Fast.Video video){System.out.println("selection-ok");}
       public boolean filter(){return state;}
       public boolean save(boolean v){state=v;return true;}
       public String marker(){return "DA1010";}
   });
   server.start();System.out.println(server.link());System.out.flush();
   try{System.in.read();}finally{server.close();}
 }
}
