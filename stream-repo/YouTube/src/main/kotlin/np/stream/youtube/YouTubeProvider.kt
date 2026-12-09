package np.stream.youtube

import com.lagradost.cloudstream3.HomePageResponse
import com.lagradost.cloudstream3.LoadResponse
import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MainPageRequest
import com.lagradost.cloudstream3.SearchResponse
import com.lagradost.cloudstream3.SubtitleFile
import com.lagradost.cloudstream3.TvType
import com.lagradost.cloudstream3.mainPageOf
import com.lagradost.cloudstream3.newHomePageResponse
import com.lagradost.cloudstream3.newLiveSearchResponse
import com.lagradost.cloudstream3.newLiveStreamLoadResponse
import com.lagradost.cloudstream3.newMovieLoadResponse
import com.lagradost.cloudstream3.newMovieSearchResponse
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.loadExtractor
import com.lagradost.cloudstream3.utils.newExtractorLink
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

/** YouTube through NewPipe Extractor, which Nepal Stream already contains for trailers. */
class YouTubeProvider : MainAPI() {
    override var mainUrl = "https://www.youtube.com"
    override var name = "YouTube"
    override var lang = "ne"
    override val hasMainPage = true
    override val supportedTypes = setOf(TvType.Live, TvType.Others)

    override val mainPage = mainPageOf(
        "nepali news live" to "Nepali news · live",
        "nepali songs new" to "Nepali songs",
        "nepali full movie" to "Nepali full movies",
        "nepali comedy serial" to "Nepali comedy and serials",
        "nepali podcast" to "Nepali podcasts",
        "hindi news live" to "Hindi news · live",
        "bollywood songs new" to "Hindi and Bollywood songs",
        "english news live" to "English news · live",
        "english music hits" to "English music",
        "nursery rhymes kids songs" to "For kids",
    )

    private fun best(images: List<Image>?): String? = images?.maxByOrNull { it.width }?.url

    private fun searchYouTube(query: String): List<SearchResponse> {
        val ex = ServiceList.YouTube.getSearchExtractor(query, listOf("videos"), "")
        ex.fetchPage()
        return ex.initialPage.items.filterIsInstance<StreamInfoItem>().map { item ->
            val live = item.streamType == StreamType.LIVE_STREAM
            if (live) {
                newLiveSearchResponse("🔴 " + item.name, item.url, TvType.Live) { this.posterUrl = best(item.thumbnails) }
            } else {
                newMovieSearchResponse(item.name, item.url, TvType.Others) { this.posterUrl = best(item.thumbnails) }
            }
        }
    }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse =
        newHomePageResponse(request, searchYouTube(request.data), false)

    override suspend fun search(query: String): List<SearchResponse> =
        if (query.isBlank()) emptyList() else searchYouTube(query.trim())

    override suspend fun load(url: String): LoadResponse {
        val info = StreamInfo.getInfo(url)
        val plot = listOf(info.uploaderName.orEmpty(), info.textualUploadDate.orEmpty())
            .filter { it.isNotBlank() }.joinToString(" · ") + "\n\n" + info.description?.content.orEmpty().take(1500)
        return if (info.streamType == StreamType.LIVE_STREAM) {
            newLiveStreamLoadResponse(info.name, url, url) {
                this.posterUrl = best(info.thumbnails)
                this.plot = plot
                this.tags = listOfNotNull(info.uploaderName)
            }
        } else {
            newMovieLoadResponse(info.name, url, TvType.Others, url) {
                this.posterUrl = best(info.thumbnails)
                this.plot = plot
                this.tags = listOfNotNull(info.uploaderName)
                this.duration = (info.duration / 60).toInt().takeIf { it > 0 }
            }
        }
    }

    override suspend fun loadLinks(
        data: String, isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit, callback: (ExtractorLink) -> Unit
    ): Boolean {
        // First the app's own YouTube player (the one used for trailers).
        if (loadExtractor(data, subtitleCallback, callback)) return true
        // Fallback: ask NewPipe directly for a live HLS stream or a normal video file.
        val info = StreamInfo.getInfo(data)
        var found = false
        info.hlsUrl?.takeIf { it.isNotBlank() }?.let {
            callback(newExtractorLink("YouTube", "YouTube HLS", it, ExtractorLinkType.M3U8) { this.quality = Qualities.Unknown.value })
            found = true
        }
        for (v in info.videoStreams.filter { it.isUrl && !it.isVideoOnly }) {
            callback(newExtractorLink("YouTube", "YouTube ${v.resolution}", v.content, ExtractorLinkType.VIDEO) {
                this.quality = v.height.takeIf { h -> h > 0 } ?: Qualities.Unknown.value
            })
            found = true
        }
        return found
    }
}
