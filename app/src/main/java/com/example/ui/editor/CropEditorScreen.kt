package com.example.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AspectSelectionMode
import com.example.domain.ExportedActivityInfo
import com.example.domain.GridPreset
import com.example.domain.InstalledAppInfo
import com.example.domain.SupportedAppFunction
import com.example.domain.WidgetAspectPresets
import com.example.domain.WidgetClickActionType
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropEditorScreen(
    uiState: CropEditorUiState,
    title: String,
    showPinAction: Boolean,
    onNavigateBack: () -> Unit,
    onPhotoPicked: (android.net.Uri) -> Unit,
    onSelectPreset: (GridPreset) -> Unit,
    onSelectCustomMode: () -> Unit,
    onUpdateCustomGrid: (Int, Int) -> Unit,
    onSelectFreeformMode: () -> Unit,
    onUpdateFreeformAspect: (Float) -> Unit,
    onTransformGesture: (Float, Float, Float, Float, Float) -> Unit,
    onUpdateZoom: (Float) -> Unit,
    onResetCrop: () -> Unit,
    onTogglePreview: () -> Unit,
    onCustomNameChange: (String) -> Unit,
    onCornerRadiusChange: (Int) -> Unit,
    onSelectClickActionType: (WidgetClickActionType) -> Unit,
    onSelectTargetApp: (InstalledAppInfo) -> Unit,
    onRequestLoadActivities: (String) -> Unit,
    onSelectTargetActivity: (ExportedActivityInfo) -> Unit,
    onSelectTargetFunction: (SupportedAppFunction) -> Unit,
    onUpdateClickTargetData: (String) -> Unit,
    onSaveOnly: () -> Unit,
    onSaveAndPin: () -> Unit,
    onDismissError: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableIntStateOf(0) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onPhotoPicked(uri) },
    )

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            onDismissError()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("editor_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.testTag("change_photo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = stringResource(R.string.change_photo),
                        )
                    }
                    TextButton(
                        onClick = onTogglePreview,
                        enabled = uiState.sourceBitmap != null && !uiState.isLoading,
                        modifier = Modifier.testTag("preview_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (uiState.isPreviewMode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.isPreviewMode) stringResource(R.string.edit_crop) else stringResource(R.string.preview_crop),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                CropStage(
                    sourceBitmap = uiState.sourceBitmap,
                    previewBitmap = uiState.previewBitmap,
                    isPreviewMode = uiState.isPreviewMode,
                    targetAspectRatio = uiState.effectiveAspectRatio,
                    isFreeform = uiState.aspectMode == AspectSelectionMode.FREEFORM,
                    cornerRadiusDp = uiState.cornerRadiusDp,
                    transform = uiState.transform,
                    onTransformGesture = onTransformGesture,
                    onFreeformAspectChange = onUpdateFreeformAspect,
                    modifier = Modifier.fillMaxSize(),
                )

                if (uiState.isLoading) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(text = stringResource(R.string.loading_image), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Bottom Studio Controls Panel with Crop / Style / On Click tabs
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp),
                    ) {
                        TabRow(
                            selectedTabIndex = activeTab,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.secondary,
                            indicator = { tabPositions ->
                                if (activeTab < tabPositions.size) {
                                    TabRowDefaults.SecondaryIndicator(
                                        modifier = Modifier.tabIndicatorOffset(tabPositions[activeTab]),
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            },
                            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
                        ) {
                            Tab(
                                selected = activeTab == 0,
                                onClick = { activeTab = 0 },
                                text = { Text(stringResource(R.string.tab_crop), maxLines = 1) },
                                icon = { Icon(Icons.Filled.Crop, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                modifier = Modifier.testTag("editor_tab_crop"),
                            )
                            Tab(
                                selected = activeTab == 1,
                                onClick = { activeTab = 1 },
                                text = { Text(stringResource(R.string.tab_style), maxLines = 1) },
                                icon = { Icon(Icons.Filled.RoundedCorner, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                modifier = Modifier.testTag("editor_tab_style"),
                            )
                            Tab(
                                selected = activeTab == 2,
                                onClick = { activeTab = 2 },
                                text = { Text(stringResource(R.string.tab_click), maxLines = 1) },
                                icon = { Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                modifier = Modifier.testTag("editor_tab_click"),
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        when (activeTab) {
                            0 -> CropControlsSection(
                                uiState = uiState,
                                onSelectPreset = onSelectPreset,
                                onSelectCustomMode = onSelectCustomMode,
                                onUpdateCustomGrid = onUpdateCustomGrid,
                                onSelectFreeformMode = onSelectFreeformMode,
                                onUpdateZoom = onUpdateZoom,
                                onResetCrop = onResetCrop,
                            )
                            1 -> StyleSettingsPanel(
                                customName = uiState.customName,
                                cornerRadiusDp = uiState.cornerRadiusDp,
                                onCustomNameChange = onCustomNameChange,
                                onCornerRadiusChange = onCornerRadiusChange,
                            )
                            else -> ClickActionSettingsPanel(
                                uiState = uiState,
                                onSelectActionType = onSelectClickActionType,
                                onSelectApp = onSelectTargetApp,
                                onRequestLoadActivities = onRequestLoadActivities,
                                onSelectActivity = onSelectTargetActivity,
                                onSelectFunction = onSelectTargetFunction,
                                onUpdateTargetData = onUpdateClickTargetData,
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )

                        // Save Actions
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (showPinAction) {
                                OutlinedButton(
                                    onClick = onSaveOnly,
                                    enabled = uiState.sourceBitmap != null && !uiState.isSaving && !uiState.isLoading,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_widget_button"),
                                ) {
                                    Text(text = stringResource(R.string.save_widget))
                                }

                                Button(
                                    onClick = onSaveAndPin,
                                    enabled = uiState.sourceBitmap != null && !uiState.isSaving && !uiState.isLoading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(48.dp)
                                        .testTag("save_and_pin_button"),
                                ) {
                                    if (uiState.isSaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(text = stringResource(R.string.save_and_pin))
                                    }
                                }
                            } else {
                                Button(
                                    onClick = onSaveOnly,
                                    enabled = uiState.sourceBitmap != null && !uiState.isSaving && !uiState.isLoading,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("save_widget_button"),
                                ) {
                                    if (uiState.isSaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(text = stringResource(R.string.save_widget))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CropControlsSection(
    uiState: CropEditorUiState,
    onSelectPreset: (GridPreset) -> Unit,
    onSelectCustomMode: () -> Unit,
    onUpdateCustomGrid: (Int, Int) -> Unit,
    onSelectFreeformMode: () -> Unit,
    onUpdateZoom: (Float) -> Unit,
    onResetCrop: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onUpdateZoom(uiState.transform.scale - 0.25f) },
                enabled = !uiState.isPreviewMode && uiState.transform.scale > 1.01f,
                modifier = Modifier.testTag("zoom_out_button"),
            ) {
                Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.cd_zoom_out))
            }

            Slider(
                value = uiState.transform.scale,
                onValueChange = onUpdateZoom,
                valueRange = 1f..6f,
                enabled = !uiState.isPreviewMode && uiState.sourceBitmap != null,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.secondary,
                    activeTrackColor = MaterialTheme.colorScheme.secondary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("zoom_slider"),
            )

            IconButton(
                onClick = { onUpdateZoom(uiState.transform.scale + 0.25f) },
                enabled = !uiState.isPreviewMode && uiState.transform.scale < 5.99f,
                modifier = Modifier.testTag("zoom_in_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_zoom_in))
            }

            TextButton(
                onClick = onResetCrop,
                enabled = uiState.sourceBitmap != null,
                modifier = Modifier.testTag("reset_crop_button"),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = stringResource(R.string.reset_crop))
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(WidgetAspectPresets.all, key = { it.label }) { preset ->
                val selected = uiState.aspectMode == AspectSelectionMode.PRESET &&
                    uiState.gridCols == preset.cols &&
                    uiState.gridRows == preset.rows
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.testTag("preset_chip_${preset.cols}x${preset.rows}"),
                )
            }

            item(key = "custom") {
                FilterChip(
                    selected = uiState.aspectMode == AspectSelectionMode.CUSTOM_GRID,
                    onClick = onSelectCustomMode,
                    leadingIcon = { Icon(Icons.Filled.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.preset_custom)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.testTag("preset_custom_chip"),
                )
            }

            item(key = "freeform") {
                FilterChip(
                    selected = uiState.aspectMode == AspectSelectionMode.FREEFORM,
                    onClick = onSelectFreeformMode,
                    leadingIcon = { Icon(Icons.Filled.CropFree, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.preset_freeform)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.testTag("preset_freeform_chip"),
                )
            }
        }

        if (uiState.aspectMode == AspectSelectionMode.CUSTOM_GRID) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GridDimensionStepper(
                    label = stringResource(R.string.horizontal_cells),
                    value = uiState.gridCols,
                    onDecrement = { onUpdateCustomGrid(uiState.gridCols - 1, uiState.gridRows) },
                    onIncrement = { onUpdateCustomGrid(uiState.gridCols + 1, uiState.gridRows) },
                    tagPrefix = "custom_cols",
                    modifier = Modifier.weight(1f),
                )
                GridDimensionStepper(
                    label = stringResource(R.string.vertical_cells),
                    value = uiState.gridRows,
                    onDecrement = { onUpdateCustomGrid(uiState.gridCols, uiState.gridRows - 1) },
                    onIncrement = { onUpdateCustomGrid(uiState.gridCols, uiState.gridRows + 1) },
                    tagPrefix = "custom_rows",
                    modifier = Modifier.weight(1f),
                )
            }
        } else if (uiState.aspectMode == AspectSelectionMode.FREEFORM) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.freeform_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = String.format(Locale.US, "%.2f : 1", uiState.freeformAspectRatio),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
    }
}

@Composable
private fun GridDimensionStepper(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onDecrement,
                enabled = value > 1,
                modifier = Modifier.testTag("${tagPrefix}_dec"),
            ) {
                Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.cd_decrement), modifier = Modifier.size(18.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = value.toString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            IconButton(
                onClick = onIncrement,
                enabled = value < 6,
                modifier = Modifier.testTag("${tagPrefix}_inc"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_increment), modifier = Modifier.size(18.dp))
            }
        }
    }
}
