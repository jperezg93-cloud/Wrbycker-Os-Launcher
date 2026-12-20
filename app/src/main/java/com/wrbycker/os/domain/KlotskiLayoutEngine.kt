package com.wrbycker.os.domain

import com.wrbycker.os.domain.model.DesktopItemKind
import com.wrbycker.os.domain.model.DesktopItemRecord
import com.wrbycker.os.domain.model.GridRect

enum class ResizeEdge {
    LEFT, RIGHT, TOP, BOTTOM
}

object KlotskiLayoutEngine {
    const val GRID_COLS = 5
    const val GRID_ROWS = 5

    fun minMaxSpans(
        kind: DesktopItemKind,
        gridCols: Int = GRID_COLS,
        gridRows: Int = GRID_ROWS
    ): Pair<IntRange, IntRange> = when (kind) {
        DesktopItemKind.APP, DesktopItemKind.FOLDER -> (1..2) to (1..2)
        DesktopItemKind.NATIVE_WIDGET,
        DesktopItemKind.WIDGET_STACK,
        DesktopItemKind.ANDROID_WIDGET -> (1..gridCols.coerceAtLeast(1)) to (1..minOf(4, gridRows.coerceAtLeast(1)))
    }

    fun overlaps(a: GridRect, b: GridRect): Boolean {
        return a.col < b.endCol && a.endCol > b.col && a.row < b.endRow && a.endRow > b.row
    }

    fun isInsideGrid(
        rect: GridRect,
        gridCols: Int = GRID_COLS,
        gridRows: Int = GRID_ROWS
    ): Boolean {
        return rect.col >= 0 &&
            rect.row >= 0 &&
            rect.colSpan >= 1 &&
            rect.rowSpan >= 1 &&
            rect.endCol <= gridCols &&
            rect.endRow <= gridRows
    }

    fun canPlace(
        candidate: GridRect,
        items: List<DesktopItemRecord>,
        ignoreItemId: String? = null,
        gridCols: Int = GRID_COLS,
        gridRows: Int = GRID_ROWS
    ): Boolean {
        if (!isInsideGrid(candidate, gridCols, gridRows)) return false
        return items.none { item ->
            item.id != ignoreItemId && overlaps(candidate, item.rect)
        }
    }

    fun clampItemsToGrid(
        items: List<DesktopItemRecord>,
        gridCols: Int,
        gridRows: Int
    ): List<DesktopItemRecord> {
        val safeCols = gridCols.coerceIn(4, 5)
        val safeRows = gridRows.coerceIn(5, 7)
        val placed = mutableListOf<DesktopItemRecord>()
        items.forEach { item ->
            val colSpan = item.rect.colSpan.coerceIn(1, safeCols)
            val rowSpan = item.rect.rowSpan.coerceIn(1, safeRows)
            val col = item.rect.col.coerceIn(0, safeCols - colSpan)
            val row = item.rect.row.coerceIn(0, safeRows - rowSpan)
            val clampedRect = GridRect(col = col, row = row, colSpan = colSpan, rowSpan = rowSpan)
            val resolvedRect = if (canPlace(clampedRect, placed, gridCols = safeCols, gridRows = safeRows)) {
                clampedRect
            } else {
                findFirstAvailableSpot(placed, colSpan, rowSpan, safeCols, safeRows)
                    ?: findFirstAvailableSpot(placed, minOf(colSpan, 2), 1, safeCols, safeRows)
                    ?: clampedRect
            }
            placed += item.copy(rect = resolvedRect)
        }
        return placed
    }

