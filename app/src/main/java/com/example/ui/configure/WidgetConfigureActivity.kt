package com.example.ui.configure

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.WidgetConfigEntity
import com.example.data.local.WidgetRepository
import com.example.ui.editor.CropEditorScreen
import com.example.ui.editor.CropEditorViewModel
import com.example.ui.theme.InvisiblePhotoWidgetTheme
import com.example.widget.PhotoAppWidgetProvider
import kotlinx.coroutines.launch
import java.io.File

class WidgetConfigureActivity : ComponentActivity() {
    private val editorViewModel: CropEditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(Activity.RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        editorViewModel.loadExistingByAppWidgetId(appWidgetId)

        setContent {
            InvisiblePhotoWidgetTheme {
                val editorState by editorViewModel.uiState.collectAsStateWithLifecycle()
                val repository = remember { WidgetRepository(applicationContext) }
                val coroutineScope = rememberCoroutineScope()
                var savedDrafts by remember { mutableStateOf<List<WidgetConfigEntity>>(emptyList()) }

                LaunchedEffect(Unit) {
                    savedDrafts = repository.getAllWidgets()
                }

                if (editorState.sourceImagePath != null || editorState.isLoading) {
                    CropEditorScreen(
                        uiState = editorState,
                        title = stringResource(R.string.configure_title),
                        showPinAction = false,
                        onNavigateBack = { finish() },
                        onPhotoPicked = { uri -> editorViewModel.importPhotoUri(uri) },
                        onSelectPreset = editorViewModel::selectPreset,
                        onSelectCustomMode = editorViewModel::selectCustomGridMode,
                        onUpdateCustomGrid = editorViewModel::updateCustomGrid,
                        onSelectFreeformMode = editorViewModel::selectFreeformMode,
                        onUpdateFreeformAspect = editorViewModel::updateFreeformAspect,
                        onTransformGesture = editorViewModel::applyTransformGesture,
                        onUpdateZoom = editorViewModel::updateZoom,
                        onResetCrop = editorViewModel::resetCrop,
                        onTogglePreview = editorViewModel::togglePreview,
                        onCustomNameChange = editorViewModel::updateCustomName,
                        onCornerRadiusChange = editorViewModel::updateCornerRadius,
                        onSelectClickActionType = editorViewModel::selectClickActionType,
                        onSelectTargetApp = editorViewModel::selectTargetApp,
                        onRequestLoadActivities = editorViewModel::loadActivitiesForApp,
                        onSelectTargetActivity = editorViewModel::selectTargetActivity,
                        onSelectTargetFunction = editorViewModel::selectTargetFunction,
                        onUpdateClickTargetData = editorViewModel::updateClickTargetData,
                        onSaveOnly = {
                            editorViewModel.saveWidget(overrideAppWidgetId = appWidgetId) {
                                completeWithWidget(appWidgetId)
                            }
                        },
                        onSaveAndPin = {},
                        onDismissError = editorViewModel::clearError,
                    )
                } else {
                    ConfigurePickerScreen(
                        savedWidgets = savedDrafts,
                        onBack = { finish() },
                        onPhotoPicked = { uri -> editorViewModel.importPhotoUri(uri) },
                        onReuseSavedWidget = { saved ->
                            coroutineScope.launch {
                                if (saved.appWidgetId == null) {
                                    repository.bindAppWidgetId(saved.id, appWidgetId)
                                } else {
                                    repository.duplicateForAppWidget(saved, appWidgetId)
                                }
                                PhotoAppWidgetProvider.refreshWidget(applicationContext, appWidgetId)
                                completeWithWidget(appWidgetId)
                            }
                        },
                    )
                }
            }
        }
    }

    private fun completeWithWidget(appWidgetId: Int) {
        val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(Activity.RESULT_OK, resultIntent)
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigurePickerScreen(
    savedWidgets: List<WidgetConfigEntity>,
    onBack: () -> Unit,
    onPhotoPicked: (android.net.Uri) -> Unit,
    onReuseSavedWidget: (WidgetConfigEntity) -> Unit,
) {
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) onPhotoPicked(uri) },
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                title = { Text(stringResource(R.string.configure_title)) },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.pick_photo_prompt),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.pick_photo_subprompt),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("configure_pick_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.pick_photo_prompt))
                        }
                    }
                }

                if (savedWidgets.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(22.dp))
                    Text(
                        text = stringResource(R.string.saved_widgets_shortcut),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 120.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        items(savedWidgets, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .clickable { onReuseSavedWidget(item) }
                                    .testTag("reuse_widget_${item.id}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    AsyncImage(
                                        model = File(item.croppedImagePath),
                                        contentDescription = stringResource(R.string.cd_widget_preview),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(item.cornerRadiusDp.coerceIn(0, 36).dp)),
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
