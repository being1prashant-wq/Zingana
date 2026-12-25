package com.example.domain

enum class AspectSelectionMode {
    PRESET,
    CUSTOM_GRID,
    FREEFORM,
}

data class GridPreset(
    val cols: Int,
    val rows: Int,
) {
    val label: String get() = "${cols}×${rows}"
    val ratio: Float get() = cols.toFloat() / rows.toFloat()
}

object WidgetAspectPresets {
    val all: List<GridPreset> = listOf(
        GridPreset(1, 1),
        GridPreset(2, 1),
        GridPreset(1, 2),
        GridPreset(2, 2),
        GridPreset(2, 3),
        GridPreset(3, 2),
        GridPreset(3, 3),
        GridPreset(3, 4),
        GridPreset(4, 2),
        GridPreset(4, 3),
        GridPreset(4, 4),
    )

    fun isStandardPreset(cols: Int, rows: Int): Boolean =
        all.any { it.cols == cols && it.rows == rows }
}
