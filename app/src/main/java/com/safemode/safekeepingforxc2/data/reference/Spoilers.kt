package com.safemode.safekeepingforxc2.data.reference

import com.squareup.moshi.JsonClass

/** Everything in `spoilers.json`: what gives the story away, and the first chapter it is safe in. */
@JsonClass(generateAdapter = true)
data class SpoilerData(
    /** Lists whose entries each wait for their own chapter. */
    val chapters: List<String>,
    val terms: List<SpoilerTerm>,
    /** Entries blanked whole: a chapter for each id, by list. */
    val entries: Map<String, Map<String, Int>>
)

/** A name or phrase blanked wherever it turns up. */
@JsonClass(generateAdapter = true)
data class SpoilerTerm(
    val text: String,
    val chapter: Int,
    /** Everything but Torna's lists. */
    val main: Boolean = false,
    /** Only these lists, when there are any. */
    val lists: List<String> = emptyList()
) {
    fun appliesTo(list: String): Boolean = when {
        lists.isNotEmpty() -> list in lists
        main -> !list.startsWith("torna_")
        else -> true
    }
}

/** The fact that says which chapter an entry opens in. */
private const val AVAILABLE_FROM = "Available from"

/** What stands in for a hidden name. Drawn in the text's own color, so it shows on every theme. */
const val SPOILER_BAR = "\u2588\u2588\u2588\u2588\u2588\u2588"

/**
 * Blanks out what a player in chapter [reached] has yet to see. Works on copies of the data, so a hidden name is
 * gone from titles, details, searches and maps alike. Ids are left alone, and with them all progress.
 */
class SpoilerGuard(private val data: SpoilerData, private val reached: Int) {

    /** What has to go from one list. */
    private inner class Bars(private val list: String) {
        /** A name counts only as a whole word. The longest is tried first, which is the order they are stored in. */
        private val pattern: Regex? = data.terms
            .filter { it.chapter > reached && it.appliesTo(list) }
            .takeIf { it.isNotEmpty() }
            ?.joinToString("|", "(?<![\\p{L}\\p{N}])(?:", ")(?![\\p{L}\\p{N}])") { Regex.escape(it.text) }
            ?.let(::Regex)

        private val entries = data.entries[list].orEmpty()
        private val byChapter = list in data.chapters

        fun text(value: String): String = pattern?.replace(value, SPOILER_BAR) ?: value

        fun texts(values: List<String>): List<String> = values.map(::text)

        /** The chapter an entry waits for, or null when it can be shown. */
        fun waitsFor(id: String, chapter: Int?): Int? =
            (entries[id] ?: chapter.takeIf { byChapter })?.takeIf { it > reached }

        /** "Chapter 7, after Phantasms" is cut down to its chapter, since a later step's title says something too. */
        fun withoutLaterStep(item: ReferenceItem): ReferenceItem {
            if (item.after == null || (item.chapter ?: return item) <= reached) return item
            return item.copy(
                facts = item.facts.map { fact -> if (fact.first() == AVAILABLE_FROM) fact.map { it.substringBefore(", after ") } else fact },
                links = item.links.filter { it.itemId != item.after }
            )
        }

        /** A link needs its name in the text, so one whose name is blanked goes with it. */
        fun links(links: List<EntryLink>): List<EntryLink> = links.filter { text(it.name) == it.name }

        fun spots(spots: List<MapSpot>): List<MapSpot> = spots.filter { text(it.name) == it.name }
    }

    fun items(list: String, items: List<ReferenceItem>): List<ReferenceItem> {
        val bars = Bars(list)
        return items.map { item ->
            val chapter = bars.waitsFor(item.id, item.chapter)
            if (chapter != null) return@map item.hidden(chapter, item.section?.let(bars::text))
            val barred = bars.withoutLaterStep(item).run { copy(
                title = bars.text(title),
                location = bars.text(location),
                detail = bars.text(detail),
                section = section?.let(bars::text),
                tag = tag?.let(bars::text),
                facts = facts.map(bars::texts),
                steps = bars.texts(steps),
                links = bars.links(links),
                maps = bars.spots(maps)
            ) }
            if (barred == item) item else barred.copy(unbarred = item)
        }
    }

    private fun ReferenceItem.hidden(chapter: Int, section: String?) = ReferenceItem(
        id = id,
        title = SPOILER_BAR + SPOILER_BAR,
        detail = when (val shows = StoryChapter.of(chapter)) {
            null -> "Story spoiler"
            StoryChapter.TEN -> "Story spoiler, hidden until the final chapter"
            else -> "Story spoiler, hidden until ${shows.label}"
        },
        // "Chapter 7: ..." is cut down to its number, since a chapter's name says something too.
        section = StoryChapter.of(this.chapter)?.label?.takeIf { section?.startsWith("$it:") == true } ?: section,
        chapter = this.chapter,
        level = level,
        dlc = dlc,
        ng = ng,
        sw2 = sw2,
        hiddenUntil = chapter
    )

    /** [list] is the Blades' own list, which says who is hidden. */
    fun blades(list: String, blades: List<BladeInfo>): List<BladeInfo> {
        val bars = Bars(list)
        return blades.map {
            val hidden = bars.waitsFor(it.id, null) != null
            it.copy(name = if (hidden) SPOILER_BAR else bars.text(it.name), weapon = bars.text(it.weapon))
        }
    }

    fun bladeCharts(list: String, charts: List<BladeChart>): List<BladeChart> {
        val bars = Bars(list)
        return charts.map { chart ->
            chart.copy(columns = chart.columns.map { column ->
                column.copy(name = bars.text(column.name), nodes = column.nodes.map { node ->
                    node.copy(
                        effect = bars.text(node.effect),
                        requirement = node.requirement?.let(bars::text),
                        links = bars.links(node.links)
                    )
                })
            })
        }
    }

    fun driverCharts(list: String, charts: List<DriverChart>): List<DriverChart> {
        val bars = Bars(list)
        return charts.map { chart ->
            chart.copy(name = bars.text(chart.name), skills = chart.skills.map {
                it.copy(name = bars.text(it.name), effect = bars.text(it.effect))
            })
        }
    }

    fun salvage(points: List<SalvagePoint>): List<SalvagePoint> {
        val bars = Bars(SALVAGE_ID)
        return points.map {
            it.copy(
                name = bars.text(it.name),
                area = bars.text(it.area),
                note = it.note?.let(bars::text),
                maps = bars.spots(it.maps)
            )
        }
    }

    /** A map of a place that is hidden is left out: its picture gives away more than its name. */
    fun maps(list: String, data: MapData): MapData {
        val bars = Bars(list)
        return MapData(
            links = bars.links(data.links),
            maps = data.maps.filter { bars.text(it.region) == it.region && bars.text(it.name) == it.name }.map { map ->
                map.copy(points = map.points.map { it.copy(name = it.name?.let(bars::text), lines = bars.texts(it.lines)) })
            }
        )
    }
}
