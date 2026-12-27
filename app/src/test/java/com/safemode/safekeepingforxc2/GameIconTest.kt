package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.Campaign
import com.safemode.safekeepingforxc2.data.reference.Categories
import com.safemode.safekeepingforxc2.ui.theme.GameIcon
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.File

class GameIconTest {
    private val reference = bundledReference()

    @Test
    fun `every icon has its picture and no picture is left over`() {
        val files = File("src/main/res/drawable-nodpi").listFiles().orEmpty().map { it.name }.toSet()
        assertEquals(GameIcon.entries.map { "icon_${it.id}.webp" }.toSet(), files)
    }

    @Test
    fun `every entry's icon is one the app has`() = runBlocking {
        Categories.all.forEach { category ->
            reference.items(category.id).forEach { item ->
                item.icon?.let { assertNotNull("${category.id} ${item.title}: $it", GameIcon.of(it)) }
            }
        }
    }

    @Test
    fun `lists say what kind of thing each entry is`() = runBlocking {
        suspend fun icon(list: String, title: String) = reference.items(list).first { it.title == title }.icon
        assertEquals("pouch_meat", icon("shops", "Gryff Butchers"))
        assertEquals("pouch_vegetables", icon("shops", "Llysiau Greens"))
        assertEquals("acc_jewelry", icon("shops", "Keydal Accessories"))
        assertEquals("item_core_chip", icon("shops", "Zelkova Blacksmiths"))
        assertEquals("point_inn", icon("shops", "Aunt Corinne's House"))
        assertEquals("point_exchange", icon("shops", "Central Exchange"))
        assertEquals("acc_belt", icon("accessories", "Silver Belt"))
        assertEquals("col_insect", icon("collectibles", "Rib Grasshopper"))
        assertEquals("weapon_dual_scythes", icon("rare_blades", "Roc"))
        assertEquals("weapon_bunnie", icon("rare_blades", "MOMO"))
        // Every one of these has a kind to show.
        listOf("shops", "torna_shops", "pouch_items", "collectibles", "accessories", "torna_accessories", "misc_items", "collection_points").forEach { list ->
            assertEquals(list, emptyList<String>(), reference.items(list).filter { it.icon == null }.map { it.title })
        }
    }

    @Test
    fun `only two weapons in the affinity charts have no icon`() = runBlocking {
        val weapons = Campaign.entries.flatMap { reference.blades(it) }.map { it.weapon }.toSet()
        assertEquals(setOf("Crosier", "Gunknives"), weapons.filter { GameIcon.ofWeapon(it) == null }.toSet())
    }
}
