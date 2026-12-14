package sk.fsd.v11;

import java.io.*;
import java.util.*;
import java.net.*;
import org.json.*;
import javax.net.ssl.HttpsURLConnection;

final class Search {
    static String escape(String text) {
        return text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
                   .replace("\"","&quot;").replace("'","&#39;");
    }
    static String search(String q, boolean filter, Map<String,Fast.Video> choices) throws Exception {
        try{return render(fetch(q),filter,choices);}
        catch(Fast.Problem e){return "<h2>"+escape(e.display)+"</h2>";}
    }
    static String fetch(String q)throws Exception{
        URL url=new URL("https://fastshare.cz/api/api_kodi.php?process=search&pagination=200&term="+URLEncoder.encode(q,"UTF-8")+"&adult=false");
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
        c.setConnectTimeout(5000); c.setReadTimeout(6000); c.setUseCaches(false);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Accept","application/json");
        try {
            int code=c.getResponseCode();
            if (code!=200) throw new Fast.Problem("FastShare vrátil HTTP "+code);
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){
                byte[] buf=new byte[8192]; int n;
                while((n=in.read(buf))!=-1) {
                    if(data.size()+n>2097152) throw new IOException();
                    data.write(buf,0,n);
                }
            }
            return data.toString("UTF-8");
        } finally { c.disconnect(); }
    }
    static String render(String raw, boolean filter, Map<String,Fast.Video> choices) throws Exception {
        JSONObject s=new JSONObject(raw).getJSONObject("search");
        JSONArray files=s.optJSONArray("file");
        if(files==null){files=new JSONArray(); if(s.optJSONObject("file")!=null)files.put(s.optJSONObject("file"));}
        int videos=0,hidden=0,hd=0;
        StringBuilder rows=new StringBuilder();
        for(int i=0;i<files.length();i++){
            JSONObject f=files.optJSONObject(i);
            if(f==null) continue;
            String name=f.optString("filename","").trim();
            if(!name.toLowerCase(Locale.ROOT).matches(".+\\.(mp4|mkv|avi|m4v|mov|webm|ts|wmv|mpg|mpeg)"))continue;
            videos++;
            if(filter && Language.exclusiveLabel(name)){hidden++; continue;}
            String res=f.optString("resolution","").trim().replace("coded_","");
            if(!res.matches("[0-9]{3,4}p|[0-9]{2,5}[x×][0-9]{2,5}( px)?"))res="Bez rozlíšenia";else hd++;
            JSONObject size=f.optJSONObject("data"); long bytes=size==null?0:size.optLong("value",0);
            JSONObject dur=f.optJSONObject("duration"); long time=dur==null?0:dur.optLong("value",0);
            rows.append("<li>").append(escape(name)).append("<small>").append(escape(res));
            if(bytes>0)rows.append(String.format(Locale.US," · %.2f GB",bytes/1e9));
            if(time>0)rows.append(" · ").append(time/60).append(" min");

            String url=f.optString("download_url","");
            Fast.Video candidate=new Fast.Video(name,url,bytes,time);
            if(!candidate.bitrate().isEmpty())rows.append(" · priemer ").append(candidate.bitrate());
            rows.append("</small>");
            if(Fast.allowed(url)&&choices.size()<200){
                String key=Local.randomId(12);
                choices.put(key,candidate);
                rows.append("<form method=post><input type=hidden name=action value=choose><button name=key value='").append(key).append("'>Vybrať na TV</button></form>");
            }
            rows.append("</li>");
        }
        return "<h2>Videá na stránke: "+(videos-hidden)+"</h2><p>Načítané súbory: "+files.length()+
          " / "+s.optInt("total",files.length())+"<br>S rozlíšením: "+hd+" · Skryté: "+hidden+
          "</p><ol>"+rows+"</ol>";
    }
}
