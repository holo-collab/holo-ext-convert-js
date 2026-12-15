@file:Suppress("unused")

package eu.kanade.tachiyomi.source

import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate

// Probe copy of the source interfaces (lib 1.6), without the deprecated Rx methods.

interface Source {
    val id: Long
    val name: String
    val lang: String get() = ""
    val supportsLatest: Boolean get() = false
    fun getFilterList(): FilterList = FilterList()
    suspend fun getPopularManga(page: Int): MangasPage
    suspend fun getLatestUpdates(page: Int): MangasPage
    suspend fun getSearchManga(page: Int, query: String, filters: FilterList): MangasPage
    suspend fun getMangaUpdate(manga: SManga, chapters: List<SChapter>, fetchDetails: Boolean, fetchChapters: Boolean): SMangaUpdate
    suspend fun getPageList(chapter: SChapter): List<Page>
}

interface CatalogueSource : Source

interface SourceFactory {
    fun createSources(): List<Source>
}

interface ConfigurableSource : Source {
    fun getSourcePreferences(): android.content.SharedPreferences =
        android.app.Application.instance.getSharedPreferences("source_$id", 0)

    fun setupPreferenceScreen(screen: androidx.preference.PreferenceScreen)
}

/** Marker of a source that is not metered (no request limit applies to it). */
interface UnmeteredSource
