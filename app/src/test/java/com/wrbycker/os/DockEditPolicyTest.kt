package com.wrbycker.os

import com.wrbycker.os.data.JsonBackupCodec
import com.wrbycker.os.domain.DockEditPolicy
import com.wrbycker.os.domain.model.DockConfig
import com.wrbycker.os.domain.model.DockSlot
import com.wrbycker.os.domain.model.LauncherConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DockEditPolicyTest {

    private val dock = DockConfig(
        slotCount = 4,
        slots = listOf("a", "b", "c", "d").mapIndexed { i, pkg -> DockSlot(i, pkg, "swipe.$pkg") }
    )

    private fun DockConfig.apps() = slots.map { it.primaryPackage }

    @Test
    fun `removing apps keeps the rest in order and can empty the dock for good`() {
        val three = DockEditPolicy.removeApp(dock, 1)
        assertEquals(listOf("a", "c", "d"), three.apps())
        assertEquals(listOf(0, 1, 2), three.slots.map { it.index })

        val empty = (0..3).fold(dock) { current, _ -> DockEditPolicy.removeApp(current, 0) }
        assertTrue(empty.slots.isEmpty())
        val reloaded = JsonBackupCodec().decodeConfig(JsonBackupCodec().encodeConfig(LauncherConfig(dockConfig = empty)))!!
        assertTrue("An emptied dock must not be refilled on restart", reloaded.dockConfig.customized)
    }

    @Test
    fun `changing adding and moving apps never duplicates one or exceeds the limit`() {
        assertEquals(listOf("a", "x", "c", "d"), DockEditPolicy.setApp(dock, 1, "x").apps())
        assertEquals(listOf("c", "b", "a", "d"), DockEditPolicy.setApp(dock, 0, "c").apps())
        assertEquals(dock, DockEditPolicy.setApp(dock, 4, "x"))

        val three = DockEditPolicy.removeApp(dock, 3)
        assertEquals(listOf("a", "b", "c", "x"), DockEditPolicy.setApp(three, 3, "x").apps())
        assertEquals(three, DockEditPolicy.setApp(three, 3, "a"))
        assertEquals(listOf("a", "c", "b", "d"), DockEditPolicy.moveEarlier(dock, 2).apps())
        assertEquals(dock, DockEditPolicy.moveEarlier(dock, 0))
    }

    @Test
    fun `swipe up app can be changed or removed without touching the main app`() {
        assertEquals("x", DockEditPolicy.setSwipeUpApp(dock, 2, "x").slots[2].swipeUpPackage)
        val cleared = DockEditPolicy.setSwipeUpApp(dock, 2, null)
        assertNull(cleared.slots[2].swipeUpPackage)
        assertEquals(dock.apps(), cleared.apps())
    }

    @Test
    fun `backups from before the dock editor still load`() {
        val old = JsonBackupCodec().encodeConfig(LauncherConfig(dockConfig = dock)).replace(",\"customized\":false", "")
        assertFalse(old.contains("customized"))
        assertEquals(dock, JsonBackupCodec().decodeConfig(old)!!.dockConfig)
    }
}
