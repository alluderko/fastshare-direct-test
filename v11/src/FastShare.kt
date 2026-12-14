package sk.fsd.v11

import android.content.Context
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.metaproviders.TmdbProvider
import kotlin.coroutines.Continuation

class FastShare : Plugin() {
    override fun load(ctx: Context) {
        registerMainAPI(Probe())
    }
}

// Nuvio TV 1.1.1's Test calls loadLinks directly. Normal playback first calls
// load(). Returning null keeps the pairing prompt out of normal film browsing.
class Probe : TmdbProvider() {
    override fun getName() = "FastShare Direct V11.2"
    override fun load(url: String?, c: Continuation<*>?): Any? = null
    override fun loadLinks(data: String?, cast: Boolean, sub: Function1<*, *>?,
                           link: Function1<*, *>?, c: Continuation<*>?): Any {
        Panel.open()
        return false // The test panel owns playback. Do not generate fake stream cards.
    }
}
