package com.safemode.safekeepingforxc2.data.repository

import com.safemode.safekeepingforxc2.data.reference.BladeChart
import com.safemode.safekeepingforxc2.data.reference.BladeInfo
import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.data.reference.ComboRoute
import com.safemode.safekeepingforxc2.data.reference.ComboStep
import com.safemode.safekeepingforxc2.data.reference.Drop
import com.safemode.safekeepingforxc2.data.reference.DriverChart
import com.safemode.safekeepingforxc2.data.reference.MapData
import com.safemode.safekeepingforxc2.data.reference.ReferenceItem
import com.safemode.safekeepingforxc2.data.reference.SALVAGE_ID
import com.safemode.safekeepingforxc2.data.reference.SalvagePoint
import com.safemode.safekeepingforxc2.data.reference.comboRoutes
import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.ToJson
import com.squareup.moshi.Types
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.lang.reflect.Type
import java.util.concurrent.ConcurrentHashMap

/** A tickable entry reduced to what counting needs. */
data class TrackedEntry(val id: String, val dlc: Boolean, val ng: Boolean, val sw2: Boolean)

/**
 * The bundled game data, parsed from `assets/data` the first time something asks for it and kept
 * for the life of the process. Nothing here is player data.
 *
 * [readAsset] is a plain function so the tests can read the same files straight off disk.
 */
class ReferenceRepository(
    private val readAsset: (name: String) -> String,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    private val moshi = Moshi.Builder().add(DropAdapter).build()
    private val cache = ConcurrentHashMap<String, Any>()

    /** One lock per file, so opening two lists at once parses them side by side but never twice. */
    private val locks = ConcurrentHashMap<String, Mutex>()

    /** A list's entries, in the order its screen shows them. */
    suspend fun items(categoryId: String): List<ReferenceItem> = when (categoryId) {
        SALVAGE_ID -> cached("$SALVAGE_ID#items") { salvagePoints().map { it.asItem() } }
        else -> list(categoryId, ReferenceItem::class.java)
    }

    suspend fun blades(campaign: Campaign = Campaign.MAIN): List<BladeInfo> =
        list(campaign.bladeInfoFile, BladeInfo::class.java)

    suspend fun bladeCharts(campaign: Campaign = Campaign.MAIN): List<BladeChart> =
        list(campaign.bladeChartsFile, BladeChart::class.java)

    suspend fun driverCharts(campaign: Campaign = Campaign.MAIN): List<DriverChart> =
        list(campaign.driverChartsId, DriverChart::class.java)

    suspend fun salvagePoints(): List<SalvagePoint> = list(SALVAGE_ID, SalvagePoint::class.java)

    suspend fun maps(campaign: Campaign = Campaign.MAIN): MapData =
        parsed(campaign.mapsId, MapData::class.java)

    suspend fun comboRoutes(): List<ComboRoute> {
        val steps = list("combos", ComboStep::class.java)
        val seals: Map<String, String> = parsed(
            "seals",
            Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
        )
        return cached("combos#routes") { comboRoutes(steps, seals) }
    }

    /** Every tickable entry behind [routeId], or an empty list for a screen that tracks nothing. */
    suspend fun trackedEntries(routeId: String): List<TrackedEntry> = when (routeId) {
        in affinityChartRoutes -> {
            val campaign = Campaign.of(routeId)
            val blades = blades(campaign).associateBy { it.id }
            bladeCharts(campaign).flatMap { chart ->
                val blade = blades[chart.id]
                chart.nodeIds.map {
                    TrackedEntry(it, blade?.dlc ?: false, blade?.ng ?: false, blade?.sw2 ?: false)
                }
            }
        }

        in driverChartRoutes -> {
            val campaign = Campaign.of(routeId)
            driverCharts(campaign).flatMap { chart ->
                chart.skills.map {
                    TrackedEntry(chart.skillId(it), dlc = campaign == Campaign.TORNA, ng = it.round > 1, sw2 = false)
                }
            }
        }

        else -> if (Categories.byId(routeId)?.trackProgress == true) {
            items(routeId).map { TrackedEntry(it.id, it.dlc, it.ng, it.sw2) }
        } else {
            emptyList()
        }
    }

    private suspend fun <T : Any> list(name: String, type: Class<T>): List<T> =
        parsed(name, Types.newParameterizedType(List::class.java, type))

    private suspend fun <T : Any> parsed(name: String, type: Type): T = cached(name) {
        requireNotNull(moshi.adapter<T>(type).fromJson(readAsset(name))) { "$name.json is empty" }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : Any> cached(key: String, load: suspend () -> T): T {
        cache[key]?.let { return it as T }
        return locks.lockFor(key).withLock {
            cache[key] as T? ?: withContext(dispatcher) { load() }.also { cache[key] = it }
        }
    }

    /** The lock for [key], made on first use. */
    private fun ConcurrentHashMap<String, Mutex>.lockFor(key: String): Mutex =
        this[key] ?: Mutex().let { putIfAbsent(key, it) ?: it }
}

private val affinityChartRoutes = Campaign.entries.map { it.affinityChartsId }
private val driverChartRoutes = Campaign.entries.map { it.driverChartsId }

/** A salvage point as a list entry, for Favorites and the global search. */
private fun SalvagePoint.asItem() = ReferenceItem(
    id = id,
    title = name,
    location = area,
    detail = note.orEmpty(),
    section = area,
    dlc = dlc,
    // Searchable, so a treasure's name on Home finds the points that give it.
    steps = variants.flatMap { it.cylinders }
        .flatMap { table -> (table.treasure + table.items).map { it.name } }
        .distinct(),
    maps = maps
)

private object DropAdapter {
    @FromJson
    fun fromJson(reader: JsonReader): Drop {
        reader.beginArray()
        val drop = Drop(reader.nextString(), reader.nextDouble())
        reader.endArray()
        return drop
    }

    @ToJson
    fun toJson(writer: JsonWriter, drop: Drop) {
        writer.beginArray().value(drop.name).value(drop.percent).endArray()
    }
}
