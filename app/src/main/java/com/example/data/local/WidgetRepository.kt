package com.example.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class WidgetRepository(
    private val context: Context,
    private val dao: WidgetDao = WidgetDatabase.getInstance(context).widgetDao(),
) {
    fun observeWidgets(): Flow<List<WidgetConfigEntity>> = dao.observeAll()

    suspend fun getAllWidgets(): List<WidgetConfigEntity> = dao.getAllOnce()

    suspend fun getWidgetById(id: Long): WidgetConfigEntity? = dao.getById(id)

    suspend fun getWidgetByAppWidgetId(appWidgetId: Int): WidgetConfigEntity? =
        dao.getByAppWidgetId(appWidgetId)

    suspend fun saveWidget(config: WidgetConfigEntity): Long {
        val now = System.currentTimeMillis()
        return if (config.id == 0L) {
            dao.insert(config.copy(createdAt = now, updatedAt = now))
        } else {
            val updated = config.copy(updatedAt = now)
            dao.update(updated)
            updated.id
        }
    }

    suspend fun bindAppWidgetId(widgetRecordId: Long, appWidgetId: Int) {
        // Ensure each appWidgetId maps to at most one record
        dao.unbindAppWidgetId(appWidgetId)
        dao.bindAppWidgetId(widgetRecordId, appWidgetId)
    }

    suspend fun unbindAppWidgetIds(appWidgetIds: IntArray) {
        appWidgetIds.forEach { appWidgetId ->
            dao.unbindAppWidgetId(appWidgetId)
        }
    }

    suspend fun deleteWidget(config: WidgetConfigEntity) {
        dao.deleteById(config.id)
        val remaining = dao.getAllOnce()
        withContext(Dispatchers.IO) {
            if (remaining.none { it.sourceImagePath == config.sourceImagePath }) {
                File(config.sourceImagePath).delete()
            }
            if (remaining.none { it.croppedImagePath == config.croppedImagePath }) {
                File(config.croppedImagePath).delete()
            }
        }
    }

    suspend fun duplicateForAppWidget(sourceConfig: WidgetConfigEntity, appWidgetId: Int): Long {
        val widgetsDir = File(context.filesDir, "widgets").apply { mkdirs() }
        val token = "${System.currentTimeMillis()}_${appWidgetId}"
        val newSource = File(widgetsDir, "source_$token.png")
        val newCropped = File(widgetsDir, "cropped_$token.png")

        withContext(Dispatchers.IO) {
            File(sourceConfig.sourceImagePath).takeIf { it.exists() }?.copyTo(newSource, overwrite = true)
            File(sourceConfig.croppedImagePath).takeIf { it.exists() }?.copyTo(newCropped, overwrite = true)
        }

        dao.unbindAppWidgetId(appWidgetId)
        return dao.insert(
            sourceConfig.copy(
                id = 0L,
                appWidgetId = appWidgetId,
                sourceImagePath = newSource.absolutePath,
                croppedImagePath = newCropped.absolutePath,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }
}
