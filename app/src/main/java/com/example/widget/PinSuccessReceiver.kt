package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.WidgetRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PinSuccessReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_WIDGET_PINNED) return

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        val widgetRecordId = intent.getLongExtra(EXTRA_WIDGET_RECORD_ID, -1L)

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || widgetRecordId <= 0L) {
            return
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        scope.launch {
            try {
                val repository = WidgetRepository(appContext)
                repository.bindAppWidgetId(widgetRecordId, appWidgetId)
                PhotoAppWidgetProvider.refreshWidget(appContext, appWidgetId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_PINNED = "com.example.widget.ACTION_WIDGET_PINNED"
        const val EXTRA_WIDGET_RECORD_ID = "extra_widget_record_id"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
