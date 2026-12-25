package com.safemode.safekeepingforxc2

import com.safemode.safekeepingforxc2.data.reference.AFFINITY_CHARTS_ID
import com.safemode.safekeepingforxc2.data.repository.ChecklistRepository
import com.safemode.safekeepingforxc2.data.repository.ContentFilter
import com.safemode.safekeepingforxc2.domain.ProgressCount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecklistRepositoryTest {

    private val dao = FakeChecklistDao()
    private val counters = FakeCounterDao()
    private val filter = MutableStateFlow(ContentFilter())
    private val repository = ChecklistRepository(dao, counters, bundledReference(), filter)

    @Test
    fun `progress counts ticks that are in the list and ignores the rest`() = runTest {
        repository.setChecked("uniques", "um_32", true)
        repository.setChecked("uniques", "not_a_monster", true)
        repository.setChecked("deeds", "deed_82", true)

        val (uniques, deeds) = repository.observeProgress(listOf("uniques", "deeds")).first()

        assertEquals(ProgressCount(1, 85), uniques)
        assertEquals(ProgressCount(1, 52), deeds)
    }

    @Test
    fun `turning content off removes it from both numbers`() = runTest {
        repository.setChecked("quests_dlc", "q_2770", true)
        assertEquals(ProgressCount(1, 24), repository.observeProgress(listOf("quests_dlc")).first().single())

        filter.value = ContentFilter(expansionPass = false)
        assertEquals(ProgressCount(0, 0), repository.observeProgress(listOf("quests_dlc")).first().single())
    }

    @Test
    fun `switch 2 content can be left out`() = runTest {
        assertEquals(ProgressCount(0, 55), repository.observeProgress(listOf("rare_blades")).first().single())

        filter.value = ContentFilter(switch2 = false)
        assertEquals(ProgressCount(0, 53), repository.observeProgress(listOf("rare_blades")).first().single())
    }

    @Test
    fun `new game plus switch leaves out the second page of driver skills`() = runTest {
        filter.value = ContentFilter(newGamePlus = false)
        assertEquals(ProgressCount(0, 90), repository.observeProgress(listOf("driver_charts")).first().single())
    }

    @Test
    fun `unticking takes the item back out`() = runTest {
        repository.setChecked("uniques", "um_32", true)
        repository.setChecked("uniques", "um_32", false)
        assertEquals(emptySet<String>(), repository.observeChecked("uniques").first())
    }

    @Test
    fun `reaching the target ticks the item and dropping below unticks it`() = runTest {
        val id = "bl_1018/sp1_2"
        repository.setCount(AFFINITY_CHARTS_ID, id, 4, target = 5)
        assertTrue(repository.observeChecked(AFFINITY_CHARTS_ID).first().isEmpty())

        repository.setCount(AFFINITY_CHARTS_ID, id, 9, target = 5)
        assertEquals(setOf(id), repository.observeChecked(AFFINITY_CHARTS_ID).first())
        assertEquals(mapOf(id to 5), repository.observeCounts(AFFINITY_CHARTS_ID).first())

        repository.setCount(AFFINITY_CHARTS_ID, id, 3, target = 5)
        assertTrue(repository.observeChecked(AFFINITY_CHARTS_ID).first().isEmpty())
    }

    @Test
    fun `clearing some items leaves the others alone`() = runTest {
        repository.setChecked(AFFINITY_CHARTS_ID, listOf("bl_1018/key_1", "bl_1019/key_1"), true)
        repository.setCount(AFFINITY_CHARTS_ID, "bl_1018/sp1_2", 2, target = 5)

        repository.clearItems(AFFINITY_CHARTS_ID, listOf("bl_1018/key_1", "bl_1018/sp1_2"))

        assertEquals(setOf("bl_1019/key_1"), repository.observeChecked(AFFINITY_CHARTS_ID).first())
        assertTrue(repository.observeCounts(AFFINITY_CHARTS_ID).first().isEmpty())
    }
}
