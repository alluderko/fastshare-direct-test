package sk.fsd.v11

import android.content.Context
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.metaproviders.TmdbProvider
import com.lagradost.cloudstream3.MovieLoadResponse
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED

class FastShare : Plugin() {
    override fun load(ctx: Context) {
        registerMainAPI(Probe(ctx.applicationContext))
    }
}

class Probe(private val context: Context) : TmdbProvider() {
    override fun getName() = Release.NAME
    override fun getUseMetaLoadResponse() = true

    private fun tag(value: Any?, id: Int, started: Long): Any? {
        val titleMs = (System.nanoTime() - started) / 1000000L
        when (value) {
            is MovieLoadResponse -> value.dataUrl = Cards.encode(value.name, value.year, null, null, value.duration, id, null, null, titleMs)
            is TvSeriesLoadResponse -> for (ep in value.episodes) {
                Titles.remember(id, ep.season, ep.episode, ep.name)
                ep.data = if (ep.season != null && ep.episode != null)
                    Cards.encode(value.name, value.year, ep.season, ep.episode, ep.runTime, id, ep.name, ep.date, titleMs) else "FSD14:"
            }
            else -> { Panel.Pref(context).report("C2 · chýbajú údaje o titule");return null }
        }
        Panel.Pref(context).report("C3 · titul načítaný")
        return value
    }

    // Only the normal Nuvio path calls load. Its second input is a TMDB URL.
    // Decorate both immediate and suspended results before the host picks an episode.
    @Suppress("UNCHECKED_CAST")
    override fun load(url: String?, c: Continuation<*>?): Any? {
        if (url == null || c == null || !url.matches(Regex("https://www\\.themoviedb\\.org/(movie|tv)/[0-9]{1,10}"))) return null
        if (!Panel.Pref(context).cards() || (!Panel.Pref(context).skt() && !Vault(context).saved() && !Vault(context,true).saved())) return null
        Panel.Pref(context).report("C1 · načítanie titulu z TMDB")
        val id = url.substringAfterLast("/").toIntOrNull() ?: return null
        Lookup.live.warm(id, url.contains("/tv/"))
        val started = System.nanoTime()
        val wrapped = object : Continuation<Any?> {
            override val context = c.context
            override fun resumeWith(result: Result<Any?>) {
                (c as Continuation<Any?>).resumeWith(result.mapCatching { tag(it, id, started) })
            }
        }
        val value = super.load(url, wrapped)
        return if (value === COROUTINE_SUSPENDED) value else tag(value, id, started)
    }

    @Suppress("UNCHECKED_CAST")
    override fun loadLinks(data: String?, cast: Boolean, sub: Function1<*, *>?,
                           link: Function1<*, *>?, c: Continuation<*>?): Any {
        if (cast) return false
        if (data == null || !data.startsWith("FSD14:")) {
            Panel.open()
            return false
        }
        val prefs = Panel.Pref(context)
        val vault = Vault(context)
        val ws = Vault(context,true)
        if (link == null || !prefs.cards() || (!prefs.skt() && !vault.saved() && !ws.saved())) return false
        var history = ""
        var count = 0
        val start = System.nanoTime()
        var searchMs = 0L
        var titleTime = ""
        var sktStatus = ""
        try {
            prefs.report("C4 · vyhľadávanie zdrojov")
            val t = Cards.Target(data)
            if (t.titleMs >= 0) titleTime = "titul ${t.titleMs} ms · "
            val key = Recent.key(t)
            t.recent = prefs.recent(key)
            val access = prefs.access(vault)
            val filter = prefs.filter()
            val batch = Details.Batch(access)
            val tasks = mutableListOf<Skt.Task>()
            if (prefs.skt()) tasks.add(Skt.live.start(data, t.recent, t.query(), Skt.Session()))
            var picks = if (vault.saved() || ws.saved()) Lookup.live.find(t, vault.saved(), ws.saved()) { early -> batch.startPages(early) }
                        else emptyList<Cards.Pick>()
            if (tasks.isNotEmpty() && prefs.skt()) {
                t.names.values.firstOrNull { Cards.norm(it) != t.key }?.let {
                    tasks.add(Skt.live.start(data, t.recent, t.query(it), Skt.Session()))
                }
            }
            searchMs = (System.nanoTime() - start) / 1000000L
            if (picks.isNotEmpty() && prefs.cards()) {
                prefs.report("C6 · ${titleTime}hľadanie $searchMs ms · načítavam stopy")
                picks = batch.finish(picks, filter, prefs.audioCodecs(), prefs.filename())
            }
            if (tasks.isNotEmpty() && prefs.skt() && prefs.cards()) {
                Skt.await(tasks, start, picks.isEmpty(), t.recent)
                if (prefs.skt()) {
                    try {
                        picks = Skt.merge(t, picks, tasks, prefs.audioCodecs(), prefs.filename())
                        sktStatus = Skt.diagnostic(tasks)
                    } catch (_: Exception) { sktStatus = " · SKT chyba spracovania" }
                }
            }
            if (prefs.format()) picks.forEach { CardText.format(it) }
            if (picks.isEmpty()) prefs.report("C5 · ${titleTime}hľadanie $searchMs ms · bez zdrojov$sktStatus")
            if (picks.isEmpty() || !prefs.cards() || (!prefs.skt() && !vault.saved() && !ws.saved())) return false
            prefs.report("C6 · príprava zdrojov")
            history = when {
                picks.firstOrNull()?.last == true -> "naposledy na 1. mieste"
                t.recent.isNotEmpty() -> "posledný zdroj mimo výsledkov"
                else -> "bez záznamu na tejto TV"
            }
            val bridge = Bridge.obtain { file ->
                if (!prefs.cards() || (!prefs.skt() && !vault.saved() && !ws.saved())) throw java.io.IOException()
                if (file.skt()) {
                    if (!prefs.skt()) throw java.io.IOException()
                    Reader(file, null)
                } else if (file.webshare()) {
                    try {
                        Reader(file.playback(ws.read()), null)
                    } catch (e: Exception) {
                        prefs.report("Webshare · odkaz sa nepodarilo získať. Skontroluj reláciu a dostupnosť súboru.")
                        throw java.io.IOException()
                    }
                } else Reader(file, vault.read())
            }
            for (p in picks) {
                val account = if (p.video.webshare()) ws else vault
                if (if (p.video.skt()) !prefs.skt() else !account.saved()) continue
                val item = Recent.file(p.video)
                val local = bridge.add(p.video) { prefs.played(key, item) }
                val entry = ExtractorLink(p.name, p.label, local, "", p.quality,
                    ExtractorLinkType.VIDEO, emptyMap(), null)
                (link as Function1<ExtractorLink, *>).invoke(entry)
                count++
            }
        } catch (_: Exception) {
            // Keep the last stage code. Never propagate URLs, account headers or raw service responses.
        }
        if (count > 0) {
            val infoMs = (System.nanoTime() - start) / 1000000L - searchMs
            prefs.report("C7 · $history · $count zdrojov · ${titleTime}hľadanie $searchMs ms · príprava $infoMs ms$sktStatus")
        }
        return count > 0
    }
}
