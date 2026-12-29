package com.safemode.safekeepingforxc2.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.safemode.safekeepingforxc2.data.reference.MapKind
import com.safemode.safekeepingforxc2.data.reference.SAVE_GROUPS
import com.safemode.safekeepingforxc2.data.reference.StoryChapter
import com.safemode.safekeepingforxc2.data.reference.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Preferences, as opposed to progress: nothing here is lost by clearing a list. */
class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    /** Stored by name, so reordering the enum can't change what an existing install reads. */
    val theme: Flow<ThemePreference> = dataStore.data.map { preferences ->
        ThemePreference.entries.firstOrNull { it.name == preferences[THEME] } ?: ThemePreference.DEFAULT
    }

    val showHelp: Flow<Boolean> = dataStore.data.map { it[SHOW_HELP] ?: true }

    val showMap: Flow<Boolean> = dataStore.data.map { it[SHOW_MAP] ?: true }

    val expansionPass: Flow<Boolean> = dataStore.data.map { it[EXPANSION_PASS] ?: true }

    val newGamePlus: Flow<Boolean> = dataStore.data.map { it[NEW_GAME_PLUS] ?: true }

    val switch2: Flow<Boolean> = dataStore.data.map { it[SWITCH_2] ?: true }

    /** Every content switch together. DataStore republishes on every write, hence the distinct. */
    val contentFilter: Flow<ContentFilter> = dataStore.data
        .map { ContentFilter(it[EXPANSION_PASS] ?: true, it[NEW_GAME_PLUS] ?: true, it[SWITCH_2] ?: true) }
        .distinctUntilChanged()

    /** The chapter the player has reached, past which spoilers are hidden. Null hides nothing. */
    val storyReached: Flow<Int?> = dataStore.data
        .map { StoryChapter.of(it[STORY_REACHED])?.number }
        .distinctUntilChanged()

    suspend fun setStoryReached(chapter: StoryChapter?) {
        dataStore.edit { it[STORY_REACHED] = chapter?.number ?: NOTHING_HIDDEN }
    }

    /** The chapter picked on What's Next, for a player who keeps spoilers on. Null until one is. */
    val playChapter: Flow<Int?> = dataStore.data
        .map { StoryChapter.of(it[PLAY_CHAPTER])?.number }
        .distinctUntilChanged()

    suspend fun setPlayChapter(chapter: StoryChapter) {
        dataStore.edit { it[PLAY_CHAPTER] = chapter.number }
    }

    suspend fun setTheme(theme: ThemePreference) {
        dataStore.edit { it[THEME] = theme.name }
    }

    suspend fun setShowHelp(show: Boolean) {
        dataStore.edit { it[SHOW_HELP] = show }
    }

    suspend fun setShowMap(show: Boolean) {
        dataStore.edit { it[SHOW_MAP] = show }
    }

    suspend fun setExpansionPass(on: Boolean) {
        dataStore.edit { it[EXPANSION_PASS] = on }
    }

    suspend fun setNewGamePlus(on: Boolean) {
        dataStore.edit { it[NEW_GAME_PLUS] = on }
    }

    suspend fun setSwitch2(on: Boolean) {
        dataStore.edit { it[SWITCH_2] = on }
    }

    /** The saved order of one list, as the name of the order. Null until the player picks one. */
    fun checklistSort(categoryId: String): Flow<String?> =
        dataStore.data.map { it[checklistSortKey(categoryId)] }

    suspend fun setChecklistSort(categoryId: String, sort: String) {
        dataStore.edit { it[checklistSortKey(categoryId)] = sort }
    }

    fun hideFound(listId: String): Flow<Boolean> = dataStore.data.map { it[hideFoundKey(listId)] ?: false }

    suspend fun setHideFound(listId: String, hide: Boolean) {
        dataStore.edit { it[hideFoundKey(listId)] = hide }
    }

    /** The map of one game that was looked at last. A place to pick up from rather than a setting, so not in a backup. */
    fun lastMap(mapsId: String): Flow<String?> = dataStore.data.map { it[lastMapKey(mapsId)] }.distinctUntilChanged()

    suspend fun setLastMap(mapsId: String, mapId: String) {
        dataStore.edit { it[lastMapKey(mapsId)] = mapId }
    }

    /** The kinds of point left off one game's maps. */
    fun hiddenOnMaps(mapsId: String): Flow<Set<MapKind>> =
        dataStore.data.map { it.hiddenKinds(mapsId) }.distinctUntilChanged()

    suspend fun setHiddenOnMaps(mapsId: String, kinds: Collection<MapKind>, hidden: Boolean) {
        dataStore.edit {
            val before = it.hiddenKinds(mapsId)
            val after = if (hidden) before + kinds else before - kinds.toSet()
            it[mapHiddenKey(mapsId)] = after.joinToString(ID_DELIMITER) { kind -> kind.id }
        }
    }

    private fun Preferences.hiddenKinds(mapsId: String): Set<MapKind> {
        val stored = this[mapHiddenKey(mapsId)] ?: return MapKind.HIDDEN_AT_FIRST
        val ids = stored.toIdList()
        return MapKind.entries.filter { it.id in ids }.toSet()
    }

    /** What the Field Skill Planner works with. [bladeIds] is null while it follows the Rare Blades list. */
    data class SkillPlanner(val bladeIds: Set<String>?, val fullyGrown: Boolean)

    val skillPlanner: Flow<SkillPlanner> = dataStore.data
        .map { SkillPlanner(it[PLANNER_BLADES]?.toIdList()?.toSet(), it[PLANNER_FULLY_GROWN] ?: false) }
        .distinctUntilChanged()

    suspend fun setPlannerBlades(ids: Set<String>?) {
        dataStore.edit {
            if (ids == null) it.remove(PLANNER_BLADES) else it[PLANNER_BLADES] = ids.joinToString(ID_DELIMITER)
        }
    }

    suspend fun setPlannerFullyGrown(on: Boolean) {
        dataStore.edit { it[PLANNER_FULLY_GROWN] = on }
    }

    /** What Rare Blade Odds works with. [group] is a save group from 1 to 5, or null to work it out from the Blades. */
    data class PullPlan(val group: Int?, val newGamePlus: Boolean)

    val pullPlan: Flow<PullPlan> = dataStore.data
        .map { PullPlan(it[PULL_GROUP]?.takeIf { group -> group in 1..SAVE_GROUPS }, it[PULL_NEW_GAME_PLUS] ?: false) }
        .distinctUntilChanged()

    suspend fun setPullGroup(group: Int?) {
        dataStore.edit { if (group == null) it.remove(PULL_GROUP) else it[PULL_GROUP] = group }
    }

    suspend fun setPullNewGamePlus(on: Boolean) {
        dataStore.edit { it[PULL_NEW_GAME_PLUS] = on }
    }

    /**
     * What the player has items for on the Shopping List: the item's list and id, to what needed it when it was ticked.
     * Kept by need, so an item handed in for one quest isn't taken as still there for the next. Up to 1.12.2 it was a
     * count, which is read as one more need made of digits. This is progress, though it is kept here.
     */
    val gotItems: Flow<Map<String, Set<String>>> = dataStore.data.map { it.gotItems() }.distinctUntilChanged()

    suspend fun setGotItem(key: String, needs: Set<String>, got: Boolean) {
        dataStore.edit {
            val before = it.gotItems()
            val kept = before[key].orEmpty().filter { need -> need.toIntOrNull() == null }.toSet()
            val items = before + (key to if (got) kept + needs else kept - needs)
            it[GOT_ITEMS] = items.flatMap { (item, all) -> all.map { need -> "$item$GOT_FOR$need" } }.joinToString(ID_DELIMITER)
        }
    }

    suspend fun clearGotItems() {
        dataStore.edit { it.remove(GOT_ITEMS) }
    }

    private fun Preferences.gotItems(): Map<String, Set<String>> = this[GOT_ITEMS].toIdList()
        .filter { GOT_FOR in it }
        .groupBy({ it.substringBefore(GOT_FOR) }, { it.substringAfter(GOT_FOR) })
        .mapValues { it.value.toSet() }

    /** The sections of one list the player has closed, by title. */
    fun closedSections(listId: String): Flow<Set<String>> =
        dataStore.data.map { it[closedSectionsKey(listId)].toIdList().toSet() }.distinctUntilChanged()

    suspend fun setSectionsOpen(listId: String, sections: Collection<String>, open: Boolean) {
        dataStore.edit {
            val key = closedSectionsKey(listId)
            val closed = it[key].toIdList().toSet()
            it[key] = (if (open) closed - sections.toSet() else closed + sections).joinToString(ID_DELIMITER)
        }
    }

    /** The order of the Home cards. Empty until the player rearranges them. */
    val homeOrder: Flow<List<String>> = dataStore.data.map { it[HOME_ORDER].toIdList() }

    val homeHidden: Flow<Set<String>> = dataStore.data.map { it[HOME_HIDDEN].toIdList().toSet() }

    suspend fun setHomeOrder(order: List<String>) {
        dataStore.edit { it[HOME_ORDER] = order.joinToString(ID_DELIMITER) }
    }

    suspend fun setHomeHidden(hidden: Set<String>) {
        dataStore.edit { it[HOME_HIDDEN] = hidden.joinToString(ID_DELIMITER) }
    }

    /** Everything stored, for a backup. A null field was never set, which is not the same as its default. */
    suspend fun snapshot(): Snapshot {
        val preferences = dataStore.data.first()
        return Snapshot(
            theme = preferences[THEME],
            showHelp = preferences[SHOW_HELP],
            showMap = preferences[SHOW_MAP],
            expansionPass = preferences[EXPANSION_PASS],
            newGamePlus = preferences[NEW_GAME_PLUS],
            switch2 = preferences[SWITCH_2],
            storyReached = preferences[STORY_REACHED],
            playChapter = preferences[PLAY_CHAPTER],
            homeOrder = preferences[HOME_ORDER]?.toIdList(),
            homeHidden = preferences[HOME_HIDDEN]?.toIdList(),
            checklistSorts = preferences.byPrefix<String>(CHECKLIST_SORT_PREFIX),
            hideFound = preferences.byPrefix<Boolean>(HIDE_FOUND_PREFIX),
            closedSections = preferences.byPrefix<String>(CLOSED_SECTIONS_PREFIX).mapValues { it.value.toIdList() },
            mapHidden = preferences.byPrefix<String>(MAP_HIDDEN_PREFIX).mapValues { it.value.toIdList() },
            plannerBlades = preferences[PLANNER_BLADES]?.toIdList(),
            plannerFullyGrown = preferences[PLANNER_FULLY_GROWN],
            pullGroup = preferences[PULL_GROUP],
            pullNewGamePlus = preferences[PULL_NEW_GAME_PLUS],
            gotItems = preferences[GOT_ITEMS].orEmpty().toIdList()
        )
    }

    /**
     * Replaces the settings with a backup's in one edit. What the backup doesn't have goes back to its default, and
     * values this version doesn't know are skipped. Only hidden spoilers stay hidden unless the backup says otherwise,
     * as showing them can't be undone.
     */
    suspend fun restore(snapshot: Snapshot) {
        dataStore.edit { preferences ->
            val storyReached = snapshot.storyReached ?: preferences[STORY_REACHED]
            preferences.clear()
            snapshot.theme
                ?.takeIf { stored -> ThemePreference.entries.any { it.name == stored } }
                ?.let { preferences[THEME] = it }
            snapshot.showHelp?.let { preferences[SHOW_HELP] = it }
            snapshot.showMap?.let { preferences[SHOW_MAP] = it }
            snapshot.expansionPass?.let { preferences[EXPANSION_PASS] = it }
            snapshot.newGamePlus?.let { preferences[NEW_GAME_PLUS] = it }
            snapshot.switch2?.let { preferences[SWITCH_2] = it }
            storyReached?.let { preferences[STORY_REACHED] = it }
            snapshot.playChapter?.let { preferences[PLAY_CHAPTER] = it }
            snapshot.homeOrder?.let { preferences[HOME_ORDER] = it.joinToString(ID_DELIMITER) }
            snapshot.homeHidden?.let { preferences[HOME_HIDDEN] = it.joinToString(ID_DELIMITER) }
            snapshot.checklistSorts.forEach { (id, sort) ->
                if (id.isNotBlank() && sort.isNotBlank()) preferences[checklistSortKey(id)] = sort
            }
            snapshot.hideFound.forEach { (id, hide) ->
                if (id.isNotBlank()) preferences[hideFoundKey(id)] = hide
            }
            snapshot.plannerBlades?.let { preferences[PLANNER_BLADES] = it.joinToString(ID_DELIMITER) }
            snapshot.plannerFullyGrown?.let { preferences[PLANNER_FULLY_GROWN] = it }
            snapshot.pullGroup?.takeIf { it in 1..SAVE_GROUPS }?.let { preferences[PULL_GROUP] = it }
            snapshot.pullNewGamePlus?.let { preferences[PULL_NEW_GAME_PLUS] = it }
            if (snapshot.gotItems.isNotEmpty()) preferences[GOT_ITEMS] = snapshot.gotItems.joinToString(ID_DELIMITER)
            snapshot.mapHidden.forEach { (id, kinds) ->
                if (id.isNotBlank()) preferences[mapHiddenKey(id)] = kinds.joinToString(ID_DELIMITER)
            }
            snapshot.closedSections.forEach { (id, sections) ->
                if (id.isNotBlank()) preferences[closedSectionsKey(id)] = sections.joinToString(ID_DELIMITER)
            }
        }
    }

    data class Snapshot(
        val theme: String? = null,
        val showHelp: Boolean? = null,
        val showMap: Boolean? = null,
        val expansionPass: Boolean? = null,
        val newGamePlus: Boolean? = null,
        val switch2: Boolean? = null,
        val storyReached: Int? = null,
        val playChapter: Int? = null,
        val homeOrder: List<String>? = null,
        val homeHidden: List<String>? = null,
        val checklistSorts: Map<String, String> = emptyMap(),
        val hideFound: Map<String, Boolean> = emptyMap(),
        val closedSections: Map<String, List<String>> = emptyMap(),
        val mapHidden: Map<String, List<String>> = emptyMap(),
        val plannerBlades: List<String>? = null,
        val plannerFullyGrown: Boolean? = null,
        val pullGroup: Int? = null,
        val pullNewGamePlus: Boolean? = null,
        val gotItems: List<String> = emptyList()
    )

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val SHOW_HELP = booleanPreferencesKey("show_help")
        val SHOW_MAP = booleanPreferencesKey("show_map")
        val EXPANSION_PASS = booleanPreferencesKey("expansion_pass")
        val NEW_GAME_PLUS = booleanPreferencesKey("new_game_plus")
        val SWITCH_2 = booleanPreferencesKey("switch_2")
        val STORY_REACHED = intPreferencesKey("story_reached")
        val PLAY_CHAPTER = intPreferencesKey("play_chapter")

        /** Kept apart from "never set", so a backup made with it off turns it off. */
        const val NOTHING_HIDDEN = 0

        val HOME_ORDER = stringPreferencesKey("home_order")
        val HOME_HIDDEN = stringPreferencesKey("home_hidden")

        const val CHECKLIST_SORT_PREFIX = "checklist_sort_"
        fun checklistSortKey(categoryId: String) = stringPreferencesKey("$CHECKLIST_SORT_PREFIX$categoryId")

        const val HIDE_FOUND_PREFIX = "hide_found_"
        fun hideFoundKey(listId: String) = booleanPreferencesKey("$HIDE_FOUND_PREFIX$listId")

        const val CLOSED_SECTIONS_PREFIX = "closed_sections_"
        fun closedSectionsKey(listId: String) = stringPreferencesKey("$CLOSED_SECTIONS_PREFIX$listId")

        val PLANNER_BLADES = stringPreferencesKey("planner_blades")
        val PLANNER_FULLY_GROWN = booleanPreferencesKey("planner_fully_grown")
        val PULL_GROUP = intPreferencesKey("pull_group")
        val PULL_NEW_GAME_PLUS = booleanPreferencesKey("pull_new_game_plus")
        val GOT_ITEMS = stringPreferencesKey("shopping_got")

        /** Between an item and what it is for. */
        const val GOT_FOR = "="

        fun lastMapKey(mapsId: String) = stringPreferencesKey("last_map_$mapsId")

        const val MAP_HIDDEN_PREFIX = "map_hidden_"
        fun mapHiddenKey(mapsId: String) = stringPreferencesKey("$MAP_HIDDEN_PREFIX$mapsId")

        /** Ids and section titles never contain a line break, so they can be joined on one. */
        const val ID_DELIMITER = "\n"

        fun String?.toIdList(): List<String> = this?.split(ID_DELIMITER)?.filter { it.isNotEmpty() }.orEmpty()

        inline fun <reified T> Preferences.byPrefix(prefix: String): Map<String, T> =
            asMap().entries.mapNotNull { (key, value) ->
                if (key.name.startsWith(prefix) && value is T) key.name.removePrefix(prefix) to value else null
            }.toMap()
    }
}
