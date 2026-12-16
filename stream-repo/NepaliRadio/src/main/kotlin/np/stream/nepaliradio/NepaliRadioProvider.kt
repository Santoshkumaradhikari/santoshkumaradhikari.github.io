package np.stream.nepaliradio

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

/** Nepali FM and online radio. The station list is a JSON file on santoshkumaradhikari.com.np,
 *  so stations can be added or fixed without releasing a new version of this extension. */
class NepaliRadioProvider : MainAPI() {
    override var mainUrl = "https://santoshkumaradhikari.com.np"
    override var name = "Nepali Radio"
    override var lang = "ne"
    override val hasMainPage = true
    override val hasQuickSearch = true
    override val supportedTypes = setOf(TvType.Live)

    data class Station(
        val id: String, val name: String, val freq: Double, val place: String,
        val province: Int, val group: String, val popular: Boolean, val links: List<String>
    )

    companion object {
        const val DATA = "https://santoshkumaradhikari.com.np/stream/repo/data/nepal-radio.json"
        const val POSTER = "https://santoshkumaradhikari.com.np/stream/repo/img/nepali-radio.png"
        val PROVINCES = listOf("", "Koshi", "Madhesh", "Bagmati", "Gandaki", "Lumbini", "Karnali", "Sudurpashchim")
        private val mapper = ObjectMapper()
        private var cache: List<Station>? = null
        private var cacheAt = 0L
        private const val CACHE_MS = 6 * 60 * 60 * 1000L // stations are fixed on the website; pick up changes without a restart
    }

    override val mainPage = mainPageOf(
        "popular" to "Popular in Nepal",
        "ktm" to "Kathmandu Valley",
        "news" to "News and talk",
        "music" to "Music, bhajan and entertainment",
        "online" to "Online radio and Nepalis abroad",
        "p1" to "Koshi Province",
        "p2" to "Madhesh Province",
        "p3" to "Bagmati Province",
        "p4" to "Gandaki Province",
        "p5" to "Lumbini Province",
        "p6" to "Karnali Province",
        "p7" to "Sudurpashchim Province",
        "p0" to "Other local stations",
    )

    private suspend fun stations(): List<Station> {
        cache?.let { if (System.currentTimeMillis() - cacheAt < CACHE_MS) return it }
        val root = mapper.readTree(app.get(DATA).text)
        val list = root.map { n ->
            Station(
                id = n.path("id").asText(),
                name = n.path("n").asText(),
                freq = n.path("f").asDouble(0.0),
                place = n.path("p").asText(""),
                province = n.path("v").asInt(0),
                group = n.path("g").asText(""),
                popular = n.path("pop").asBoolean(false),
                links = n.path("l").map { it.asText() }.filter { it.isNotBlank() },
            )
        }.filter { it.links.isNotEmpty() }
        cache = list
        cacheAt = System.currentTimeMillis()
        return list
    }

    private fun urlOf(s: Station) = "$mainUrl/radio/?station=${s.id}"
    private fun idOf(url: String) = url.substringAfter("station=").substringBefore("&")

    private fun freqText(s: Station) =
        if (s.freq > 0) "FM ${if (s.freq % 1.0 == 0.0) s.freq.toInt().toString() else s.freq.toString()} MHz" else "Online radio"

    private fun toResult(s: Station): SearchResponse =
        newLiveSearchResponse(s.name, urlOf(s), TvType.Live) { this.posterUrl = POSTER }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val all = stations()
        val list = when (val key = request.data) {
            "popular" -> all.filter { it.popular }
            "ktm", "news", "music", "online" -> all.filter { it.group == key }
            else -> {
                val p = key.removePrefix("p").toIntOrNull() ?: -1
                all.filter { it.province == p && it.group == "local" }
            }
        }
        return newHomePageResponse(request, list.map { toResult(it) }, false)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return stations().filter {
            it.name.lowercase().contains(q) || it.place.lowercase().contains(q) ||
                freqText(it).lowercase().contains(q) || PROVINCES.getOrElse(it.province) { "" }.lowercase().contains(q)
        }.map { toResult(it) }
    }

    override suspend fun quickSearch(query: String): List<SearchResponse> = search(query)

    override suspend fun load(url: String): LoadResponse {
        val s = stations().firstOrNull { it.id == idOf(url) } ?: throw RuntimeException("Station not found")
        val where = listOf(s.place, PROVINCES.getOrElse(s.province) { "" }.let { if (it.isEmpty()) "" else "$it Province" })
            .filter { it.isNotBlank() }.joinToString(", ")
        return newLiveStreamLoadResponse(s.name, url, url) {
            this.posterUrl = POSTER
            this.plot = listOf(freqText(s), where, "${s.links.size} stream link${if (s.links.size > 1) "s" else ""} (if one does not play, pick the next source)")
                .filter { it.isNotBlank() }.joinToString(" · ")
            this.tags = listOf("Nepali radio", freqText(s)) + listOfNotNull(PROVINCES.getOrNull(s.province)?.takeIf { it.isNotEmpty() })
        }
    }

    override suspend fun loadLinks(
        data: String, isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit, callback: (ExtractorLink) -> Unit
    ): Boolean {
        val s = stations().firstOrNull { it.id == idOf(data) } ?: return false
        s.links.forEachIndexed { i, link ->
            callback(
                newExtractorLink(
                    source = "${s.name} ${i + 1}",
                    name = "${s.name} · link ${i + 1}",
                    url = link,
                    type = if (link.contains(".m3u8")) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO,
                ) {
                    this.quality = Qualities.Unknown.value
                }
            )
        }
        return true
    }
}
