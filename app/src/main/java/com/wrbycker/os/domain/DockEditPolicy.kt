package com.wrbycker.os.domain

import com.wrbycker.os.domain.model.DockConfig
import com.wrbycker.os.domain.model.DockSlot

/** Pure edits of the dock apps. Every edit marks the dock as customized, so it is never refilled. */
object DockEditPolicy {

    fun visibleSlots(dock: DockConfig): List<DockSlot> = dock.slots.take(dock.slotCount)

    /** Puts [packageName] at [position]; the position after the last slot adds a new one. */
    fun setApp(dock: DockConfig, position: Int, packageName: String): DockConfig {
        val slots = visibleSlots(dock).toMutableList()
        val existing = slots.indexOfFirst { it.primaryPackage == packageName }
        when {
            position in slots.indices -> {
                // Already in the dock: swap both apps instead of showing it twice
                if (existing >= 0) {
                    slots[existing] = slots[existing].copy(primaryPackage = slots[position].primaryPackage)
                }
                slots[position] = slots[position].copy(primaryPackage = packageName)
            }
            position == slots.size && slots.size < dock.slotCount && existing < 0 ->
                slots += DockSlot(index = position, primaryPackage = packageName)
            else -> return dock
        }
        return dock.withSlots(slots)
    }

    /** Null removes the app opened by swiping up on the icon. */
    fun setSwipeUpApp(dock: DockConfig, position: Int, packageName: String?): DockConfig {
        val slots = visibleSlots(dock).toMutableList()
        if (position !in slots.indices) return dock
        slots[position] = slots[position].copy(swipeUpPackage = packageName)
        return dock.withSlots(slots)
    }

    fun removeApp(dock: DockConfig, position: Int): DockConfig {
        val slots = visibleSlots(dock)
        if (position !in slots.indices) return dock
        return dock.withSlots(slots.filterIndexed { index, _ -> index != position })
    }

    fun moveEarlier(dock: DockConfig, position: Int): DockConfig {
        val slots = visibleSlots(dock).toMutableList()
        if (position !in 1..slots.lastIndex) return dock
        slots.add(position - 1, slots.removeAt(position))
        return dock.withSlots(slots)
    }

    private fun DockConfig.withSlots(slots: List<DockSlot>) = copy(
        slots = slots.mapIndexed { index, slot -> slot.copy(index = index) },
        customized = true
    )
}
