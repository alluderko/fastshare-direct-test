package sk.fsd.v11;
import java.io.*;
import java.util.*;
import java.net.*;
import java.security.cert.Certificate;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import static sk.fsd.v11.Checks.check;

final class MetadataChecks {
    static final class Fake extends HttpsURLConnection {
        final int code;boolean read;
        Fake(String address,int status)throws Exception{super(new URL(address));code=status;}
        public void connect(){throw new AssertionError();}
        public void disconnect(){}
        public boolean usingProxy(){return false;}
        public Certificate[] getLocalCertificates(){return null;}
        public Certificate[] getServerCertificates(){return null;}
        public String getCipherSuite(){return "TEST";}
        public int getResponseCode(){return code;}
        public String getHeaderField(String key){return "bytes 5-7/10";}
        public InputStream getInputStream(){
            check("bytes=5-7".equals(getRequestProperty("Range"))&&!getInstanceFollowRedirects());
            read=true;return new ByteArrayInputStream(new byte[]{1,2,3});
        }
    }
    static byte[] hex(String src){
        String s=src.replace(" ","");byte[] b=new byte[s.length()/2];
        for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);
        return b;
    }
    static MediaInfo parse(byte[] bytes)throws IOException{
        return new TrackIndex((pos,n)->Arrays.copyOfRange(bytes,(int)pos,(int)pos+n),bytes.length).read();
    }
    private static Cards.Pick preview(String id){
        Fast.Video file=new Fast.Video("Film "+id+".mkv",StreamChecks.URL_TEXT+id,2000000000L,5400);
        return new Cards.Pick(file,1080,1,"film.mkv","");
    }
    private static void publicPageWait()throws Exception{
        Cards.Pick stale=preview("stale"),slow=preview("slow"),fast=preview("fast"),last=preview("last");
        last.last=true;
        CountDownLatch staleStarted=new CountDownLatch(1),release=new CountDownLatch(1);
        Details.Batch batch=new Details.Batch(new Details.Access(){
            public String session(){throw new AssertionError();}
            public int mode(){return 1;}
        },(pick,until)->{
            if(pick==stale||pick==slow){
                if(pick==stale)staleStarted.countDown();
                release.await();
                return null;
            }
            MediaInfo info=new MediaInfo();
            info.audio.add("SK");
            return info;
        });
        ExecutorService callers=Executors.newSingleThreadExecutor();
        try{
            batch.startPages(Collections.singletonList(stale));
            check(staleStarted.await(2,TimeUnit.SECONDS));
            List<Cards.Pick> picks=callers.submit(()->batch.finish(Arrays.asList(slow,fast,last),true,false,false))
                .get(1500,TimeUnit.MILLISECONDS);
            check(picks.size()==3&&picks.get(0)==last&&last.languageRank==3&&fast.languageRank==3);
        }finally{
            release.countDown();
            callers.shutdownNow();
        }
    }
    private static void overlapBudget()throws Exception{
        Cards.Pick stalled=preview("overlap");
        CountDownLatch release=new CountDownLatch(1),began=new CountDownLatch(1);
        Details.Batch batch=new Details.Batch(new Details.Access(){
            public String session(){throw new AssertionError();}
            public int mode(){return 1;}
        },(pick,until)->{began.countDown();release.await();return null;});
        ExecutorService callers=Executors.newSingleThreadExecutor();
        try{
            List<Cards.Pick> picks=Collections.singletonList(stalled);
            batch.startPages(picks);
            check(began.await(2,TimeUnit.SECONDS));
            Thread.sleep(800);
            List<Cards.Pick> result=callers.submit(()->batch.finish(picks,true,false,false))
                .get(1000,TimeUnit.MILLISECONDS);
            check(result.size()==1&&result.get(0)==stalled);
        }finally{release.countDown();callers.shutdownNow();}
    }
    static void run()throws Exception{
        String html="<div class=\"vf-resdur\"><b>Audio stopy:</b> slk, anglicky<br><b>Titulky:</b> česky<br></div>"+
            "<b>Video:</b><br>Kodek: H.265 / HEVC<br>Bitrate: 3500 kbps<br>Počet snímků za vteřinu: 24<br>"+
            "<b>Audio:</b><br>Kodek: AAC<br>Počet kanálů: 6<br>Layout: 5.1(side)<br>";
        MediaInfo web=MediaInfo.parse(html);
        check(web.audio.equals(Arrays.asList("SK","EN"))&&web.subs.equals(Collections.singletonList("CZ")));
        check(web.video.equals("HEVC")&&web.layout.equals("5.1")&&web.fps.equals("24 fps")&&web.rate.equals("3,5 Mb/s"));
        check(MediaInfo.hints("Film EN CZ titulky.mkv").audio.equals(Collections.singletonList("EN")));
        check(MediaInfo.hints("Film.CZtit.mkv").audio.isEmpty());
        Fast.Video v=new Fast.Video("Film 1080p HDR10+.x265 SK.mkv",StreamChecks.URL_TEXT,2000000000L,5400);
        Cards.Pick p=new Cards.Pick(v,1080,1,"film-sk.mkv","1080p hdr10 x265 sk");
        p.describe(null,null,false,false,false);
        check(p.label.contains("🇸🇰 SK*")&&!p.label.contains("(názov)")&&!p.label.contains(v.title));
        p.describe(web,null,true,true,true);
        check(p.label.contains("🇸🇰 SK · 🇬🇧 EN")&&!p.label.split("\n")[0].contains("CZ")&&p.label.contains("Titulky CZ")&&p.label.contains(v.title));
        byte[] binary=hex("1a45dfa3 80 18538067 ff 1654ae6b a4 ae8a 838102 22b59c83 736c6b ae8a 838102 22b59c83 727573 ae8a 838111 22b59c83 636573");
        MediaInfo real=parse(binary);
        check(real.embedded&&real.audio.equals(Arrays.asList("SK","RU"))&&real.subs.equals(Collections.singletonList("CZ")));
        p.describe(null,real,true,false,false);check(!p.hidden&&!p.label.contains("✓")&&p.label.contains("🇸🇰 SK · 🇷🇺 RU"));
        real.audio.set(0,"UA");
        Cards.Pick ru=new Cards.Pick(new Fast.Video("Film RU.mkv",v.url,v.bytes,v.seconds),1080,1,"film-ru.mkv","ru");
        ru.describe(null,real,true,false,false);check(ru.hidden);
        ru.describe(null,real,false,false,false);check(!ru.hidden);
        real.fromTitle=true;ru.describe(null,real,true,false,false);check(!ru.hidden);
        real.fromTitle=false;p.describe(null,real,true,false,false);check(!p.hidden); // conflicting SK filename
        ru.describe(web,real,true,false,false);check(!ru.hidden);

        real.audio.set(0,"?");ru.describe(null,real,true,false,false);check(!ru.hidden);
        MediaInfo multi=new MediaInfo();
        multi.embedded=true;
        multi.audio.addAll(Arrays.asList("EN","EN","EN"));
        multi.codecs.addAll(Arrays.asList("TrueHD","AC-3","AAC"));
        multi.layouts.addAll(Arrays.asList("8 kan.","6 kan.","2.0"));
        p.describe(null,multi,true,true,true);
        check(p.label.contains("🇬🇧 EN TrueHD 8 kan. · 🇬🇧 EN AC-3 6 kan. · 🇬🇧 EN AAC 2.0")&&!p.label.contains("✓"));
        check(!p.label.contains("Zvukové stopy")&&!p.label.contains("Bez vložených"));
        check(p.label.endsWith("\n"+v.title)&&p.fusionName.contains("📺 [1080p · HDR10+ · HEVC]")&&p.name.endsWith("1080p · HDR10+ · HEVC")&&p.label.contains("3,0 Mb/s"));
        p.describe(null,multi,true,false,true);
        check(!p.label.contains("TrueHD")&&p.label.contains("🇬🇧 EN 8 kan.")&&p.label.endsWith("\n"+v.title));
        p.describe(null,multi,true,true,false);
        check(p.label.contains("TrueHD")&&!p.label.contains(v.title));
        MediaInfo named=parse(hex("1a45dfa3 80 18538067 ff 1654ae6b 8f ae8d 838102 536e87 456e676c697368"));
        check(named.fromTitle&&named.audio.equals(Arrays.asList("EN")));
        check(MediaInfo.trackName("English / Slovak").equals("?")&&MediaInfo.trackName("Audio 5.1").equals("?"));
        MediaInfo priority=parse(hex("1a45dfa3 80 18538067 ff 1654ae6b 92 ae90 838102 22b59c83 736c6b 22b59d82 656e"));
        check(priority.audio.equals(Arrays.asList("EN")));
        byte[] mp4=hex("0000003e 6d6f6f76 00000036 7472616b 0000002e 6d646961 " +
            "00000014 68646c72 00000000 00000000 736f756e 00000012 656c6e67 00000000 656e2d474200");
        check(parse(mp4).audio.equals(Arrays.asList("EN")));
        MediaInfo mixed=new MediaInfo();
        mixed.audio.addAll(Arrays.asList("SK","?"));
        mixed.subs.add("CZ");
        mixed.layouts.addAll(Arrays.asList("2.0","6 kan."));
        mixed.codecs.addAll(Arrays.asList("AAC","AAC"));mixed.sound="AAC";mixed.embedded=true;
        p.describe(web,mixed,true,false,false);
        check(p.label.contains("🇸🇰 SK 2.0 · 🇬🇧 EN 5.1")&&!p.label.contains("(web)")&&!p.label.contains("✓")&&!p.hidden);
        check(mixed.audio.get(1).equals("?")&&mixed.layouts.get(1).equals("6 kan."));
        check(p.label.contains("\nTitulky CZ\n📦 2,00 GB")&&p.label.split("\n").length==3);
        mixed.audio.set(0,"?");mixed.layouts.set(0,"6 kan.");
        p.describe(web,mixed,true,false,false);
        check(p.label.contains("Neznámy 6 kan.")&&p.label.contains("🇸🇰 SK · 🇬🇧 EN")&&!p.label.contains("(web)")&&!p.label.contains("5.1"));
        mixed.audio.set(0,"RU");
        check(CardText.languages(mixed,web).equals(mixed.audio));
        web.audio.set(0,"UA");web.audio.set(1,"RU");
        p.describe(web,mixed,true,false,false);check(!p.hidden);
        ru.describe(web,null,true,false,false);check(!ru.hidden); // web track list alone cannot hide
        p.describe(null,mixed,true,false,false);check(!p.hidden&&!p.label.contains("≈"));
        try{parse(Arrays.copyOf(binary,binary.length-2));throw new AssertionError();}catch(IOException ok){}
        try{parse(new byte[64]);throw new AssertionError();}catch(IOException ok){}
        Fake ok=new Fake(v.url,206);check(Details.readBlock(ok,5,3,10,StreamChecks.SESSION)[2]==3);
        for(Fake f:new Fake[]{new Fake(v.url,200),new Fake(v.url,302),new Fake("https://example.invalid/",206)}){
            try{Details.readBlock(f,5,3,10,StreamChecks.SESSION);throw new AssertionError();}catch(IOException expected){}
            check(!f.read);
        }
        check(new Details.Batch(new Details.Access(){
            public String session(){throw new AssertionError();}
            public int mode(){return 0;}
        }).finish(Arrays.asList(p),true,false,false).size()==1);
        publicPageWait();
        overlapBudget();
        System.out.println("Metadata, languages, range boundaries, malformed data and opt-out checks OK");
    }
}
