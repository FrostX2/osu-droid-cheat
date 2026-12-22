package com.osudroid.beatmaplisting.mirrors

import com.osudroid.beatmaplisting.BeatmapMirrorBeatmapLinkHandler
import com.osudroid.beatmaplisting.BeatmapMirrorBeatmapsetLinkHandler
import com.osudroid.beatmaplisting.BeatmapMirrorDownloadRequestModel
import com.osudroid.beatmaplisting.BeatmapMirrorPreviewRequestModel
import com.osudroid.beatmaplisting.BeatmapMirrorSearchRequestModel
import com.osudroid.beatmaplisting.BeatmapMirrorSearchResponseModel
import com.osudroid.beatmaplisting.BeatmapModel
import com.osudroid.beatmaplisting.BeatmapSetModel
import com.osudroid.beatmaplisting.fetchMirrorJson
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import ru.nsu.ccfit.zuev.osu.RankedStatus

/** Sayobot (Sayo) mirror implementation. API reference: https://api.sayobot.cn/ */
class SayoSearchRequestModel : BeatmapMirrorSearchRequestModel {
    override fun invoke(
        query: String,
        offset: Int,
        limit: Int,
        sort: BeatmapMirrorSearchRequestModel.SortType,
        order: BeatmapMirrorSearchRequestModel.OrderType,
        status: RankedStatus?
    ): HttpUrl = "https://api.sayobot.cn/beatmaplist".toHttpUrl().newBuilder()
        .addQueryParameter("limit", limit.toString())
        .addQueryParameter("offset", offset.toString())
        .addQueryParameter("type", if (query.isBlank()) "1" else "4")
        .addQueryParameter("mode", "1") // osu!standard
        .apply {
            if (query.isNotBlank()) addQueryParameter("keyword", query)
            status?.let { addQueryParameter("class", it.toSayoClass().toString()) }
        }
        .build()

    private fun RankedStatus.toSayoClass() = when (this) {
        RankedStatus.ranked, RankedStatus.approved -> 1
        RankedStatus.qualified -> 2
        RankedStatus.loved -> 4
        RankedStatus.pending, RankedStatus.workInProgress -> 8
        RankedStatus.graveyard -> 16
    }
}

class SayoSearchResponseModel : BeatmapMirrorSearchResponseModel {
    override fun invoke(response: Any): MutableList<BeatmapSetModel> {
        val data = (response as JSONObject).optJSONArray("data") ?: JSONArray()
        return MutableList(data.length()) { index -> parseSearchItem(data.getJSONObject(index)) }
            .filter { it.beatmaps.isNotEmpty() || it.id > 0L }
            .toMutableList()
    }

    private fun parseSearchItem(json: JSONObject): BeatmapSetModel {
        val title = json.optString("title", "Unknown")
        val artist = json.optString("artist", "Unknown")
        return BeatmapSetModel(
            id = json.getLong("sid"),
            title = title,
            titleUnicode = json.optString("titleU").takeUnless(String::isBlank) ?: title,
            artist = artist,
            artistUnicode = json.optString("artistU").takeUnless(String::isBlank) ?: artist,
            status = RankedStatus.valueOf(json.optInt("approved", 0)),
            creator = json.optString("creator", "Unknown"),
            thumbnail = null,
            // Sayobot's list endpoint returns set metadata only. Difficulty details are fetched when a direct link is
            // opened; the card can still show the status and offer a set download without N extra requests per page.
            beatmaps = emptyList(),
            hasVideo = false
        )
    }
}

class SayoBeatmapLinkHandler(
    private val fetch: (HttpUrl) -> JSONObject = ::fetchMirrorJson
) : BeatmapMirrorBeatmapLinkHandler {
    override fun invoke(beatmapId: Long): BeatmapSetModel {
        val data = fetch("https://api.sayobot.cn/beatmapinfo?0=$beatmapId".toHttpUrl())
            .getJSONArray("data")
        require(data.length() > 0) { "Sayo returned no data for beatmap $beatmapId" }
        return SayoBeatmapsetLinkHandler(fetch).invoke(data.getJSONObject(0).getLong("sid"))
    }
}

class SayoBeatmapsetLinkHandler(
    private val fetch: (HttpUrl) -> JSONObject = ::fetchMirrorJson
) : BeatmapMirrorBeatmapsetLinkHandler {
    override fun invoke(beatmapSetId: Long): BeatmapSetModel {
        val data = fetch("https://api.sayobot.cn/beatmapinfo?1=$beatmapSetId".toHttpUrl())
            .getJSONArray("data")
        require(data.length() > 0) { "Sayo returned no data for beatmap set $beatmapSetId" }

        val first = data.getJSONObject(0)
        val title = first.optString("title", "Unknown")
        val artist = first.optString("artist", "Unknown")
        val status = when {
            first.has("approved") -> RankedStatus.valueOf(first.getInt("approved"))
            first.optLong("ranked") > 0L -> RankedStatus.ranked
            else -> RankedStatus.pending
        }

        val beatmaps = (0 until data.length()).mapNotNull { index ->
            val item = data.getJSONObject(index)
            if (item.optInt("mode", 0) != 0) return@mapNotNull null
            BeatmapModel(
                id = item.getLong("bid"),
                version = item.optString("version", "Unknown"),
                starRating = item.optDouble("star", 0.0),
                ar = item.optDouble("AR", 0.0),
                cs = item.optDouble("CS", 0.0),
                hp = item.optDouble("HP", 0.0),
                od = item.optDouble("OD", 0.0),
                bpm = item.optDouble("BPM", 0.0),
                lengthSec = item.optLong("length", 0L),
                circleCount = 0,
                sliderCount = 0,
                spinnerCount = 0
            )
        }.sortedBy(BeatmapModel::starRating)

        return BeatmapSetModel(
            id = beatmapSetId,
            title = title,
            titleUnicode = first.optString("titleU").takeUnless(String::isBlank) ?: title,
            artist = artist,
            artistUnicode = first.optString("artistU").takeUnless(String::isBlank) ?: artist,
            status = status,
            creator = first.optString("creator", "Unknown"),
            thumbnail = null,
            beatmaps = beatmaps,
            hasVideo = (0 until data.length()).any { !data.getJSONObject(it).optString("video").isNullOrBlank() }
        )
    }
}

class SayoDownloadRequestModel : BeatmapMirrorDownloadRequestModel {
    override fun invoke(beatmapSetId: Long, withVideo: Boolean): HttpUrl =
        "https://dl.sayobot.cn/beatmaps/$beatmapSetId.osz".toHttpUrl()
}

class SayoPreviewRequestModel : BeatmapMirrorPreviewRequestModel {
    override fun invoke(beatmapId: Long): HttpUrl =
        "https://cdn.sayobot.cn:25225/preview/$beatmapId.mp3".toHttpUrl()
}
