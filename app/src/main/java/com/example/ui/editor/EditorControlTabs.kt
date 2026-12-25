package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CornerRadiusPresets
import com.example.domain.ExportedActivityInfo
import com.example.domain.InstalledAppInfo
import com.example.domain.SupportedAppFunction
import com.example.domain.SupportedAppFunctions
import com.example.domain.WidgetClickActionType

@Composable
fun StyleSettingsPanel(
    customName: String,
    cornerRadiusDp: Int,
    onCustomNameChange: (String) -> Unit,
    onCornerRadiusChange: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = customName,
            onValueChange = onCustomNameChange,
            singleLine = true,
            label = { Text(stringResource(R.string.widget_name_label)) },
            placeholder = { Text(stringResource(R.string.widget_name_placeholder)) },
            supportingText = {
                Text(
                    text = stringResource(R.string.widget_name_helper),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("widget_name_input"),
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.corner_radius_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.corner_radius_value_format, cornerRadiusDp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.testTag("corner_radius_value"),
                )
            }

            Slider(
                value = cornerRadiusDp.toFloat(),
                onValueChange = { onCornerRadiusChange(it.toInt()) },
                valueRange = CornerRadiusPresets.MIN_DP.toFloat()..CornerRadiusPresets.MAX_DP.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.secondary,
                    activeTrackColor = MaterialTheme.colorScheme.secondary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("corner_radius_slider"),
            )

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(CornerRadiusPresets.all, key = { it.label }) { preset ->
                    val selected = cornerRadiusDp == preset.dp
                    FilterChip(
                        selected = selected,
                        onClick = { onCornerRadiusChange(preset.dp) },
                        label = { Text("${preset.label} (${preset.dp}dp)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        modifier = Modifier.testTag("corner_preset_${preset.dp}"),
                    )
                }
            }
        }
    }
}

@Composable
fun ClickActionSettingsPanel(
    uiState: CropEditorUiState,
    onSelectActionType: (WidgetClickActionType) -> Unit,
    onSelectApp: (InstalledAppInfo) -> Unit,
    onRequestLoadActivities: (String) -> Unit,
    onSelectActivity: (ExportedActivityInfo) -> Unit,
    onSelectFunction: (SupportedAppFunction) -> Unit,
    onUpdateTargetData: (String) -> Unit,
) {
    var showAppPicker by remember { mutableStateOf(false) }
    var showActivityPicker by remember { mutableStateOf(false) }
    var showFunctionPicker by remember { mutableStateOf(false) }

    if (showAppPicker) {
        InstalledAppPickerDialog(
            apps = uiState.installedApps,
            isLoading = uiState.isLoadingApps,
            selectedPackage = uiState.clickTargetPackage,
            onSelectApp = onSelectApp,
            onDismiss = { showAppPicker = false },
        )
    }
    if (showActivityPicker) {
        ActivityPickerDialog(
            activities = uiState.exportedActivities,
            isLoading = uiState.isLoadingActivities,
            selectedClass = uiState.clickTargetClass,
            onSelectActivity = onSelectActivity,
            onDismiss = { showActivityPicker = false },
        )
    }
    if (showFunctionPicker) {
        FunctionPickerDialog(
            selectedFunctionId = uiState.clickTargetData,
            onSelectFunction = onSelectFunction,
            onDismiss = { showFunctionPicker = false },
        )
    }

    val options = listOf(
        WidgetClickActionType.NONE to stringResource(R.string.click_option_none),
        WidgetClickActionType.OPEN_APP to stringResource(R.string.click_option_open_app),
        WidgetClickActionType.OPEN_ACTIVITY to stringResource(R.string.click_option_open_activity),
        WidgetClickActionType.OPEN_FUNCTION to stringResource(R.string.click_option_open_function),
        WidgetClickActionType.OPEN_WEBSITE to stringResource(R.string.click_option_open_website),
        WidgetClickActionType.OPEN_SHORTCUT to stringResource(R.string.click_option_open_shortcut),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.on_widget_click_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(options, key = { it.first.storageValue }) { (type, label) ->
                FilterChip(
                    selected = uiState.clickActionType == type,
                    onClick = { onSelectActionType(type) },
                    label = { Text(label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.testTag("click_type_${type.storageValue}"),
                )
            }
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            when (uiState.clickActionType) {
                WidgetClickActionType.NONE -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Tapping this widget does nothing so it stays purely embedded.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                WidgetClickActionType.OPEN_APP -> {
                    OutlinedButton(
                        onClick = {
                            onSelectActionType(WidgetClickActionType.OPEN_APP)
                            showAppPicker = true
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_installed_app_button"),
                    ) {
                        Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uiState.clickTargetLabel?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.select_app_button),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                WidgetClickActionType.OPEN_ACTIVITY -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onSelectActionType(WidgetClickActionType.OPEN_ACTIVITY)
                                showAppPicker = true
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pick_activity_app_button"),
                        ) {
                            Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uiState.clickTargetPackage?.let {
                                    "${stringResource(R.string.change_app_button)} ($it)"
                                } ?: stringResource(R.string.select_app_button),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val pkg = uiState.clickTargetPackage
                                if (!pkg.isNullOrBlank()) {
                                    onRequestLoadActivities(pkg)
                                    showActivityPicker = true
                                }
                            },
                            enabled = !uiState.clickTargetPackage.isNullOrBlank(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pick_activity_button"),
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uiState.clickTargetClass?.substringAfterLast('.')?.let {
                                    uiState.clickTargetLabel?.ifBlank { it } ?: it
                                } ?: stringResource(R.string.select_activity_button),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                WidgetClickActionType.OPEN_FUNCTION -> {
                    OutlinedButton(
                        onClick = { showFunctionPicker = true },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pick_function_button"),
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = SupportedAppFunctions.labelFor(uiState.clickTargetData)
                                ?: stringResource(R.string.select_function_button),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                WidgetClickActionType.OPEN_WEBSITE -> {
                    OutlinedTextField(
                        value = uiState.clickTargetData.orEmpty(),
                        onValueChange = onUpdateTargetData,
                        singleLine = true,
                        label = { Text(stringResource(R.string.website_url_label)) },
                        placeholder = { Text(stringResource(R.string.website_url_placeholder)) },
                        leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("website_url_input"),
                    )
                }

                WidgetClickActionType.OPEN_SHORTCUT -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onSelectActionType(WidgetClickActionType.OPEN_SHORTCUT)
                                showAppPicker = true
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pick_shortcut_app_button"),
                        ) {
                            Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uiState.clickTargetLabel?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.select_app_button),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedTextField(
                            value = uiState.clickTargetData.orEmpty(),
                            onValueChange = onUpdateTargetData,
                            singleLine = true,
                            label = { Text(stringResource(R.string.shortcut_uri_label)) },
                            placeholder = { Text(stringResource(R.string.shortcut_uri_placeholder)) },
                            supportingText = {
                                Text(
                                    text = stringResource(R.string.shortcut_helper),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("shortcut_uri_input"),
                        )
                    }
                }
            }
        }
    }
}
