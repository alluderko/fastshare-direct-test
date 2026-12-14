package sk.fsd.v11;
import android.net.Uri;
import androidx.media3.datasource.BaseDataSource;
import androidx.media3.datasource.DataSpec;
import java.io.IOException;

// Media3 sees only a local identifier. Reader owns the HTTPS connection,
// validates redirects and never supplies account information to the player.
final class ExoSource extends BaseDataSource {
    private final Reader reader;
    private long position,remaining;
    private Uri uri;
    ExoSource(Reader reader){super(true);this.reader=reader;}
    @Override public long open(DataSpec spec)throws IOException{
        transferInitializing(spec);
        position=spec.position;
        remaining=reader.prepare(position);
        if(spec.length>=0)remaining=remaining<0?spec.length:Math.min(remaining,spec.length);
        uri=spec.uri;
        transferStarted(spec);
        return spec.length>=0?spec.length:remaining;
    }
    @Override public Uri getUri(){return uri;}
    @Override public int read(byte[] b,int off,int len)throws IOException{
        if(len==0)return 0;
        if(remaining==0)return -1;
        if(remaining>0)len=(int)Math.min(remaining,len);
        int n=reader.read(position,b,off,len);
        if(n>0){position+=n;if(remaining>0)remaining-=n;bytesTransferred(n);}
        return n;
    }
    @Override public void close(){
        // This one progressive source can be reopened on seek. The owner
        // closes Reader at end of playback, including failures and dismissal.
        if(uri!=null){uri=null;transferEnded();}
    }
}