    fun resizeItem(
        items: List<DesktopItemRecord>,
        itemId: String,
        edge: ResizeEdge,
        cellDelta: Int,
        gridCols: Int = GRID_COLS,
        gridRows: Int = GRID_ROWS
    ): List<DesktopItemRecord> {
        if (cellDelta == 0) return items
        val target = items.find { it.id == itemId } ?: return items
        val (colRange, rowRange) = minMaxSpans(target.kind, gridCols, gridRows)
        val r = target.rect

        val candidate = when (edge) {
            ResizeEdge.RIGHT -> {
                val newSpan = (r.colSpan + cellDelta).coerceIn(colRange.first, minOf(colRange.last, gridCols - r.col))
                r.copy(colSpan = newSpan)
            }
            ResizeEdge.LEFT -> {
                val desiredCol = (r.col + cellDelta).coerceIn(0, r.endCol - colRange.first)
                val newSpan = (r.endCol - desiredCol).coerceIn(colRange.first, colRange.last)
                val adjustedCol = (r.endCol - newSpan).coerceAtLeast(0)
                r.copy(col = adjustedCol, colSpan = newSpan)
            }
            ResizeEdge.BOTTOM -> {
                val newSpan = (r.rowSpan + cellDelta).coerceIn(rowRange.first, minOf(rowRange.last, gridRows - r.row))
                r.copy(rowSpan = newSpan)
            }
            ResizeEdge.TOP -> {
                val desiredRow = (r.row + cellDelta).coerceIn(0, r.endRow - rowRange.first)
                val newSpan = (r.endRow - desiredRow).coerceIn(rowRange.first, rowRange.last)
                val adjustedRow = (r.endRow - newSpan).coerceAtLeast(0)
                r.copy(row = adjustedRow, rowSpan = newSpan)
            }
        }

        if (candidate == r || !canPlace(candidate, items, ignoreItemId = itemId, gridCols = gridCols, gridRows = gridRows)) {
            return items
        }

        return items.map { if (it.id == itemId) it.copy(rect = candidate) else it }
    }

    fun moveItem(
        items: List<DesktopItemRecord>,
        itemId: String,
        targetCol: Int,
        targetRow: Int,
        gridCols: Int = GRID_COLS,
        gridRows: Int = GRID_ROWS
    ): List<DesktopItemRecord> {
        val target = items.find { it.id == itemId } ?: return items
        val clampedCol = targetCol.coerceIn(0, (gridCols - target.rect.colSpan).coerceAtLeast(0))
        val clampedRow = targetRow.coerceIn(0, (gridRows - target.rect.rowSpan).coerceAtLeast(0))
        val candidate = target.rect.copy(col = clampedCol, row = clampedRow)
        if (!canPlace(candidate, items, ignoreItemId = itemId, gridCols = gridCols, gridRows = gridRows)) return items
        return items.map { if (it.id == itemId) it.copy(rect = candidate) else it }
    }

    fun findFirstAvailableSpot(
        items: List<DesktopItemRecord>,
        colSpan: Int = 1,
        rowSpan: Int = 1,
        gridCols: Int = GRID_COLS,
        gridRows: Int = GRID_ROWS
    ): GridRect? {
        val safeColSpan = colSpan.coerceIn(1, gridCols)
        val safeRowSpan = rowSpan.coerceIn(1, gridRows)
        for (row in 0..(gridRows - safeRowSpan)) {
            for (col in 0..(gridCols - safeColSpan)) {
                val rect = GridRect(col = col, row = row, colSpan = safeColSpan, rowSpan = safeRowSpan)
                if (canPlace(rect, items, gridCols = gridCols, gridRows = gridRows)) return rect
            }
        }
        return null
    }

    /**
     * Maps logical desktop page index (0-based) to HorizontalPager index without breaking indices
     * when Wrbycker Pulse (-1 panel) is toggled on or off.
     */
    fun pagerIndexForDesktopPage(desktopPageIndex: Int, pulseEnabled: Boolean): Int {
        val safeDesktop = desktopPageIndex.coerceAtLeast(0)
        return if (pulseEnabled) safeDesktop + 1 else safeDesktop
    }

    fun desktopPageIndexForPager(pagerIndex: Int, pulseEnabled: Boolean): Int? {
        return if (pulseEnabled) {
            if (pagerIndex == 0) null else (pagerIndex - 1).coerceAtLeast(0)
        } else {
            pagerIndex.coerceAtLeast(0)
        }
    }
}
