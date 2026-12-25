package com.example.ui.home

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.WidgetConfigEntity
import com.example.data.local.WidgetRepository
import com.example.widget.PhotoAppWidgetProvider
import com.example.widget.PinRequestResult
import com.example.widget.WidgetPinHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val widgets: List<WidgetConfigEntity> = emptyList(),
    val pendingDelete: WidgetConfigEntity? = null,
    val statusMessage: String? = null,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = WidgetRepository(application)
    private val pendingDelete = MutableStateFlow<WidgetConfigEntity?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeWidgets(),
        pendingDelete,
        statusMessage,
    ) { widgets, deleteTarget, message ->
        HomeUiState(
            widgets = widgets,
            pendingDelete = deleteTarget,
            statusMessage = message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(),
    )

    fun reconcileActiveWidgets() {
        viewModelScope.launch(Dispatchers.IO) {
            val context = getApplication<Application>()
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PhotoAppWidgetProvider::class.java)
            val activeIds = manager.getAppWidgetIds(component).toSet()
            val stored = repository.getAllWidgets()
            stored.forEach { config ->
                val boundId = config.appWidgetId
                if (boundId != null && boundId !in activeIds) {
                    repository.unbindAppWidgetIds(intArrayOf(boundId))
                }
            }
        }
    }

    fun requestDelete(config: WidgetConfigEntity) {
        pendingDelete.value = config
    }

    fun dismissDelete() {
        pendingDelete.value = null
    }

    fun confirmDelete() {
        val target = pendingDelete.value ?: return
        pendingDelete.value = null
        viewModelScope.launch {
            val boundId = target.appWidgetId
            repository.deleteWidget(target)
            if (boundId != null) {
                PhotoAppWidgetProvider.refreshWidget(getApplication(), boundId)
            }
        }
    }

    fun requestPinWidget(config: WidgetConfigEntity) {
        requestPinWidgetById(config.id)
    }

    fun requestPinWidgetById(widgetRecordId: Long) {
        val context = getApplication<Application>()
        when (WidgetPinHelper.requestPin(context, widgetRecordId)) {
            PinRequestResult.Requested -> {
                statusMessage.value = context.getString(R.string.pin_requested_message)
            }
            PinRequestResult.Unsupported, PinRequestResult.Failed -> {
                statusMessage.value = context.getString(R.string.pin_unsupported_message)
            }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
