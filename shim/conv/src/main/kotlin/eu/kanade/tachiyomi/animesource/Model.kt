@file:Suppress("PropertyName", "unused")

package eu.kanade.tachiyomi.animesource.model

import okhttp3.Headers

// Stand-in copy of the anime extension API (the Aniyomi-style library): same names and members, without Compose,
// flows or Rx. The anime commands of the module (probe.AnimeRunner) are written against these.

interface SAnime : java.io.Serializable {
    var url: String
    var title: String
    var artist: String?
    var author: String?
    var description: String?
    var genre: String?
    var status: Int
    var thumbnail_url: String?
    var background_url: String?
    var update_strategy: AnimeUpdateStrategy
    var initialized: Boolean
    var fetch_type: FetchType
    var season_number: Double

    fun getGenres(): List<String>? {
        if (genre.isNullOrBlank()) return null
        return genre?.split(", ")?.map { it.trim() }?.filterNot { it.isBlank() }?.distinct()
    }

    fun copy(): SAnime = create().also {
        it.url = url; it.title = title; it.artist = artist; it.author = author; it.description = description
        it.genre = genre; it.status = status; it.thumbnail_url = thumbnail_url; it.background_url = background_url
        it.update_strategy = update_strategy; it.initialized = initialized; it.fetch_type = fetch_type; it.season_number = season_number
    }

    companion object {
        const val UNKNOWN = 0
        const val ONGOING = 1
        const val COMPLETED = 2
        const val LICENSED = 3
        const val PUBLISHING_FINISHED = 4
        const val CANCELLED = 5
        const val ON_HIATUS = 6
        fun create(): SAnime = SAnimeImpl()
    }
}

class SAnimeImpl : SAnime {
    override lateinit var url: String
    override lateinit var title: String
    override var artist: String? = null
    override var author: String? = null
    override var description: String? = null
    override var genre: String? = null
    override var status: Int = 0
    override var thumbnail_url: String? = null
    override var background_url: String? = null
    override var update_strategy: AnimeUpdateStrategy = AnimeUpdateStrategy.ALWAYS_UPDATE
    override var initialized: Boolean = false
    override var fetch_type: FetchType = FetchType.Episodes
    override var season_number: Double = -1.0
}

enum class AnimeUpdateStrategy { ALWAYS_UPDATE, ONLY_FETCH_ONCE }

enum class FetchType { Seasons, Episodes }

interface SEpisode : java.io.Serializable {
    var url: String
    var name: String
    var date_upload: Long
    var episode_number: Float
    var scanlator: String?
    var summary: String?
    var preview_url: String?
    var fillermark: Boolean

    fun copyFrom(other: SEpisode) {
        name = other.name; url = other.url; date_upload = other.date_upload; episode_number = other.episode_number
        scanlator = other.scanlator; summary = other.summary; preview_url = other.preview_url; fillermark = other.fillermark
    }

    companion object {
        fun create(): SEpisode = SEpisodeImpl()
    }
}

class SEpisodeImpl : SEpisode {
    override lateinit var url: String
    override lateinit var name: String
    override var date_upload: Long = 0
    override var episode_number: Float = -1f
    override var scanlator: String? = null
    override var summary: String? = null
    override var preview_url: String? = null
    override var fillermark: Boolean = false
}

class SAnimeEpisodeUpdate(val anime: SAnime, val episodes: List<SEpisode>)

class AnimesPage(val animes: List<SAnime>, val hasNextPage: Boolean)

data class Track(val url: String, val lang: String)

enum class ChapterType { Opening, Ending, Recap, MixedOp, Other }

data class TimeStamp(val start: Double, val end: Double, val name: String, val type: ChapterType = ChapterType.Other)

/** One playable address with what the player needs to open it. [videoUrl] is empty until the video is resolved. */
data class Video(
    val videoUrl: String = "",
    val videoTitle: String = "",
    val resolution: Int? = null,
    val bitrate: Int? = null,
    val headers: Headers? = null,
    val preferred: Boolean = false,
    val subtitleTracks: List<Track> = emptyList(),
    val audioTracks: List<Track> = emptyList(),
    val timestamps: List<TimeStamp> = emptyList(),
    val mpvArgs: List<Pair<String, String>> = emptyList(),
    val ffmpegStreamArgs: List<Pair<String, String>> = emptyList(),
    val ffmpegVideoArgs: List<Pair<String, String>> = emptyList(),
    val internalData: String = "",
    val initialized: Boolean = false,
) {
    /** The page the video address comes from (set by the old constructor; used to resolve a video later). */
    var videoPageUrl: String = ""

    /** Old form: [url] is the page, [videoUrl] the direct address or null when it has to be fetched later. */
    constructor(
        url: String,
        quality: String,
        videoUrl: String?,
        headers: Headers? = null,
        subtitleTracks: List<Track> = emptyList(),
        audioTracks: List<Track> = emptyList(),
    ) : this(
        videoUrl = videoUrl ?: "", videoTitle = quality, headers = headers,
        subtitleTracks = subtitleTracks, audioTracks = audioTracks, initialized = videoUrl != null,
    ) { videoPageUrl = url }

    val url: String get() = videoPageUrl
    val quality: String get() = videoTitle
}

/** A place that has videos for an episode. [videoList] is null for a hoster that gives its videos only when asked. */
data class Hoster(
    val hosterUrl: String = "",
    val hosterName: String = "",
    val videoList: List<Video>? = null,
    val internalData: String = "",
    val lazy: Boolean = false,
) {
    companion object {
        const val NO_HOSTER_LIST = "no_hoster_list"

        fun List<Video>.toHosterList(): List<Hoster> = listOf(Hoster(hosterUrl = "", hosterName = NO_HOSTER_LIST, videoList = this))
    }
}

class AnimeRelation(val title: String, val animes: List<SAnime>)

sealed class AnimeFilter<T>(val name: String, var state: T) {
    open class Header(name: String) : AnimeFilter<Any>(name, 0)
    open class Separator(name: String = "") : AnimeFilter<Any>(name, 0)
    abstract class Select<V>(name: String, val values: Array<V>, state: Int = 0) : AnimeFilter<Int>(name, state)
    abstract class Text(name: String, state: String = "") : AnimeFilter<String>(name, state)
    abstract class CheckBox(name: String, state: Boolean = false) : AnimeFilter<Boolean>(name, state)
    abstract class TriState(name: String, state: Int = STATE_IGNORE) : AnimeFilter<Int>(name, state) {
        fun isIgnored() = state == STATE_IGNORE
        fun isIncluded() = state == STATE_INCLUDE
        fun isExcluded() = state == STATE_EXCLUDE

        companion object {
            const val STATE_IGNORE = 0
            const val STATE_INCLUDE = 1
            const val STATE_EXCLUDE = 2
        }
    }
    abstract class Group<V>(name: String, state: List<V>) : AnimeFilter<List<V>>(name, state)
    abstract class Sort(name: String, val values: Array<String>, state: Selection? = null) : AnimeFilter<Sort.Selection?>(name, state) {
        data class Selection(val index: Int, val ascending: Boolean)
    }
}

data class AnimeFilterList(val list: List<AnimeFilter<*>>) : List<AnimeFilter<*>> by list {
    constructor(vararg fs: AnimeFilter<*>) : this(if (fs.isNotEmpty()) fs.asList() else emptyList())
}
