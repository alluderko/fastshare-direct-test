package sk.fsd.v11;
import java.io.*;
import java.util.*;

// Sparse, read-only container inspection. Skip media payloads and sample tables
// using their declared sizes. Reject truncated structures as a unit.
final class TrackIndex {
    interface Blocks { byte[] get(long offset,int size)throws IOException; }
    private final Blocks source;
    private final long size;
    private final Map<Long,byte[]> cache=new LinkedHashMap<>();
    private int nodes;
    private final MediaInfo info=new MediaInfo();
    static final int PAGE=32768,MAX_PAGES=5;
    TrackIndex(Blocks source,long size){this.source=source;this.size=size;}
    private static void require(boolean valid)throws IOException{if(!valid)throw new IOException();}
    private int at(long pos)throws IOException{
        require(pos>=0&&pos<size);
        for(Map.Entry<Long,byte[]> entry:cache.entrySet()){
            long diff=pos-entry.getKey();
            if(diff>=0&&diff<entry.getValue().length)return entry.getValue()[(int)diff]&255;
        }
        require(cache.size()<MAX_PAGES);
        int n=(int)Math.min(size-pos,PAGE);
        byte[] data=source.get(pos,n);require(data.length==n);
        cache.put(pos,data);return data[0]&255;
    }
    private long num(long pos,int len)throws IOException{
        require(len>0&&len<=8);
        long value=0;
        for(int i=0;i<len;i++)value=value*256+at(pos+i);
        require(value>=0);return value;
    }
    private String text(long pos,long n)throws IOException{
        require(n>=0&&n<=96);
        byte[] bytes=new byte[(int)n];
        for(int i=0;i<n;i++)bytes[i]=(byte)at(pos+i);
        return new String(bytes,"UTF-8").trim();
    }
    static final class Box {
        long start,end,id;
        String type;
        int length()throws IOException{require(end-start<=Integer.MAX_VALUE);return (int)(end-start);}
    }
    private int width(long pos)throws IOException{
        int b=at(pos);require(b>0);
        return Integer.numberOfLeadingZeros(b)-23;
    }
    private Box ebml(long p,long end)throws IOException{
        require(++nodes<=1500);
        int w=width(p);require(w<=4);
        Box b=new Box();b.id=num(p,w);p+=w;w=width(p);
        long mask=(1L<<(w*7))-1,n=num(p,w)&mask;
        b.start=p+w;
        if(n==mask){require(b.id==0x18538067);b.end=end;}
        else b.end=b.start+n;
        require(b.start<=b.end&&b.end<=end);
        return b;
    }
    private Box child(Box parent,long id)throws IOException{
        for(long p=parent.start;p<parent.end;){
            Box b=ebml(p,parent.end);if(b.id==id)return b;p=b.end;
        }
        return null;
    }
    private void mkv()throws IOException{
        Box root=new Box();root.end=size;
        Box segment=child(root,0x18538067);require(segment!=null);
        Box tracks=child(segment,0x1654ae6b);require(tracks!=null);
        for(long p=tracks.start;p<tracks.end;){
            Box entry=ebml(p,tracks.end);p=entry.end;if(entry.id!=0xae)continue;
            Box type=child(entry,0x83);require(type!=null);
            long kind=num(type.start,type.length());
            if(kind!=1&&kind!=2&&kind!=17)continue;
            Box code=child(entry,0x86);
            String codec=code==null?"":MediaInfo.codec(text(code.start,code.length()),kind==1);
            if(kind==1){if(info.video.isEmpty())info.video=codec;continue;}
            Box lang=child(entry,0x22b59d);if(lang==null)lang=child(entry,0x22b59c);
            String language=lang==null?"?":MediaInfo.lang(text(lang.start,lang.length()));
            if(language.equals("?")){
                Box name=child(entry,0x536e);
                if(name!=null&&name.length()<=96){
                    language=MediaInfo.trackName(text(name.start,name.length()));
                    if(kind==2&&!language.equals("?"))info.fromTitle=true;
                }
            }
            if(kind==17){info.subs.add(language);continue;}
            Box sound=child(entry,0xe1),channels=sound==null?null:child(sound,0x9f);
            String layout=channels==null?"":MediaInfo.channels(String.valueOf(num(channels.start,channels.length())));
            audio(language,codec,layout);
        }
    }
    private void audio(String language,String codec,String layout)throws IOException{
        require(info.audio.size()<64);
        if(info.audio.isEmpty()){info.sound=codec;info.layout=layout;}
        else{
            if(!info.sound.equals(codec))info.sound="";
            if(!info.layout.equals(layout))info.layout="";
        }
        info.audio.add(language);
        info.codecs.add(codec);info.layouts.add(layout);
    }
    private Box atom(long pos,long end)throws IOException{
        require(++nodes<=1500&&end-pos>=8);
        Box b=new Box();long n=num(pos,4);b.type=text(pos+4,4);b.start=pos+8;
        if(n==1){n=num(pos+8,8);b.start+=8;}
        if(n==0)n=end-pos;
        require(n>=b.start-pos&&n<=end-pos);b.end=pos+n;
        return b;
    }
    private Box find(Box parent,String name)throws IOException{
        if(parent==null)return null;
        for(long p=parent.start;p<parent.end;){
            Box b=atom(p,parent.end);if(b.type.equals(name))return b;p=b.end;
        }
        return null;
    }
    // Generic sample entry channelcount can be a placeholder. Use codec configuration.
    private String[] mp4Audio(Box stsd,String codec)throws IOException{
        String[] result={codec,""};
        if(stsd==null||stsd.length()<44||num(stsd.start+4,4)!=1)return result;
        Box entry=atom(stsd.start+8,stsd.end);
        if(entry.length()<28||num(entry.start+8,2)!=0)return result;
        entry.start+=28;
        if(codec.equals("MP4A")){
            Box config=find(entry,"esds");
            if(config==null||config.length()<12)return result;
            long p=config.start+4;
            for(int tag:new int[]{3,4,5}){
                if(p>=config.end||at(p++)!=tag)return result;
                int len=0,count=0,b;
                do{
                    if(++count>4||p>=config.end)return result;
                    b=at(p++);len=len*128+(b&127);
                }while((b&128)!=0);
                if(len<2||p+len>config.end)return result;
                config.end=p+len;
                if(tag==3){
                    if(len<3||(at(p+2)&224)!=0)return result;
                    p+=3;
                }else if(tag==4){
                    if(len<13||at(p)!=0x40)return result;
                    p+=13;
                }else{
                    int bits=(int)num(p,2);
                    if((bits>>11)!=2||((bits>>7)&15)==15)return result;
                    result[0]="AAC";
                    int cc=(bits>>3)&15;
                    if(cc<8)result[1]=new String[]{"","1.0","2.0","3.0","4.0","5.0","5.1","7.1"}[cc];
                }
            }
        }else if(codec.equals("AC-3")||codec.equals("E-AC-3")){
            boolean ec=codec.equals("E-AC-3");
            Box config=find(entry,ec?"dec3":"dac3");
            if(config==null||config.length()<(ec?5:3))return result;
            if(ec&&((at(config.start+1)&7)!=0||(at(config.start+4)&30)!=0))return result;
            int bits=(int)num(config.start+(ec?2:0),2)>>(ec?0:2);
            int mode=(bits>>1)&7;
            if(mode!=0)result[1]=new int[]{2,1,2,3,3,4,4,5}[mode]+"."+(bits&1);
        }
        return result;
    }
    private void mp4()throws IOException{
        Box root=new Box();root.end=size;
        Box movie=find(root,"moov");require(movie!=null);
        for(long p=movie.start;p<movie.end;){
            Box track=atom(p,movie.end);p=track.end;if(!track.type.equals("trak"))continue;
            Box mdia=find(track,"mdia"),handler=find(mdia,"hdlr");
            require(handler!=null&&handler.length()>=12);
            String kind=text(handler.start+8,4);
            if(!kind.matches("vide|soun|subt|sbtl|text|clcp"))continue;
            Box stsd=find(find(find(mdia,"minf"),"stbl"),"stsd");
            String codec=stsd!=null&&stsd.length()>=16?MediaInfo.codec(text(stsd.start+12,4),kind.equals("vide")):"";
            if(kind.equals("vide")){if(info.video.isEmpty())info.video=codec;continue;}
            Box mdhd=find(mdia,"mdhd");
            String lang="?";
            if(mdhd!=null&&mdhd.length()>0){
                int version=at(mdhd.start),offset=version==0?20:32;
                if(version<=1&&mdhd.length()>=offset+2){
                    int code=(int)num(mdhd.start+offset,2);
                    StringBuilder name=new StringBuilder();
                    for(int shift=10;shift>=0;shift-=5)name.append((char)(96+((code>>shift)&31)));
                    if(name.toString().matches("[a-z]{3}"))lang=MediaInfo.lang(name.toString());
                }
            }
            Box extended=find(mdia,"elng");
            if(extended!=null&&extended.length()>4&&extended.length()<=100){
                String tag=MediaInfo.lang(text(extended.start+4,extended.length()-4));
                if(!tag.equals("?"))lang=tag;
            }
            if(lang.equals("?")&&handler.length()>24&&handler.length()<=120){
                lang=MediaInfo.trackName(text(handler.start+24,handler.length()-24));
                if(kind.equals("soun")&&!lang.equals("?"))info.fromTitle=true;
            }
            if(kind.equals("soun")){
                String[] sound=mp4Audio(stsd,codec);
                audio(lang,sound[0],sound[1]);
            }else info.subs.add(lang);
        }
    }
    MediaInfo read()throws IOException{
        require(size>=12&&size<=1000000000000L);
        if(num(0,4)==0x1a45dfa3L)mkv();else mp4();
        require(!info.audio.isEmpty());
        info.embedded=true;return info;
    }
}
