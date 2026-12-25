package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build

sealed interface PinRequestResult {
    data object Requested : PinRequestResult
    data object Unsupported : PinRequestResult
    data object Failed : PinRequestResult
}

object WidgetPinHelper {
    fun requestPin(context: Context, widgetRecordId: Long): PinRequestResult {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return PinRequestResult.Unsupported
        }
        val appWidgetManager = AppWidgetManager.getInstance(context)
        if (!appWidgetManager.isRequestPinAppWidgetSupported) {
            return PinRequestResult.Unsupported
        }

        val provider = ComponentName(context, PhotoAppWidgetProvider::class.java)
        val callbackIntent = Intent(context, PinSuccessReceiver::class.java).apply {
            action = PinSuccessReceiver.ACTION_WIDGET_PINNED
            putExtra(PinSuccessReceiver.EXTRA_WIDGET_RECORD_ID, widgetRecordId)
        }

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val successCallback = PendingIntent.getBroadcast(
            context,
            widgetRecordId.toInt(),
            callbackIntent,
            flags,
        )

        val accepted = runCatching {
            appWidgetManager.requestPinAppWidget(provider, null, successCallback)
        }.getOrDefault(false)

        return if (accepted) PinRequestResult.Requested else PinRequestResult.Failed
    }
}
