package np.stream.kick

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.app
import com.lagradost.cloudstream3.mainPageOf
import com.lagradost.cloudstream3.network.CloudflareKiller
import com.lagradost.cloudstream3.newHomePageResponse
import com.lagradost.cloudstream3.newLiveSearchResponse
import com.lagradost.cloudstream3.newLiveStreamLoadResponse
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import java.net.URLEncoder

/** Public live streams from kick.com, using the same JSON the Kick website uses. */
class KickProvider : MainAPI() {
    override var mainUrl = "https://kick.com"
    override var name = "Kick Live"
    override var lang = "en"
    override val hasMainPage = true
    override val supportedTypes = setOf(TvType.Live)

    companion object {
        const val POSTER = "https://santoshkumaradhikari.com.np/stream/repo/img/kick.png"
        val HEADERS = mapOf(
            "Accept" to "application/json",
            "User-Agent" to "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36",
            "Referer" to "https://kick.com/",
        )
        private val mapper = ObjectMapper()
        private val cfKiller by lazy { CloudflareKiller() }
    }

    override val mainPage = mainPageOf(
        "top:en" to "Top live on Kick (English)",
        "search:nepal|nepali" to "Nepali streamers",
        "search:india|hindi" to "Indian and Hindi streamers",
        "top:es" to "Top live (Spanish)",
    )

    private suspend fun json(url: String): JsonNode? {
        return try {
            var r = app.get(url, headers = HEADERS)
            if (r.code == 403 || r.code == 503) r = app.get(url, headers = HEADERS, interceptor = cfKiller)
            if (r.code in 200..299) mapper.readTree(r.text) else null
        } catch (_: Throwable) { null }
    }

    private fun channelUrl(slug: String) = "$mainUrl/$slug"
    private fun slugOf(url: String) = url.trimEnd('/').substringAfterLast("/").substringBefore("?")
    private fun pic(user: JsonNode) =
        listOf("profile_pic", "profilePic", "profilepic").map { user.path(it).asText("") }.firstOrNull { it.startsWith("http") }

    private fun result(slug: String, title: String, live: Boolean, poster: String?): SearchResponse =
        newLiveSearchResponse((if (live) "🔴 " else "") + title, channelUrl(slug), TvType.Live) { this.posterUrl = poster ?: POSTER }

    private suspend fun searchChannels(word: String): List<Pair<Boolean, SearchResponse>> {
        val root = json("$mainUrl/api/search?searched_word=${URLEncoder.encode(word, "UTF-8")}") ?: return emptyList()
        return root.path("channels").mapNotNull { c ->
            val slug = c.path("slug").asText("")
            if (slug.isEmpty()) return@mapNotNull null
            val live = c.path("isLive").asBoolean(false) || c.path("is_live").asBoolean(false)
            val user = c.path("user")
            live to result(slug, user.path("username").asText(slug), live, pic(user))
        }
    }

    private suspend fun topLive(language: String, page: Int): List<SearchResponse> {
        val root = json("$mainUrl/stream/livestreams/$language?page=$page&limit=24&sort=desc") ?: return emptyList()
        val items = if (root.isArray) root else root.path("data")
        return items.mapNotNull { s ->
            val ch = s.path("channel")
            val slug = ch.path("slug").asText("").ifEmpty { s.path("slug").asText("") }
            if (slug.isEmpty()) return@mapNotNull null
            val viewers = s.path("viewer_count").asInt(0)
            val title = ch.path("user").path("username").asText(slug) + if (viewers > 0) " · $viewers watching" else ""
            val thumb = s.path("thumbnail").let { t -> t.path("src").asText("").ifEmpty { t.path("url").asText("") } }
            result(slug, title, true, thumb.takeIf { it.startsWith("http") } ?: pic(ch.path("user")))
        }
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val key = request.data
        val list = if (key.startsWith("top:")) {
            topLive(key.removePrefix("top:"), page)
        } else {
            if (page > 1) emptyList()
            else {
                val found = mutableListOf<Pair<Boolean, SearchResponse>>()
                for (word in key.removePrefix("search:").split("|")) found += searchChannels(word)
                found.distinctBy { it.second.url }.sortedByDescending { it.first }.map { it.second }
            }
        }
        return newHomePageResponse(request, list, key.startsWith("top:") && list.isNotEmpty())
    }

    override suspend fun search(query: String): List<SearchResponse> =
        if (query.isBlank()) emptyList()
        else searchChannels(query.trim()).sortedByDescending { it.first }.map { it.second }

    override suspend fun load(url: String): LoadResponse {
        val slug = slugOf(url)
        val c = json("$mainUrl/api/v2/channels/$slug") ?: throw RuntimeException("Kick did not answer. Try again in a minute.")
        val user = c.path("user")
        val name = user.path("username").asText(slug)
        val live = c.path("livestream")
        val isLive = live.isObject
        val thumb = live.path("thumbnail").path("url").asText("")
        return newLiveStreamLoadResponse(name, channelUrl(slug), slug) {
            this.posterUrl = thumb.takeIf { it.startsWith("http") } ?: pic(user) ?: POSTER
            this.plot = if (isLive) {
                val cats = live.path("categories").mapNotNull { it.path("name").asText("").ifEmpty { null } }
                listOf("LIVE now", "${live.path("viewer_count").asInt(0)} watching", live.path("session_title").asText(""), cats.joinToString(", "))
                    .filter { it.isNotBlank() }.joinToString(" · ")
            } else "$name is offline right now. Come back when the channel is live."
            this.tags = listOf("Kick", if (isLive) "Live" else "Offline")
        }
    }

    override suspend fun loadLinks(
        data: String, isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit, callback: (ExtractorLink) -> Unit
    ): Boolean {
        val c = json("$mainUrl/api/v2/channels/${slugOf(data)}") ?: return false
        if (!c.path("livestream").isObject) return false
        val url = c.path("playback_url").asText("")
        if (!url.startsWith("http")) return false
        callback(newExtractorLink("Kick", "Kick live", url, ExtractorLinkType.M3U8) {
            this.referer = "https://kick.com/"
            this.quality = Qualities.Unknown.value
        })
        return true
    }
}
