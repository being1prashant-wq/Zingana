package com.example.widget

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.example.R
import com.example.data.local.WidgetConfigEntity
import com.example.domain.InstalledAppsHelper
import com.example.domain.SupportedAppFunctions
import com.example.domain.WidgetClickActionType

sealed interface ResolvedActionResult {
    data class Ready(val intent: Intent) : ResolvedActionResult
    data class Error(val messageResId: Int) : ResolvedActionResult
    data object NoAction : ResolvedActionResult
}

object WidgetActionExecutor {
    const val ACTION_WIDGET_CLICK = "com.example.widget.ACTION_WIDGET_CLICK"
    const val EXTRA_APP_WIDGET_ID = "extra_app_widget_id"
    const val EXTRA_WIDGET_RECORD_ID = "extra_widget_record_id"

    /**
     * Builds a unique PendingIntent per appWidgetId so setting an action on one widget
     * never overwrites another widget's PendingIntent on Xiaomi HyperOS or stock Android.
     */
    fun buildUniquePendingIntent(
        context: Context,
        appWidgetId: Int,
        config: WidgetConfigEntity?,
    ): PendingIntent? {
        if (config == null || config.resolvedActionType == WidgetClickActionType.NONE) {
            return null
        }

        val clickIntent = Intent(context, WidgetClickActivity::class.java).apply {
            action = ACTION_WIDGET_CLICK
            // Unique URI per widget guarantees Intent.filterEquals() treats every widget distinctly.
            data = Uri.parse("photowidget://click/$appWidgetId")
            putExtra(EXTRA_APP_WIDGET_ID, appWidgetId)
            putExtra(EXTRA_WIDGET_RECORD_ID, config.id)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }

        return PendingIntent.getActivity(
            context,
            appWidgetId,
            clickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun resolveIntent(context: Context, config: WidgetConfigEntity): ResolvedActionResult {
        return when (config.resolvedActionType) {
            WidgetClickActionType.NONE -> ResolvedActionResult.NoAction

            WidgetClickActionType.OPEN_APP -> {
                val pkg = config.clickTargetPackage?.takeIf { it.isNotBlank() }
                    ?: return ResolvedActionResult.Error(R.string.error_no_target_configured)
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                    ?: return ResolvedActionResult.Error(R.string.error_app_unavailable)
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                ResolvedActionResult.Ready(launch)
            }

            WidgetClickActionType.OPEN_ACTIVITY -> {
                val pkg = config.clickTargetPackage?.takeIf { it.isNotBlank() }
                    ?: return ResolvedActionResult.Error(R.string.error_no_target_configured)
                val cls = config.clickTargetClass?.takeIf { it.isNotBlank() }
                    ?: return ResolvedActionResult.Error(R.string.error_activity_unavailable)
                val intent = Intent().apply {
                    component = ComponentName(pkg, cls)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                if (intent.resolveActivity(context.packageManager) == null) {
                    ResolvedActionResult.Error(R.string.error_activity_unavailable)
                } else {
                    ResolvedActionResult.Ready(intent)
                }
            }

            WidgetClickActionType.OPEN_FUNCTION -> {
                val intent = buildFunctionIntent(config.clickTargetData)
                    ?: return ResolvedActionResult.Error(R.string.error_no_target_configured)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(context.packageManager) == null) {
                    ResolvedActionResult.Error(R.string.error_function_unavailable)
                } else {
                    ResolvedActionResult.Ready(intent)
                }
            }

            WidgetClickActionType.OPEN_WEBSITE -> {
                val normalized = InstalledAppsHelper.normalizeWebsiteUrl(config.clickTargetData)
                    ?: return ResolvedActionResult.Error(R.string.error_website_unavailable)
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ResolvedActionResult.Ready(intent)
            }

            WidgetClickActionType.OPEN_SHORTCUT -> {
                val uriText = config.clickTargetData?.trim().orEmpty()
                val pkg = config.clickTargetPackage?.takeIf { it.isNotBlank() }
                val cls = config.clickTargetClass?.takeIf { it.isNotBlank() }

                val intent = when {
                    uriText.isNotEmpty() -> {
                        val parsed = runCatching { Uri.parse(uriText) }.getOrNull()
                            ?: return ResolvedActionResult.Error(R.string.error_shortcut_unavailable)
                        Intent(Intent.ACTION_VIEW, parsed).apply {
                            if (pkg != null) `package` = pkg
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    pkg != null && cls != null -> {
                        Intent().apply {
                            component = ComponentName(pkg, cls)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    pkg != null -> {
                        context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                        } ?: return ResolvedActionResult.Error(R.string.error_app_unavailable)
                    }
                    else -> return ResolvedActionResult.Error(R.string.error_no_target_configured)
                }

                if (intent.resolveActivity(context.packageManager) == null && pkg != null && uriText.isNotEmpty()) {
                    // Retry without package lock in case a different system handler owns the URI
                    val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(uriText)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (fallback.resolveActivity(context.packageManager) != null) {
                        ResolvedActionResult.Ready(fallback)
                    } else {
                        ResolvedActionResult.Error(R.string.error_shortcut_unavailable)
                    }
                } else {
                    ResolvedActionResult.Ready(intent)
                }
            }
        }
    }

    private fun buildFunctionIntent(functionId: String?): Intent? {
        return when (functionId) {
            SupportedAppFunctions.CAMERA_PHOTO -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            SupportedAppFunctions.CAMERA_VIDEO -> Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA)
            SupportedAppFunctions.OPEN_SETTINGS -> Intent(Settings.ACTION_SETTINGS)
            SupportedAppFunctions.WIFI_SETTINGS -> Intent(Settings.ACTION_WIFI_SETTINGS)
            SupportedAppFunctions.BLUETOOTH_SETTINGS -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            SupportedAppFunctions.DISPLAY_SETTINGS -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            SupportedAppFunctions.SOUND_SETTINGS -> Intent(Settings.ACTION_SOUND_SETTINGS)
            SupportedAppFunctions.SHOW_ALARMS -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            SupportedAppFunctions.SET_TIMER -> Intent(AlarmClock.ACTION_SET_TIMER)
            SupportedAppFunctions.OPEN_DIALER -> Intent(Intent.ACTION_DIAL)
            SupportedAppFunctions.OPEN_CALENDAR -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
            SupportedAppFunctions.WEB_SEARCH -> Intent(Intent.ACTION_WEB_SEARCH)
            SupportedAppFunctions.COMPOSE_EMAIL -> Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
            else -> null
        }
    }
}
