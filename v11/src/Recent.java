package sk.fsd.v11;

// Only stable provider identifiers. Neither temporary URLs nor filenames belong here.
final class Recent {
    static String key(Cards.Target t){
        if(t.id<=0)return "";
        return t.episode<0?"m"+t.id:"s"+t.id+"/"+t.season+"/"+t.episode;
    }
    static String file(Fast.Video v){
        if(v.skt())return "skt/"+v.sktId+"/"+v.bytes;
        if(v.webshare())return "ws/"+v.url+"/"+v.bytes;
        String id=v.url.substring(v.url.lastIndexOf('=')+1);
        return id.matches("[0-9]+")?id+"/"+v.bytes:"";
    }
    static String get(String raw,String key){
        if(!key.isEmpty())for(String line:raw.split("\n"))
            if(line.startsWith(key+"="))return line.substring(key.length()+1);
        return "";
    }
    static String mark(String raw,String key,String item){
        if(key.isEmpty()||item.isEmpty())return raw;
        StringBuilder next=new StringBuilder(key+"="+item+"\n");
        int count=1;
        for(String line:raw.split("\n")){
            if(line.isEmpty()||line.startsWith(key+"="))continue;
            next.append(line).append('\n');
            if(++count>=80)break;
        }
        return next.toString();
    }
}
