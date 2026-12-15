@file:Suppress("PropertyName", "unused")

package eu.kanade.tachiyomi.source.model

import kotlinx.serialization.json.JsonObject

// Probe copy of the extension API (lib 1.6) model classes: same names and members,
// rewritten without Compose, flows, or Rx.

interface SManga : java.io.Serializable {
    var url: String
    var title: String
    var thumbnail_url: String?
    var artist: String?
    var author: String?
    var status: Int
    var description: String?
    var genre: String?
    var update_strategy: UpdateStrategy
    var initialized: Boolean
    var memo: JsonObject

    fun getGenres(): List<String>? {
        if (genre.isNullOrBlank()) return null
        return genre?.split(", ")?.map { it.trim() }?.filterNot { it.isBlank() }?.distinct()
    }

    fun setGenres(genres: List<String>?) {
        genre = genres?.map { it.trim() }?.filterNot { it.isBlank() }?.distinct()?.joinToString(", ")?.ifBlank { null }
    }

    fun copy() = create().also {
        it.url = url; it.title = title; it.artist = artist; it.author = author
        it.description = description; it.genre = genre; it.status = status
        it.thumbnail_url = thumbnail_url; it.update_strategy = update_strategy
        it.initialized = initialized; it.memo = memo
    }

    companion object {
        const val UNKNOWN = 0
        const val ONGOING = 1
        const val COMPLETED = 2
        const val LICENSED = 3
        const val PUBLISHING_FINISHED = 4
        const val CANCELLED = 5
        const val ON_HIATUS = 6
        fun create(): SManga = SMangaImpl()
    }
}

class SMangaImpl : SManga {
    override lateinit var url: String
    override lateinit var title: String
    override var thumbnail_url: String? = null
    override var artist: String? = null
    override var author: String? = null
    override var status: Int = 0
    override var description: String? = null
    override var genre: String? = null
    override var update_strategy: UpdateStrategy = UpdateStrategy.ALWAYS_UPDATE
    override var initialized: Boolean = false
    override var memo: JsonObject = JsonObject(emptyMap())
}

interface SChapter : java.io.Serializable {
    var url: String
    var name: String
    var chapter_number: Float
    var scanlator: String?
    var date_upload: Long
    var memo: JsonObject
    var thumbnail: Thumbnail?
        get() = null
        set(_) {}
    /** Newer extension libraries mark chapters that come with music; nothing here plays it yet. */
    var hasMusic: Boolean
        get() = false
        set(_) {}

    fun getScanlators(): List<String>? {
        if (scanlator.isNullOrBlank()) return null
        return scanlator?.split(", ")?.map { it.trim() }?.filterNot { it.isBlank() }?.distinct()
    }

    fun setScanlators(scanlators: List<String>?) {
        scanlator = scanlators?.map { it.trim() }?.filterNot { it.isBlank() }?.distinct()?.joinToString(", ")?.ifBlank { null }
    }

    fun copyFrom(other: SChapter) {
        name = other.name; url = other.url; date_upload = other.date_upload
        chapter_number = other.chapter_number; scanlator = other.scanlator; memo = other.memo
        thumbnail = other.thumbnail; hasMusic = other.hasMusic
    }

    data class Thumbnail(
        val url: String,
        val aspectRatio: Double,
    ) : java.io.Serializable

    companion object {
        fun create(): SChapter = SChapterImpl()
    }
}

class SChapterImpl : SChapter {
    override lateinit var url: String
    override lateinit var name: String
    override var chapter_number: Float = -1f
    override var scanlator: String? = null
    override var date_upload: Long = 0
    override var memo: JsonObject = JsonObject(emptyMap())
    override var thumbnail: SChapter.Thumbnail? = null
    override var hasMusic: Boolean = false
}

enum class UpdateStrategy { ALWAYS_UPDATE, ONLY_FETCH_ONCE }

class SMangaUpdate private constructor(
    private val eagerManga: SManga?,
    private val eagerChapters: List<SChapter>?,
    private val lazyManga: (suspend () -> SManga)?,
    private val lazyChapters: (suspend () -> List<SChapter>)?,
    private val lazyRelated: (suspend () -> Any?)?,
) {
    constructor(manga: SManga, chapters: List<SChapter>) : this(manga, chapters, null, null, null)

    constructor(
        manga: suspend () -> SManga,
        chapters: suspend () -> List<SChapter>,
        related: (suspend () -> Any?)?,
    ) : this(null, null, manga, chapters, related)

    val manga: SManga
        get() = eagerManga ?: error("lazy SMangaUpdate: use resolveManga()")

    val chapters: List<SChapter>
        get() = eagerChapters ?: error("lazy SMangaUpdate: use resolveChapters()")

    suspend fun resolveManga(): SManga = eagerManga ?: lazyManga!!.invoke()
    suspend fun resolveChapters(): List<SChapter> = eagerChapters ?: lazyChapters!!.invoke()
}

class MangasPage(val mangas: List<SManga>, val hasNextPage: Boolean)

open class Page(
    val index: Int,
    val url: String = "",
    var imageUrl: String? = null,
    var uri: android.net.Uri? = null,
) {
    /** Newer extension libraries set this on each page; nothing here reads it yet. */
    var musicKey: String? = null
}

sealed class Filter<T>(val name: String, var state: T) {
    open class Header(name: String) : Filter<Any>(name, 0)
    open class Separator(name: String = "") : Filter<Any>(name, 0)
    abstract class Select<V>(name: String, val values: Array<V>, state: Int = 0) : Filter<Int>(name, state)
    abstract class Text(name: String, state: String = "") : Filter<String>(name, state)
    abstract class CheckBox(name: String, state: Boolean = false) : Filter<Boolean>(name, state)
    abstract class TriState(name: String, state: Int = STATE_IGNORE) : Filter<Int>(name, state) {
        fun isIgnored() = state == STATE_IGNORE
        fun isIncluded() = state == STATE_INCLUDE
        fun isExcluded() = state == STATE_EXCLUDE

        companion object {
            const val STATE_IGNORE = 0
            const val STATE_INCLUDE = 1
            const val STATE_EXCLUDE = 2
        }
    }
    abstract class Group<V>(name: String, state: List<V>) : Filter<List<V>>(name, state)
    abstract class Sort(name: String, val values: Array<String>, state: Selection? = null) : Filter<Sort.Selection?>(name, state) {
        data class Selection(val index: Int, val ascending: Boolean)
    }
}

data class FilterList(val list: List<Filter<*>>) : List<Filter<*>> by list {
    constructor(vararg fs: Filter<*>) : this(if (fs.isNotEmpty()) fs.asList() else emptyList())
}
