package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.AFFINITY_CHARTS_ID
import com.safemode.safekeepingforxc2.data.reference.DRIVER_CHARTS_ID
import com.safemode.safekeepingforxc2.data.reference.SALVAGE_ID
import com.safemode.safekeepingforxc2.ui.navigation.listCategories
import com.safemode.safekeepingforxc2.ui.navigation.trackedDestinations
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Every id that ends up as a database key - and so in players' saved progress and backup files - is
 * checked against a frozen list in `src/test/frozen-ids`.
 *
 * - An id that **disappears** fails the test. Undo the edit that changed it, or, if the change is
 *   deliberate, write a migration that moves the stored rows and then remove the line by hand.
 * - An id that is **new** also fails, so the list never falls behind. Freeze new ids with
 *   `./gradlew test -PupdateFrozenIds`, which only ever appends, then commit the file.
 */
class FrozenIdsTest {

    private val update = System.getProperty("updateFrozenIds") == "true"
    private val reference = bundledReference()

    /** Entry ids as `categoryId/itemId`, since an id is only unique inside its list. */
    private val entries: Set<String> = runBlocking {
        listCategories.flatMap { category -> reference.items(category.id).map { "${category.id}/${it.id}" } }.toSet()
    }

    private val chartNodes: Set<String> = runBlocking {
        listOf(AFFINITY_CHARTS_ID, DRIVER_CHARTS_ID)
            .flatMap { route -> reference.trackedEntries(route).map { "$route/${it.id}" } }.toSet()
    }

    private val categories: Set<String> =
        (listCategories.map { it.id } + trackedDestinations.map { it.route } + SALVAGE_ID).toSet()

    @Test
    fun entryIdsAreFrozen() = assertFrozen("entries", entries)

    @Test
    fun chartNodeIdsAreFrozen() = assertFrozen("chart-nodes", chartNodes)

    @Test
    fun categoryIdsAreFrozen() = assertFrozen("categories", categories)

    @Test
    fun everyStoredIdIsPlainAscii() {
        val allowed = Regex("[a-z0-9_/]+")
        assertEquals(emptyList<String>(), (entries + chartNodes + categories).filterNot { allowed.matches(it) })
    }

    private fun assertFrozen(name: String, current: Set<String>) {
        val file = File("src/test/frozen-ids/$name.txt")
        val frozen = if (file.exists()) {
            file.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
        } else {
            emptySet()
        }
        val missing = (frozen - current).sorted()
        val added = (current - frozen).sorted()

        if (added.isNotEmpty() && update) {
            file.parentFile?.mkdirs()
            file.writeText((frozen + added).sorted().joinToString("\n", postfix = "\n"))
        }

        val problems = buildList {
            if (missing.isNotEmpty()) {
                add(
                    "${missing.size} frozen id(s) in ${file.path} no longer exist. Saved progress, stars " +
                        "and backups still point at them, so changing or removing one orphans that " +
                        "progress. Undo the edit that changed it, or write a migration that moves the " +
                        "stored rows and then remove the line by hand:\n  " + missing.joinToString("\n  ")
                )
            }
            if (added.isNotEmpty() && !update) {
                add(
                    "${added.size} new id(s) are not frozen yet. Run `./gradlew test -PupdateFrozenIds` " +
                        "to append them to ${file.path}, then commit it:\n  " + added.joinToString("\n  ")
                )
            }
        }
        if (problems.isNotEmpty()) fail(problems.joinToString("\n\n"))
    }
}
