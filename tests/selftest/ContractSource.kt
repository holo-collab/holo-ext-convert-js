package selftest

import androidx.preference.CheckBoxPreference
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceScreen
import androidx.preference.SwitchPreferenceCompat
import eu.kanade.tachiyomi.source.model.Filter
import eu.kanade.tachiyomi.source.model.FilterList

/** Filters and settings of every kind, for the runtime-3 contract test (holoconv/selftest.py, contract part).
 *  The test checks the module's answers against the exact shapes in holoconv/contract.py and against the
 *  golden lists in holoconv/selftest.py. */
class AuthorFilter : Filter.Text("Author")
class SafeFilter : Filter.CheckBox("Safe only", true)
class TagFilter(name: String) : Filter.TriState(name)
class StatusFilter : Filter.Select<String>("Status", arrayOf("Any", "Ongoing", "Done"), 1)
class OrderFilter : Filter.Sort("Order", arrayOf("Title", "Date"), null)
class GenresFilter : Filter.Group<TagFilter>("Genres", listOf(TagFilter("Action"), TagFilter("Drama")))
class NoteHeader : Filter.Header("Filters can be combined")
class Rule : Filter.Separator()

fun contractFilters(): FilterList = FilterList(NoteHeader(), Rule(), AuthorFilter(), SafeFilter(), TagFilter("Romance"), StatusFilter(), OrderFilter(), GenresFilter())

/** One line per filter state, so a search answer shows what the module received. */
fun describeFilters(list: List<Filter<*>>, out: MutableList<String>) {
    for (f in list) {
        when (f) {
            is Filter.Header, is Filter.Separator -> {}
            is Filter.Group<*> -> describeFilters(f.state.map { it as Filter<*> }, out)
            is Filter.Sort -> out.add("${f.name}=${f.state?.index ?: "none"}/${f.state?.ascending ?: "-"}")
            else -> out.add("${f.name}=${f.state}")
        }
    }
}

fun contractScreen(screen: PreferenceScreen, prefs: android.content.SharedPreferences) {
    val ctx = screen.context
    val cat = PreferenceCategory(ctx).apply { title = "Images" }
    screen.addPreference(cat)
    cat.addPreference(SwitchPreferenceCompat(ctx).apply {
        key = "data_saver"; title = "Data saver"; summaryOn = "Smaller pictures"; summaryOff = "Full pictures"; setDefaultValue(false)
    })
    cat.addPreference(ListPreference(ctx).apply {
        key = "quality"; title = "Quality"; summary = "Now: %s"
        entries = arrayOf("Low", "High"); entryValues = arrayOf("lo", "hi"); setDefaultValue("hi")
        setOnPreferenceChangeListener { _, v -> prefs.edit().putString("quality_seen", v as String).apply(); true }
    })
    screen.addPreference(MultiSelectListPreference(ctx).apply {
        key = "langs"; title = "Languages"; summary = "Pick some"
        entries = arrayOf("English", "French", "German"); entryValues = arrayOf("en", "fr", "de"); setDefaultValue(setOf("en"))
    })
    screen.addPreference(EditTextPreference(ctx).apply {
        key = "nick"; title = "Nickname"; summary = "Shown nowhere"; dialogTitle = "Nickname"; setDefaultValue("holo")
    })
    screen.addPreference(CheckBoxPreference(ctx).apply { key = "cb"; title = "Check box"; setDefaultValue(true) })
    screen.addPreference(ListPreference(ctx).apply {
        key = "locked"; title = "Refuses changes"; entries = arrayOf("A", "B"); entryValues = arrayOf("a", "b"); setDefaultValue("a")
        setOnPreferenceChangeListener { _, _ -> false }
    })
    screen.addPreference(SwitchPreferenceCompat(ctx).apply { key = "off"; title = "Switched off"; setEnabled(false); setDefaultValue(true) })
    screen.addPreference(SwitchPreferenceCompat(ctx).apply { key = "hidden"; title = "Hidden"; setVisible(false) })
    screen.addPreference(Preference(ctx).apply { title = "About"; summary = "Version 1" })
}
