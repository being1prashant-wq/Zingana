package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.editor.CropEditorScreen
import com.example.ui.editor.CropEditorViewModel
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.theme.InvisiblePhotoWidgetTheme
import com.example.widget.PinRequestResult
import com.example.widget.WidgetPinHelper

private const val ROUTE_HOME = "home"
private const val ROUTE_EDITOR_NEW = "editor/new"
private const val ROUTE_EDITOR_EDIT = "editor/edit/{widgetId}"

class MainActivity : ComponentActivity() {
    private val homeViewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
        )

        setContent {
            InvisiblePhotoWidgetTheme {
                val navController = rememberNavController()
                val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                ) {
                    composable(ROUTE_HOME) {
                        val editorLauncherModel: CropEditorViewModel = viewModel()
                        val photoPickerLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.PickVisualMedia(),
                            onResult = { uri ->
                                if (uri != null) {
                                    editorLauncherModel.resetForNewWidget()
                                    editorLauncherModel.importPhotoUri(uri)
                                    navController.navigate(ROUTE_EDITOR_NEW)
                                }
                            },
                        )

                        HomeScreen(
                            uiState = homeState,
                            onAddNewWidget = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onEditWidget = { item ->
                                navController.navigate("editor/edit/${item.id}")
                            },
                            onPinWidget = { item ->
                                homeViewModel.requestPinWidget(item)
                            },
                            onRequestDelete = homeViewModel::requestDelete,
                            onConfirmDelete = homeViewModel::confirmDelete,
                            onDismissDelete = homeViewModel::dismissDelete,
                            onDismissMessage = homeViewModel::clearStatusMessage,
                        )
                    }

                    composable(ROUTE_EDITOR_NEW) { backStackEntry ->
                        // Share the CropEditorViewModel scoped to the Home backStackEntry when creating from picker,
                        // or create a fresh instance if entered directly.
                        val parentEntry = runCatching {
                            navController.getBackStackEntry(ROUTE_HOME)
                        }.getOrNull()
                        val editorViewModel: CropEditorViewModel = if (parentEntry != null) {
                            viewModel(parentEntry)
                        } else {
                            viewModel(backStackEntry)
                        }
                        val editorState by editorViewModel.uiState.collectAsStateWithLifecycle()

                        CropEditorScreen(
                            uiState = editorState,
                            title = stringResource(R.string.editor_title),
                            showPinAction = true,
                            onNavigateBack = { navController.popBackStack() },
                            onPhotoPicked = editorViewModel::importPhotoUri,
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
                                editorViewModel.saveWidget {
                                    navController.popBackStack()
                                }
                            },
                            onSaveAndPin = {
                                editorViewModel.saveWidget { savedId ->
                                    homeViewModel.requestPinWidgetById(savedId)
                                    navController.popBackStack()
                                }
                            },
                            onDismissError = editorViewModel::clearError,
                        )
                    }

                    composable(
                        route = ROUTE_EDITOR_EDIT,
                        arguments = listOf(
                            navArgument("widgetId") { type = NavType.LongType },
                        ),
                    ) { backStackEntry ->
                        val widgetId = backStackEntry.arguments?.getLong("widgetId") ?: 0L
                        val editorViewModel: CropEditorViewModel = viewModel(backStackEntry)
                        val editorState by editorViewModel.uiState.collectAsStateWithLifecycle()

                        androidx.compose.runtime.LaunchedEffect(widgetId) {
                            editorViewModel.loadExistingWidget(widgetId)
                        }

                        CropEditorScreen(
                            uiState = editorState,
                            title = stringResource(R.string.editor_title),
                            showPinAction = editorState.boundAppWidgetId == null,
                            onNavigateBack = { navController.popBackStack() },
                            onPhotoPicked = editorViewModel::importPhotoUri,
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
                                editorViewModel.saveWidget {
                                    navController.popBackStack()
                                }
                            },
                            onSaveAndPin = {
                                editorViewModel.saveWidget { savedId ->
                                    homeViewModel.requestPinWidgetById(savedId)
                                    navController.popBackStack()
                                }
                            },
                            onDismissError = editorViewModel::clearError,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        homeViewModel.reconcileActiveWidgets()
    }
}
