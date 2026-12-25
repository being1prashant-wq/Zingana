package com.example.ui.editor

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.WidgetConfigEntity
import com.example.data.local.WidgetRepository
import com.example.domain.AspectSelectionMode
import com.example.domain.CornerRadiusPresets
import com.example.domain.CropTransform
import com.example.domain.ExportedActivityInfo
import com.example.domain.GridPreset
import com.example.domain.ImageCropEngine
import com.example.domain.InstalledAppInfo
import com.example.domain.InstalledAppsHelper
import com.example.domain.SupportedAppFunction
import com.example.domain.WidgetAspectPresets
import com.example.domain.WidgetClickActionType
import com.example.widget.PhotoAppWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

data class CropEditorUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val editingRecordId: Long? = null,
    val boundAppWidgetId: Int? = null,
    val customName: String = "",
    val cornerRadiusDp: Int = 14,
    val clickActionType: WidgetClickActionType = WidgetClickActionType.NONE,
    val clickTargetPackage: String? = null,
    val clickTargetClass: String? = null,
    val clickTargetLabel: String? = null,
    val clickTargetData: String? = null,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = false,
    val exportedActivities: List<ExportedActivityInfo> = emptyList(),
    val isLoadingActivities: Boolean = false,
    val sourceImagePath: String? = null,
    val existingCroppedPath: String? = null,
    val sourceBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val isPreviewMode: Boolean = false,
    val aspectMode: AspectSelectionMode = AspectSelectionMode.PRESET,
    val gridCols: Int = 2,
    val gridRows: Int = 2,
    val freeformAspectRatio: Float = 1f,
    val transform: CropTransform = CropTransform(),
) {
    val effectiveAspectRatio: Float
        get() = when (aspectMode) {
            AspectSelectionMode.FREEFORM -> freeformAspectRatio.coerceIn(0.35f, 2.8f)
            AspectSelectionMode.PRESET, AspectSelectionMode.CUSTOM_GRID ->
                gridCols.coerceAtLeast(1).toFloat() / gridRows.coerceAtLeast(1).toFloat()
        }
}

class CropEditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = WidgetRepository(application)

    private val _uiState = MutableStateFlow(CropEditorUiState())
    val uiState: StateFlow<CropEditorUiState> = _uiState.asStateFlow()

    fun loadExistingWidget(widgetId: Long) {
        if (widgetId <= 0L) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val record = repository.getWidgetById(widgetId)
            if (record == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = getApplication<Application>().getString(R.string.error_loading_image),
                    )
                }
                return@launch
            }
            applyRecordToState(record)
        }
    }

    fun loadExistingByAppWidgetId(appWidgetId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, boundAppWidgetId = appWidgetId) }
            val record = repository.getWidgetByAppWidgetId(appWidgetId)
            if (record != null) {
                applyRecordToState(record)
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private suspend fun applyRecordToState(record: WidgetConfigEntity) {
        val bitmap = ImageCropEngine.loadBitmapForEditor(record.sourceImagePath)
        val mode = when {
            record.isFreeform -> AspectSelectionMode.FREEFORM
            WidgetAspectPresets.isStandardPreset(record.gridCols, record.gridRows) -> AspectSelectionMode.PRESET
            else -> AspectSelectionMode.CUSTOM_GRID
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                editingRecordId = record.id,
                boundAppWidgetId = record.appWidgetId ?: it.boundAppWidgetId,
                customName = record.customName,
                cornerRadiusDp = record.cornerRadiusDp.coerceIn(
                    CornerRadiusPresets.MIN_DP,
                    CornerRadiusPresets.MAX_DP,
                ),
                clickActionType = record.resolvedActionType,
                clickTargetPackage = record.clickTargetPackage,
                clickTargetClass = record.clickTargetClass,
                clickTargetLabel = record.clickTargetLabel,
                clickTargetData = record.clickTargetData,
                sourceImagePath = record.sourceImagePath,
                existingCroppedPath = record.croppedImagePath,
                sourceBitmap = bitmap,
                previewBitmap = null,
                isPreviewMode = false,
                aspectMode = mode,
                gridCols = record.gridCols,
                gridRows = record.gridRows,
                freeformAspectRatio = record.freeformAspectRatio,
                transform = CropTransform(
                    scale = record.cropScale.coerceIn(1f, 6f),
                    normOffsetX = record.cropOffsetX.coerceIn(-1f, 1f),
                    normOffsetY = record.cropOffsetY.coerceIn(-1f, 1f),
                ),
                errorMessage = if (bitmap == null) {
                    getApplication<Application>().getString(R.string.error_loading_image)
                } else {
                    null
                },
            )
        }
    }

    fun resetForNewWidget() {
        _uiState.value = CropEditorUiState()
    }

    fun updateCustomName(name: String) {
        _uiState.update { it.copy(customName = name.take(40)) }
    }

    fun updateCornerRadius(radiusDp: Int) {
        _uiState.update {
            it.copy(
                cornerRadiusDp = radiusDp.coerceIn(
                    CornerRadiusPresets.MIN_DP,
                    CornerRadiusPresets.MAX_DP,
                ),
            )
        }
    }

    fun ensureInstalledAppsLoaded() {
        if (_uiState.value.installedApps.isNotEmpty() || _uiState.value.isLoadingApps) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            val apps = InstalledAppsHelper.loadInstalledApps(getApplication())
            _uiState.update { it.copy(installedApps = apps, isLoadingApps = false) }
        }
    }

    fun selectClickActionType(type: WidgetClickActionType) {
        _uiState.update { state ->
            if (state.clickActionType == type) {
                state
            } else {
                state.copy(
                    clickActionType = type,
                    // Clear incompatible payloads cleanly when switching action types
                    clickTargetClass = if (type == WidgetClickActionType.OPEN_ACTIVITY || type == WidgetClickActionType.OPEN_SHORTCUT) {
                        state.clickTargetClass
                    } else {
                        null
                    },
                    clickTargetData = if (type == WidgetClickActionType.OPEN_WEBSITE ||
                        type == WidgetClickActionType.OPEN_FUNCTION ||
                        type == WidgetClickActionType.OPEN_SHORTCUT
                    ) {
                        ""
                    } else {
                        null
                    },
                    clickTargetLabel = if (type == WidgetClickActionType.NONE) null else state.clickTargetLabel,
                    exportedActivities = if (type == WidgetClickActionType.OPEN_ACTIVITY) state.exportedActivities else emptyList(),
                )
            }
        }
        if (type == WidgetClickActionType.OPEN_APP ||
            type == WidgetClickActionType.OPEN_ACTIVITY ||
            type == WidgetClickActionType.OPEN_SHORTCUT
        ) {
            ensureInstalledAppsLoaded()
        }
    }

    fun selectTargetApp(app: InstalledAppInfo) {
        val currentType = _uiState.value.clickActionType
        _uiState.update {
            it.copy(
                clickTargetPackage = app.packageName,
                clickTargetClass = if (currentType == WidgetClickActionType.OPEN_APP) app.launcherClassName else null,
                clickTargetLabel = app.label,
                exportedActivities = emptyList(),
            )
        }
        if (currentType == WidgetClickActionType.OPEN_ACTIVITY) {
            loadActivitiesForApp(app.packageName)
        }
    }

    fun loadActivitiesForApp(packageName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingActivities = true, exportedActivities = emptyList()) }
            val activities = InstalledAppsHelper.loadExportedActivities(getApplication(), packageName)
            _uiState.update { it.copy(exportedActivities = activities, isLoadingActivities = false) }
        }
    }

    fun selectTargetActivity(activity: ExportedActivityInfo) {
        _uiState.update {
            it.copy(
                clickTargetPackage = activity.packageName,
                clickTargetClass = activity.className,
                clickTargetLabel = activity.label,
            )
        }
    }

    fun selectTargetFunction(function: SupportedAppFunction) {
        _uiState.update {
            it.copy(
                clickActionType = WidgetClickActionType.OPEN_FUNCTION,
                clickTargetPackage = null,
                clickTargetClass = null,
                clickTargetData = function.id,
                clickTargetLabel = function.label,
            )
        }
    }

    fun updateClickTargetData(data: String) {
        _uiState.update {
            it.copy(
                clickTargetData = data,
                clickTargetLabel = if (it.clickActionType == WidgetClickActionType.OPEN_WEBSITE) {
                    data.trim().removePrefix("https://").removePrefix("http://").substringBefore("/").ifBlank { null }
                } else {
                    it.clickTargetLabel
                },
            )
        }
    }

    fun importPhotoUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, isPreviewMode = false, previewBitmap = null) }
            val context = getApplication<Application>()
            val importedPath = ImageCropEngine.importUriToInternalStorage(context, uri)
            if (importedPath == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = context.getString(R.string.error_loading_image),
                    )
                }
                return@launch
            }
            val bitmap = ImageCropEngine.loadBitmapForEditor(importedPath)
            if (bitmap == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = context.getString(R.string.error_loading_image),
                    )
                }
                return@launch
            }
            val naturalAspect = (bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.35f, 2.8f)
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    sourceImagePath = importedPath,
                    sourceBitmap = bitmap,
                    previewBitmap = null,
                    isPreviewMode = false,
                    freeformAspectRatio = if (state.aspectMode == AspectSelectionMode.FREEFORM) naturalAspect else state.freeformAspectRatio,
                    transform = CropTransform(),
                    errorMessage = null,
                )
            }
        }
    }

    fun selectPreset(preset: GridPreset) {
        _uiState.update {
            it.copy(
                aspectMode = AspectSelectionMode.PRESET,
                gridCols = preset.cols,
                gridRows = preset.rows,
                isPreviewMode = false,
                previewBitmap = null,
            )
        }
    }

    fun selectCustomGridMode() {
        _uiState.update {
            it.copy(
                aspectMode = AspectSelectionMode.CUSTOM_GRID,
                isPreviewMode = false,
                previewBitmap = null,
            )
        }
    }

    fun updateCustomGrid(cols: Int, rows: Int) {
        _uiState.update {
            it.copy(
                aspectMode = AspectSelectionMode.CUSTOM_GRID,
                gridCols = cols.coerceIn(1, 6),
                gridRows = rows.coerceIn(1, 6),
                isPreviewMode = false,
                previewBitmap = null,
            )
        }
    }

    fun selectFreeformMode() {
        _uiState.update { state ->
            val natural = state.sourceBitmap?.let {
                (it.width.toFloat() / it.height.toFloat()).coerceIn(0.35f, 2.8f)
            } ?: state.effectiveAspectRatio
            state.copy(
                aspectMode = AspectSelectionMode.FREEFORM,
                freeformAspectRatio = natural,
                isPreviewMode = false,
                previewBitmap = null,
            )
        }
    }

    fun updateFreeformAspect(aspectRatio: Float) {
        _uiState.update {
            it.copy(
                aspectMode = AspectSelectionMode.FREEFORM,
                freeformAspectRatio = aspectRatio.coerceIn(0.35f, 2.8f),
                isPreviewMode = false,
                previewBitmap = null,
            )
        }
    }

    fun applyTransformGesture(
        zoomChange: Float,
        panChangeX: Float,
        panChangeY: Float,
        frameWidthPx: Float,
        frameHeightPx: Float,
    ) {
        val state = _uiState.value
        val bitmap = state.sourceBitmap ?: return
        if (frameWidthPx <= 1f || frameHeightPx <= 1f) return

        val imageAspect = bitmap.width.toFloat() / bitmap.height.toFloat()
        val cropAspect = state.effectiveAspectRatio

        val oldZoom = state.transform.scale.coerceIn(1f, 6f)
        val newZoom = (oldZoom * zoomChange).coerceIn(1f, 6f)

        val baseW: Float
        val baseH: Float
        if (imageAspect > cropAspect) {
            baseH = frameHeightPx
            baseW = frameHeightPx * imageAspect
        } else {
            baseW = frameWidthPx
            baseH = frameWidthPx / imageAspect
        }

        val oldMaxPanX = max(0f, (baseW * oldZoom - frameWidthPx) / 2f)
        val oldMaxPanY = max(0f, (baseH * oldZoom - frameHeightPx) / 2f)
        val newMaxPanX = max(0f, (baseW * newZoom - frameWidthPx) / 2f)
        val newMaxPanY = max(0f, (baseH * newZoom - frameHeightPx) / 2f)

        val oldTx = state.transform.normOffsetX * oldMaxPanX
        val oldTy = state.transform.normOffsetY * oldMaxPanY

        val newTx = (oldTx + panChangeX).coerceIn(-newMaxPanX, newMaxPanX)
        val newTy = (oldTy + panChangeY).coerceIn(-newMaxPanY, newMaxPanY)

        val newNormX = if (newMaxPanX > 0.5f) (newTx / newMaxPanX).coerceIn(-1f, 1f) else 0f
        val newNormY = if (newMaxPanY > 0.5f) (newTy / newMaxPanY).coerceIn(-1f, 1f) else 0f

        _uiState.update {
            it.copy(
                transform = CropTransform(
                    scale = newZoom,
                    normOffsetX = newNormX,
                    normOffsetY = newNormY,
                ),
            )
        }
    }

    fun updateZoom(newZoom: Float) {
        val clamped = newZoom.coerceIn(1f, 6f)
        _uiState.update { state ->
            state.copy(
                transform = state.transform.copy(scale = clamped),
                isPreviewMode = false,
                previewBitmap = null,
            )
        }
    }

    fun resetCrop() {
        _uiState.update { state ->
            val natural = state.sourceBitmap?.let {
                (it.width.toFloat() / it.height.toFloat()).coerceIn(0.35f, 2.8f)
            } ?: 1f
            state.copy(
                transform = CropTransform(),
                freeformAspectRatio = if (state.aspectMode == AspectSelectionMode.FREEFORM) natural else state.freeformAspectRatio,
                isPreviewMode = false,
                previewBitmap = null,
            )
        }
    }

    fun togglePreview() {
        val state = _uiState.value
        if (state.isPreviewMode) {
            _uiState.update { it.copy(isPreviewMode = false, previewBitmap = null) }
            return
        }
        val source = state.sourceBitmap ?: return
        viewModelScope.launch {
            val cropped = withContext(Dispatchers.Default) {
                val rect = ImageCropEngine.computeCropRect(
                    imageWidth = source.width,
                    imageHeight = source.height,
                    targetAspectRatio = state.effectiveAspectRatio,
                    transform = state.transform,
                )
                Bitmap.createBitmap(source, rect.left, rect.top, rect.width, rect.height)
            }
            _uiState.update { it.copy(isPreviewMode = true, previewBitmap = cropped) }
        }
    }

    fun saveWidget(
        overrideAppWidgetId: Int? = null,
        onSaved: (Long) -> Unit,
    ) {
        val state = _uiState.value
        val sourcePath = state.sourceImagePath ?: return
        if (state.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val context = getApplication<Application>()
            val croppedPath = ImageCropEngine.cropAndSaveToInternalStorage(
                context = context,
                sourcePath = sourcePath,
                targetAspectRatio = state.effectiveAspectRatio,
                transform = state.transform,
                existingCroppedPath = state.existingCroppedPath,
            )

            if (croppedPath == null) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = context.getString(R.string.error_saving_image),
                    )
                }
                return@launch
            }

            val targetAppWidgetId = overrideAppWidgetId ?: state.boundAppWidgetId
            val normalizedData = if (state.clickActionType == WidgetClickActionType.OPEN_WEBSITE) {
                InstalledAppsHelper.normalizeWebsiteUrl(state.clickTargetData) ?: state.clickTargetData?.trim()
            } else {
                state.clickTargetData?.trim()
            }

            val entity = WidgetConfigEntity(
                id = state.editingRecordId ?: 0L,
                appWidgetId = targetAppWidgetId,
                customName = state.customName.trim(),
                sourceImagePath = sourcePath,
                croppedImagePath = croppedPath,
                gridCols = state.gridCols,
                gridRows = state.gridRows,
                isFreeform = state.aspectMode == AspectSelectionMode.FREEFORM,
                freeformAspectRatio = state.freeformAspectRatio,
                cropScale = state.transform.scale,
                cropOffsetX = state.transform.normOffsetX,
                cropOffsetY = state.transform.normOffsetY,
                cornerRadiusDp = state.cornerRadiusDp.coerceIn(
                    CornerRadiusPresets.MIN_DP,
                    CornerRadiusPresets.MAX_DP,
                ),
                clickActionType = state.clickActionType.storageValue,
                clickTargetPackage = if (state.clickActionType == WidgetClickActionType.NONE) null else state.clickTargetPackage,
                clickTargetClass = if (state.clickActionType == WidgetClickActionType.NONE) null else state.clickTargetClass,
                clickTargetLabel = if (state.clickActionType == WidgetClickActionType.NONE) null else state.clickTargetLabel,
                clickTargetData = if (state.clickActionType == WidgetClickActionType.NONE) null else normalizedData,
            )

            val savedId = repository.saveWidget(entity)
            if (targetAppWidgetId != null) {
                repository.bindAppWidgetId(savedId, targetAppWidgetId)
                PhotoAppWidgetProvider.refreshWidget(context, targetAppWidgetId)
            }

            _uiState.update {
                it.copy(
                    isSaving = false,
                    editingRecordId = savedId,
                    existingCroppedPath = croppedPath,
                    boundAppWidgetId = targetAppWidgetId,
                )
            }
            onSaved(savedId)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
