package np.stream.worldradio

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
import com.lagradost.cloudstream3.newHomePageResponse
import com.lagradost.cloudstream3.newLiveSearchResponse
import com.lagradost.cloudstream3.newLiveStreamLoadResponse
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import java.net.URLEncoder

/** Hindi and English live radio from Radio Browser (https://www.radio-browser.info),
 *  a free, open directory of internet radio stations run by volunteers. */
class WorldRadioProvider : MainAPI() {
    override var mainUrl = "https://www.radio-browser.info"
    override var name = "Hindi & English Radio"
    override var lang = "hi"
    override val hasMainPage = true
    override val supportedTypes = setOf(TvType.Live)

    companion object {
        // Radio Browser asks apps to spread requests over its mirror servers.
        val SERVERS = listOf(
            "https://de1.api.radio-browser.info", "https://de2.api.radio-browser.info",
            "https://fi1.api.radio-browser.info", "https://all.api.radio-browser.info"
        )
        const val POSTER = "https://santoshkumaradhikari.com.np/stream/repo/img/world-radio.png"
        const val PAGE = 60
        val HEADERS = mapOf("User-Agent" to "NepalStream/1.0 (santoshkumaradhikari.com.np)")
        private val mapper = ObjectMapper()
    }

    override val mainPage = mainPageOf(
        "language=hindi" to "Top Hindi radio",
        "tag=bollywood" to "Bollywood music",
        "countrycode=IN" to "Radio from India",
        "tag=devotional" to "Bhajan and devotional",
        "language=english" to "Top English radio",
        "tag=news&language=english" to "English news radio",
        "countrycode=GB" to "Radio from the UK",
        "countrycode=US" to "Radio from the USA",
        "countrycode=NP" to "Nepal (Radio Browser list)",
    )

    private suspend fun api(path: String): JsonNode? {
        for (s in SERVERS) {
            try {
                val r = app.get("$s$path", headers = HEADERS)
                if (r.code in 200..299) return mapper.readTree(r.text)
            } catch (_: Throwable) { }
        }
        return null
    }

    private fun urlOf(uuid: String) = "$mainUrl/history/$uuid"
    private fun uuidOf(url: String) = url.trimEnd('/').substringAfterLast("/")
    private fun posterOf(n: JsonNode) = n.path("favicon").asText("").takeIf { it.startsWith("http") } ?: POSTER

    private fun toResult(n: JsonNode): SearchResponse =
        newLiveSearchResponse(n.path("name").asText("Radio").trim(), urlOf(n.path("stationuuid").asText()), TvType.Live) {
            this.posterUrl = posterOf(n)
        }

    private suspend fun stations(query: String, page: Int): List<JsonNode> {
        val offset = (page - 1) * PAGE
        val root = api("/json/stations/search?$query&hidebroken=true&order=clickcount&reverse=true&limit=$PAGE&offset=$offset")
            ?: return emptyList()
        return root.filter { it.path("stationuuid").asText().isNotEmpty() }
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val list = stations(request.data, page)
        return newHomePageResponse(request, list.map { toResult(it) }, list.size >= PAGE)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        if (q.isEmpty()) return emptyList()
        return stations("name=$q", 1).map { toResult(it) }
    }

    override suspend fun load(url: String): LoadResponse {
        val uuid = uuidOf(url)
        val n = api("/json/stations/byuuid/$uuid")?.firstOrNull() ?: throw RuntimeException("Station not found")
        val bits = listOf(
            n.path("country").asText(""), n.path("language").asText(""),
            n.path("codec").asText("") + (n.path("bitrate").asInt(0).takeIf { it > 0 }?.let { " $it kbps" } ?: ""),
        ).filter { it.isNotBlank() }
        return newLiveStreamLoadResponse(n.path("name").asText("Radio").trim(), url, uuid) {
            this.posterUrl = posterOf(n)
            this.plot = (bits + listOfNotNull(n.path("homepage").asText("").takeIf { it.isNotBlank() })).joinToString(" · ")
            this.tags = n.path("tags").asText("").split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(6)
        }
    }

    override suspend fun loadLinks(
        data: String, isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit, callback: (ExtractorLink) -> Unit
    ): Boolean {
        val uuid = uuidOf(data)
        // /json/url/ also counts a "click", which is how Radio Browser ranks popular stations.
        val clicked = api("/json/url/$uuid")?.path("url")?.asText("").orEmpty()
        val n = api("/json/stations/byuuid/$uuid")?.firstOrNull()
        val urls = listOf(clicked, n?.path("url_resolved")?.asText("").orEmpty(), n?.path("url")?.asText("").orEmpty())
            .filter { it.startsWith("http") }.distinct()
        if (urls.isEmpty()) return false
        val name = n?.path("name")?.asText("Radio")?.trim() ?: "Radio"
        val hls = n?.path("hls")?.asInt(0) == 1
        urls.forEachIndexed { i, u ->
            callback(
                newExtractorLink(
                    source = "Radio Browser ${i + 1}",
                    name = "$name · link ${i + 1}",
                    url = u,
                    type = if (hls || u.contains(".m3u8")) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO,
                ) { this.quality = Qualities.Unknown.value }
            )
        }
        return true
    }
}
