package me.haroldmartin.golwallpaper

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import me.haroldmartin.golwallpaper.ui.CalendarSection
import me.haroldmartin.golwallpaper.ui.CalendarSectionCallbacks
import me.haroldmartin.golwallpaper.ui.ExternalOverlaysCallbacks
import me.haroldmartin.golwallpaper.ui.ExternalOverlaysSection
import me.haroldmartin.golwallpaper.ui.FullScreenPreview
import me.haroldmartin.golwallpaper.ui.LayersCallbacks
import me.haroldmartin.golwallpaper.ui.LayersSection
import me.haroldmartin.golwallpaper.ui.PreviewFloatingActionButton
import me.haroldmartin.golwallpaper.ui.SettingsPanel
import me.haroldmartin.golwallpaper.utils.isOnyxAutoFreezeEnabled
import me.haroldmartin.golwallpaper.utils.isOnyxDevice
import me.haroldmartin.golwallpaper.utils.openOnyxFreezeSettings
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoLink
import me.haroldmartin.riso.RisoScaffold

private val PREVIEW_FAB_CLEARANCE = 80.dp

@OptIn(ExperimentalComposeUiApi::class)
@Composable
@Suppress("LongMethod")
fun MainScreen(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val previewUiState by viewModel.previewUiState.collectAsStateWithLifecycle()
    val calendarUiState by viewModel.calendarUiState.collectAsStateWithLifecycle()
    val externalOverlaysUiState by viewModel.externalOverlaysUiState.collectAsStateWithLifecycle()
    val isOnyx = remember { isOnyxDevice() }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isAutoFreezeEnabled by remember { mutableStateOf<Boolean?>(null) }

    DisposableEffect(keys = arrayOf(lifecycleOwner, viewModel, isOnyx, context)) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.startCalendarObservation()
                viewModel.refreshExternalOverlays(context)
            } else if (event == Lifecycle.Event.ON_RESUME && isOnyx) {
                isAutoFreezeEnabled = isOnyxAutoFreezeEnabled(context.packageName)
            } else if (event == Lifecycle.Event.ON_STOP) {
                viewModel.pausePreview()
                viewModel.stopCalendarObservation()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopCalendarObservation()
        }
    }

    DisposableEffect(
        keys = arrayOf(
            uiState.layers,
            uiState.bgColor,
            uiState.settings.cellSize,
            uiState.calendarOverlaySettings,
            uiState.externalOverlays,
        ),
    ) {
        viewModel.resyncPreview()
        onDispose {}
    }

    val externalOverlayPackages = remember(uiState.externalOverlays) {
        uiState.externalOverlays.map { overlay -> overlay.packageName }.toSet()
    }
    DisposableEffect(keys = arrayOf(externalOverlayPackages, context)) {
        viewModel.refreshExternalOverlays(context)
        onDispose {}
    }

    RisoScaffold(
        floatingActionButton = {
            PreviewFloatingActionButton(onClick = viewModel::openPreview)
        },
        primaryPane = {
            if (isOnyx && isAutoFreezeEnabled != false) {
                RisoLink(
                    text = stringResource(R.string.freeze_alert),
                    onClick = {
                        openOnyxFreezeSettings(context)
                    },
                )
            }
            SettingsPanel(
                backgroundColor = uiState.bgColor,
                settings = uiState.settings,
                showWallpaperTarget = !isOnyx,
                onBackgroundColorChange = { color -> viewModel.setBgColor(context, color) },
                onSettingsChange = { settings -> viewModel.updateSettings(context, settings) },
            )
            CalendarSection(
                settings = uiState.calendarOverlaySettings,
                uiState = calendarUiState,
                callbacks = remember(viewModel, context) {
                    CalendarSectionCallbacks(
                        onPermissionResult = viewModel::onCalendarPermissionResult,
                        onOpenPicker = viewModel::openCalendarPicker,
                        onDisable = { viewModel.disableCalendarOverlay(context) },
                        onSettingsChange = { settings -> viewModel.updateCalendarOverlay(context, settings) },
                        onToggleDraft = viewModel::toggleDraftCalendar,
                        onConfirmPicker = { viewModel.confirmCalendarSelection(context) },
                        onDismissPicker = viewModel::dismissCalendarPicker,
                    )
                },
            )
            ExternalOverlaysSection(
                overlays = uiState.externalOverlays,
                uiState = externalOverlaysUiState,
                callbacks = remember(viewModel, context) {
                    ExternalOverlaysCallbacks(
                        onUpdateOverlay = { overlay, update ->
                            viewModel.updateExternalOverlay(context, overlay, update)
                        },
                        onRemoveOverlay = { overlay ->
                            viewModel.removeExternalOverlay(context, overlay)
                        },
                        onRequestOverlayRefresh = { overlay ->
                            viewModel.refreshExternalOverlay(context, overlay)
                        },
                        onRequestAppRefresh = { packageName ->
                            viewModel.refreshExternalOverlayApp(context, packageName)
                        },
                    )
                },
            )
            LayersSection(
                layers = uiState.layers,
                callbacks = LayersCallbacks(
                    onAdd = { viewModel.addLayer(context) },
                    onRemove = { index -> viewModel.removeLayer(context, index) },
                    onMoveUp = { index -> viewModel.moveLayerUp(context, index) },
                    onMoveDown = { index -> viewModel.moveLayerDown(context, index) },
                    onColorChange = { index, color ->
                        viewModel.setLayerFgColor(context, index, color)
                    },
                    onRuleChange = { index, rule ->
                        viewModel.setLayerRule(context, index, rule)
                    },
                    onResetPattern = { index, pattern, startingPattern ->
                        viewModel.resetLayer(
                            context = context,
                            index = index,
                            pattern = pattern,
                            startingPattern = startingPattern,
                        )
                    },
                ),
            )
            RisoButton(
                onClick = { viewModel.openIssues(context) },
            ) {
                Text(stringResource(R.string.report_issue))
            }
            Spacer(Modifier.height(PREVIEW_FAB_CLEARANCE))
        },
    )

    if (previewUiState.isOpen) {
        FullScreenPreview(
            state = previewUiState,
            onDismiss = viewModel::closePreview,
            onPlayPause = if (previewUiState.isPlaying) viewModel::pausePreview else viewModel::playPreview,
            onStep = viewModel::stepPreview,
            onResync = viewModel::resyncPreview,
            onFramePresent = viewModel::onPreviewFramePresented,
        )
    }
}
