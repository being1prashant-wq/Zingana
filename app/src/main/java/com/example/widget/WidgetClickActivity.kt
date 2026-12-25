package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.widget.Toast
import com.example.R
import com.example.data.local.WidgetRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Translucent, no-history trampoline activity triggered by a widget's unique PendingIntent.
 * Safely executes the configured action on Xiaomi HyperOS and Android 12+ and shows a brief
 * Toast if the target app or action is unavailable.
 */
class WidgetClickActivity : Activity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appWidgetId = intent?.getIntExtra(
            WidgetActionExecutor.EXTRA_APP_WIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val recordId = intent?.getLongExtra(WidgetActionExecutor.EXTRA_WIDGET_RECORD_ID, -1L) ?: -1L

        scope.launch {
            val config = withContext(Dispatchers.IO) {
                val repo = WidgetRepository(applicationContext)
                if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    repo.getWidgetByAppWidgetId(appWidgetId)
                } else {
                    null
                } ?: if (recordId > 0L) repo.getWidgetById(recordId) else null
            }

            if (config == null) {
                Toast.makeText(
                    applicationContext,
                    getString(R.string.error_no_target_configured),
                    Toast.LENGTH_SHORT,
                ).show()
                finish()
                return@launch
            }

            when (val result = WidgetActionExecutor.resolveIntent(this@WidgetClickActivity, config)) {
                is ResolvedActionResult.Ready -> {
                    val started = runCatching {
                        startActivity(result.intent)
                    }.isSuccess
                    if (!started) {
                        Toast.makeText(
                            applicationContext,
                            getString(R.string.error_app_unavailable),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
                is ResolvedActionResult.Error -> {
                    Toast.makeText(
                        applicationContext,
                        getString(result.messageResId),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                ResolvedActionResult.NoAction -> Unit
            }
            finish()
        }
    }
}
