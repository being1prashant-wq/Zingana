package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.local.WidgetConfigEntity
import com.example.data.local.WidgetRepository
import com.example.domain.ImageCropEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PhotoAppWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> {
                val pendingResult = goAsync()
                val appContext = context.applicationContext
                scope.launch {
                    try {
                        refreshAllWidgets(appContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        scope.launch {
            try {
                val repository = WidgetRepository(appContext)
                appWidgetIds.forEach { appWidgetId ->
                    val config = repository.getWidgetByAppWidgetId(appWidgetId)
                    pushWidgetRemoteViews(appContext, appWidgetManager, appWidgetId, config)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        scope.launch {
            try {
                val repository = WidgetRepository(appContext)
                val config = repository.getWidgetByAppWidgetId(appWidgetId)
                pushWidgetRemoteViews(appContext, appWidgetManager, appWidgetId, config)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        scope.launch {
            try {
                val repository = WidgetRepository(appContext)
                repository.unbindAppWidgetIds(appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun pushWidgetRemoteViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            config: WidgetConfigEntity?,
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_photo)
            val options = runCatching { appWidgetManager.getAppWidgetOptions(appWidgetId) }.getOrNull()
            val minW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
            val maxW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) ?: 0
            val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            val maxH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0
            val widthDp = if (minW > 0) minW else maxW
            val heightDp = if (maxH > 0) maxH else minH

            val bitmap = config?.let {
                ImageCropEngine.loadBitmapForWidget(
                    context = context,
                    croppedPath = it.croppedImagePath,
                    cornerRadiusDp = it.cornerRadiusDp,
                    widgetWidthDp = widthDp,
                    widgetHeightDp = heightDp,
                )
            }

            if (bitmap != null) {
                views.setViewVisibility(R.id.widget_photo_image, View.VISIBLE)
                views.setImageViewBitmap(R.id.widget_photo_image, bitmap)
            } else {
                views.setImageViewResource(R.id.widget_photo_image, android.R.color.transparent)
                views.setViewVisibility(R.id.widget_photo_image, View.INVISIBLE)
            }

            // Attach an independent, unique PendingIntent per widget (or clear if No Action).
            val pendingIntent = WidgetActionExecutor.buildUniquePendingIntent(
                context = context,
                appWidgetId = appWidgetId,
                config = config,
            )
            views.setOnClickPendingIntent(R.id.widget_photo_image, pendingIntent)

            // Always perform a full updateAppWidget call so previous RemoteViews bitmaps are released cleanly.
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        suspend fun refreshWidget(context: Context, appWidgetId: Int) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val config = WidgetRepository(appContext).getWidgetByAppWidgetId(appWidgetId)
            pushWidgetRemoteViews(appContext, manager, appWidgetId, config)
        }

        suspend fun refreshAllWidgets(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, PhotoAppWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            val repository = WidgetRepository(appContext)
            ids.forEach { appWidgetId ->
                val config = repository.getWidgetByAppWidgetId(appWidgetId)
                pushWidgetRemoteViews(appContext, manager, appWidgetId, config)
            }
        }
    }
}
