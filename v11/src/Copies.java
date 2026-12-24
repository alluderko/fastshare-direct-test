package sk.fsd.v11;
import java.util.*;
import sk.fsd.v11.Cards.Pick;

// Compare only the short list for one movie/episode, after track filtering.
// No authenticated reads, approximate sizes or time rounding for deduplication.
final class Copies {
    private static boolean clash(String a,String b){
        return !a.isEmpty()&&!b.isEmpty()&&!a.equals(b);
    }
    private static MediaInfo tracks(Pick p){return p.index!=null?p.index:p.detail;}
    private static String video(Pick p){
        if(p.index!=null&&!p.index.video.isEmpty())return p.index.video;
        return p.detail.video.isEmpty()?p.hint.video:p.detail.video;
    }
    private static String hdr(Pick p){return p.detail.hdr.isEmpty()?p.hint.hdr:p.detail.hdr;}
    private static String count(String layout){
        if(layout.matches("[1-9]\\.[01]"))return (layout.charAt(0)-'0'+layout.charAt(2)-'0')+" kan.";
        return layout;
    }
    private static boolean same(Pick a,Pick b){
        Fast.Video x=a.video,y=b.video;
        if(x.bytes!=y.bytes||x.bytes<=0||!a.episode.equals(b.episode))return false;
        if(!x.sha256.isEmpty()&&!y.sha256.isEmpty())return x.sha256.equals(y.sha256);
        if(!a.ext.equals(b.ext)||!a.copyName().equals(b.copyName()))return false;
        if(a.duration()>0&&b.duration()>0&&a.duration()!=b.duration())return false;
        if(a.quality>0&&b.quality>0&&a.quality!=b.quality)return false;
        if(clash(video(a),video(b))||clash(hdr(a),hdr(b)))return false;
        MediaInfo one=tracks(a),two=tracks(b);
        if(!one.subs.isEmpty()&&!two.subs.isEmpty()&&!one.subs.equals(two.subs))return false;
        if(one.audio.isEmpty()||two.audio.isEmpty())return true;
        if(one.audio.size()!=two.audio.size())return false;
        for(int i=0;i<one.audio.size();i++){
            String l=one.audio.get(i),r=two.audio.get(i);
            if(!l.equals("?")&&!r.equals("?")&&!l.equals(r))return false;
            if(i<one.layouts.size()&&i<two.layouts.size()){
                String left=one.layouts.get(i),right=two.layouts.get(i);
                if(clash(count(left),count(right))||
                   !left.endsWith("kan.")&&!right.endsWith("kan.")&&clash(left,right))return false;
            }
            if(i<one.codecs.size()&&i<two.codecs.size()&&clash(one.codecs.get(i),two.codecs.get(i)))return false;
        }
        return true;
    }
    static List<Pick> group(List<Pick> ranked,boolean codecs,boolean original){
        List<List<Pick>> groups=new ArrayList<>();
        outer: for(Pick p:ranked){
            for(List<Pick> g:groups){
                // An incomplete result must not bridge two conflicting releases.
                if(g.stream().allMatch(q->same(q,p))){g.add(p);continue outer;}
            }
            List<Pick> g=new ArrayList<>();g.add(p);groups.add(g);
        }
        List<Pick> result=new ArrayList<>();
        for(List<Pick> g:groups){
            Pick first=g.get(0);
            if(g.size()>1){
                // Combine for presentation only. The cached lists and the playback URL stay intact.
                MediaInfo web=new MediaInfo(),file=null,api=null;
                for(Pick p:g){
                    first.providers.addAll(p.providers);
                    if(first.quality==0)first.quality=p.quality;
                    if(file==null&&p.index!=null)file=p.index;
                    MediaInfo d=p.detail;
                    if(!d.layouts.isEmpty()&&api==null)api=d;
                    if(web.audio.isEmpty()||web.audio.contains("?")&&!d.audio.isEmpty()&&!d.audio.contains("?")){
                        web.audio.clear();web.audio.addAll(d.audio);
                    }
                    if(web.subs.isEmpty())web.subs.addAll(d.subs);
                    web.hasSubs|=d.hasSubs;
                    if(web.layout.isEmpty()){web.layout=d.layout;web.sound=d.sound;}
                    if(web.video.isEmpty())web.video=d.video;
                    if(web.hdr.isEmpty())web.hdr=d.hdr;
                    if(web.fps.isEmpty())web.fps=d.fps;
                    if(web.rate.isEmpty())web.rate=d.rate;
                    if(web.seconds==0)web.seconds=(int)p.duration();
                }
                CardText.render(first,web,file!=null?file:api,codecs,original);
            }
            result.add(first);
        }
        return result;
    }
}
