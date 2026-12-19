package com.wrbycker.os.domain

import kotlin.math.abs

enum class DockSwipeAction {
    NONE,
    LAUNCH_SECONDARY,
    OPEN_DRAWER
}

/**
 * Density-independent touch gesture thresholds separating Dock icon swipeUpPackage
 * from opening the Hybrid App Drawer and horizontal HorizontalPager scrolling.
 */
object DockGesturePolicy {
    const val DOCK_SWIPE_UP_DP = 44f
    const val DRAWER_SWIPE_UP_DP = 56f
    const val CANVAS_DRAWER_SWIPE_UP_DP = 64f
    const val VERTICAL_DOMINANCE_RATIO = 1.35f
    const val CANVAS_DOMINANCE_RATIO = 1.50f

    fun classifyDockSlotSwipe(
        totalDxPx: Float,
        totalDyPx: Float,
        density: Float,
        hasSwipeUpApp: Boolean
    ): DockSwipeAction {
        val safeDensity = density.coerceAtLeast(1f)
        if (totalDyPx >= 0f) return DockSwipeAction.NONE
        val absDy = abs(totalDyPx)
        val absDx = abs(totalDxPx)
        if (absDy < absDx * VERTICAL_DOMINANCE_RATIO) return DockSwipeAction.NONE

        return when {
            hasSwipeUpApp && absDy >= DOCK_SWIPE_UP_DP * safeDensity -> DockSwipeAction.LAUNCH_SECONDARY
            !hasSwipeUpApp && absDy >= DRAWER_SWIPE_UP_DP * safeDensity -> DockSwipeAction.OPEN_DRAWER
            else -> DockSwipeAction.NONE
        }
    }

    fun shouldOpenDrawerFromSearchBar(
        totalDxPx: Float,
        totalDyPx: Float,
        density: Float
    ): Boolean {
        val safeDensity = density.coerceAtLeast(1f)
        if (totalDyPx >= 0f) return false
        val absDy = abs(totalDyPx)
        val absDx = abs(totalDxPx)
        return absDy >= DRAWER_SWIPE_UP_DP * safeDensity && absDy >= absDx * VERTICAL_DOMINANCE_RATIO
    }

    fun shouldOpenDrawerFromCanvas(
        totalDxPx: Float,
        totalDyPx: Float,
        density: Float,
        isEditingKlotski: Boolean
    ): Boolean {
        if (isEditingKlotski) return false
        val safeDensity = density.coerceAtLeast(1f)
        if (totalDyPx >= 0f) return false
        val absDy = abs(totalDyPx)
        val absDx = abs(totalDxPx)
        return absDy >= CANVAS_DRAWER_SWIPE_UP_DP * safeDensity && absDy >= absDx * CANVAS_DOMINANCE_RATIO
    }
}

object PoledShieldPolicy {
    const val MAX_CURVED_EDGE_MARGIN_DP = 18

    fun safeCurvedEdgeMarginDp(requestedDp: Int): Int =
        requestedDp.coerceIn(0, MAX_CURVED_EDGE_MARGIN_DP)

    fun burnInShiftPx(enabled: Boolean, phase: Int): Pair<Int, Int> {
        if (!enabled) return 0 to 0
        return when (Math.floorMod(phase, 4)) {
            1 -> 2 to 0
            2 -> 2 to 2
            3 -> 0 to 2
            else -> 0 to 0
        }
    }
}
