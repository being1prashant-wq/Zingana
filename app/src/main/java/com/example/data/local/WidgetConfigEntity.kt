package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.SupportedAppFunctions
import com.example.domain.WidgetClickActionType

@Entity(tableName = "widget_configs")
data class WidgetConfigEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val appWidgetId: Int? = null,
    val customName: String = "",
    val sourceImagePath: String,
    val croppedImagePath: String,
    val gridCols: Int = 2,
    val gridRows: Int = 2,
    val isFreeform: Boolean = false,
    val freeformAspectRatio: Float = 1f,
    val cropScale: Float = 1f,
    val cropOffsetX: Float = 0f,
    val cropOffsetY: Float = 0f,
    val cornerRadiusDp: Int = 14,
    val clickActionType: String = WidgetClickActionType.NONE.storageValue,
    val clickTargetPackage: String? = null,
    val clickTargetClass: String? = null,
    val clickTargetLabel: String? = null,
    val clickTargetData: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val effectiveAspectRatio: Float
        get() = if (isFreeform) {
            freeformAspectRatio.coerceIn(0.3f, 3.0f)
        } else {
            gridCols.coerceAtLeast(1).toFloat() / gridRows.coerceAtLeast(1).toFloat()
        }

    val resolvedActionType: WidgetClickActionType
        get() = WidgetClickActionType.fromStorage(clickActionType)

    val displayName: String
        get() = customName.trim().ifEmpty { "Widget #$id" }

    val clickActionSummary: String
        get() = when (resolvedActionType) {
            WidgetClickActionType.NONE -> "No Action"
            WidgetClickActionType.OPEN_APP ->
                clickTargetLabel?.takeIf { it.isNotBlank() }?.let { "Opens $it" }
                    ?: clickTargetPackage?.let { "Opens app" }
                    ?: "Open App"
            WidgetClickActionType.OPEN_ACTIVITY ->
                clickTargetLabel?.takeIf { it.isNotBlank() }?.let { "Activity: $it" }
                    ?: "Open Activity"
            WidgetClickActionType.OPEN_FUNCTION ->
                SupportedAppFunctions.labelFor(clickTargetData)
                    ?: clickTargetLabel?.takeIf { it.isNotBlank() }
                    ?: "App Function"
            WidgetClickActionType.OPEN_WEBSITE ->
                clickTargetData?.takeIf { it.isNotBlank() }
                    ?.removePrefix("https://")
                    ?.removePrefix("http://")
                    ?.substringBefore("/")
                    ?.let { "Web: $it" }
                    ?: "Open Website"
            WidgetClickActionType.OPEN_SHORTCUT ->
                clickTargetLabel?.takeIf { it.isNotBlank() }?.let { "Shortcut: $it" }
                    ?: clickTargetData?.takeIf { it.isNotBlank() }?.let { "Link: ${it.take(22)}" }
                    ?: "Open Shortcut"
        }
}
