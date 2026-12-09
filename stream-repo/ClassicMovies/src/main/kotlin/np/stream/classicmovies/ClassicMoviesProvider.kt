package np.stream.classicmovies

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
import com.lagradost.cloudstream3.newMovieLoadResponse
import com.lagradost.cloudstream3.newMovieSearchResponse
import com.lagradost.cloudstream3.newSubtitleFile
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink
import java.net.URLEncoder

/** Public-domain films hosted by the Internet Archive (archive.org), a non-profit library. */
class ClassicMoviesProvider : MainAPI() {
    override var mainUrl = "https://archive.org"
    override var name = "Classic Movies (Internet Archive)"
    override var lang = "en"
    override val hasMainPage = true
    override val supportedTypes = setOf(TvType.Movie, TvType.Cartoon)

    companion object {
        const val PAGE = 40
        private val mapper = ObjectMapper()
        const val FILMS = "collection:(feature_films) AND mediatype:(movies)"
    }

    override val mainPage = mainPageOf(
        FILMS to "Most watched classic films",
        "$FILMS AND subject:(comedy)" to "Comedy",
        "$FILMS AND subject:(noir)" to "Film noir and crime",
        "$FILMS AND subject:(western)" to "Westerns",
        "$FILMS AND subject:(horror)" to "Horror",
        "$FILMS AND subject:(\"science fiction\" OR sci-fi)" to "Science fiction",
        "$FILMS AND subject:(war)" to "War films",
        "collection:(silent_films) AND mediatype:(movies)" to "Silent films",
        "collection:(classic_cartoons) AND mediatype:(movies)" to "Classic cartoons",
    )

    private suspend fun json(url: String): JsonNode? = try {
        val r = app.get(url)
        if (r.code in 200..299) mapper.readTree(r.text) else null
    } catch (_: Throwable) { null }

    private fun itemUrl(id: String) = "$mainUrl/details/$id"
    private fun idOf(url: String) = url.trimEnd('/').substringAfterLast("/").substringBefore("?")
    private fun posterOf(id: String) = "$mainUrl/services/img/$id"

    private suspend fun find(query: String, page: Int): List<SearchResponse> {
        val q = URLEncoder.encode(query, "UTF-8")
        val root = json(
            "$mainUrl/advancedsearch.php?q=$q&fl%5B%5D=identifier&fl%5B%5D=title&fl%5B%5D=year" +
                "&sort%5B%5D=downloads+desc&rows=$PAGE&page=$page&output=json"
        ) ?: return emptyList()
        return root.path("response").path("docs").mapNotNull { d ->
            val id = d.path("identifier").asText("")
            if (id.isEmpty()) return@mapNotNull null
            val title = d.path("title").let { if (it.isArray) it.path(0).asText("") else it.asText("") }.ifEmpty { id.replace('_', ' ') }
            val cartoon = query.contains("cartoons")
            newMovieSearchResponse(title, itemUrl(id), if (cartoon) TvType.Cartoon else TvType.Movie) {
                this.posterUrl = posterOf(id)
                this.year = d.path("year").asText("").take(4).toIntOrNull()
            }
        }
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val list = find(request.data, page)
        return newHomePageResponse(request, list, list.size >= PAGE)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val words = query.trim().replace("\"", "")
        if (words.isEmpty()) return emptyList()
        return find("title:($words) AND (collection:(feature_films) OR collection:(silent_films) OR collection:(classic_cartoons)) AND mediatype:(movies)", 1)
    }

    private fun text(n: JsonNode): String =
        (if (n.isArray) n.joinToString(" ") { it.asText("") } else n.asText(""))
            .replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()

    private fun videoFiles(meta: JsonNode): List<JsonNode> =
        meta.path("files").filter { f ->
            val name = f.path("name").asText("").lowercase()
            val fmt = f.path("format").asText("").lowercase()
            name.endsWith(".mp4") || fmt.contains("mpeg4") || fmt.contains("h.264")
        }.sortedByDescending { it.path("size").asText("0").toLongOrNull() ?: 0L }

    override suspend fun load(url: String): LoadResponse {
        val id = idOf(url)
        val meta = json("$mainUrl/metadata/$id") ?: throw RuntimeException("Internet Archive did not answer")
        val m = meta.path("metadata")
        val title = text(m.path("title")).ifEmpty { id }
        return newMovieLoadResponse(title, itemUrl(id), TvType.Movie, id) {
            this.posterUrl = posterOf(id)
            this.plot = text(m.path("description")).take(2000).ifEmpty { null }
            this.year = text(m.path("year")).ifEmpty { text(m.path("date")) }.take(4).toIntOrNull()
            this.tags = m.path("subject").let { s -> if (s.isArray) s.map { it.asText("") } else s.asText("").split(";") }
                .map { it.trim() }.filter { it.isNotEmpty() }.take(8)
        }
    }

    override suspend fun loadLinks(
        data: String, isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit, callback: (ExtractorLink) -> Unit
    ): Boolean {
        val id = idOf(data)
        val meta = json("$mainUrl/metadata/$id") ?: return false
        val files = videoFiles(meta)
        for (f in files.take(4)) {
            val name = f.path("name").asText()
            val fmt = f.path("format").asText("MP4")
            val h = f.path("height").asText("").toIntOrNull()
            callback(
                newExtractorLink("Internet Archive", "Internet Archive · $fmt", "$mainUrl/download/$id/${encodePath(name)}", ExtractorLinkType.VIDEO) {
                    this.quality = h ?: if (fmt.contains("512Kb", true)) Qualities.P360.value else Qualities.Unknown.value
                }
            )
        }
        for (s in meta.path("files").filter { it.path("name").asText("").lowercase().endsWith(".srt") }) {
            val name = s.path("name").asText()
            subtitleCallback(newSubtitleFile("English", "$mainUrl/download/$id/${encodePath(name)}"))
        }
        return files.isNotEmpty()
    }

    private fun encodePath(name: String) = name.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
}
