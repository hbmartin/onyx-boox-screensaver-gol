package me.haroldmartin.golwallpaper.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import me.haroldmartin.golwallpaper.CalendarUiIssue
import me.haroldmartin.golwallpaper.CalendarUiState
import me.haroldmartin.golwallpaper.R
import me.haroldmartin.golwallpaper.domain.CalendarHorizon
import me.haroldmartin.golwallpaper.domain.CalendarOverlaySettings
import me.haroldmartin.golwallpaper.domain.CalendarSource
import me.haroldmartin.golwallpaper.domain.OverlayCorner
import me.haroldmartin.golwallpaper.domain.OverlaySize
import me.haroldmartin.riso.RisoButton
import me.haroldmartin.riso.RisoButtonEmphasis
import me.haroldmartin.riso.RisoCheckboxRow
import me.haroldmartin.riso.RisoExpandableSection
import me.haroldmartin.riso.RisoOptionGroup
import me.haroldmartin.riso.RisoPickerAction
import me.haroldmartin.riso.RisoPickerDialog
import me.haroldmartin.riso.RisoSwitchRow
import me.haroldmartin.riso.RisoTheme

@Composable
@Suppress("LongMethod")
fun CalendarSection(
    settings: CalendarOverlaySettings,
    uiState: CalendarUiState,
    callbacks: CalendarSectionCallbacks,
    modifier: Modifier = Modifier,
) {
    var isExpanded by remember { mutableStateOf(false) }
    val selectedNames = selectedCalendarNames(settings, uiState.sources)
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
        onResult = callbacks.onPermissionResult,
    )
    val requestCalendarAccess = {
        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CALENDAR,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            callbacks.onOpenPicker()
        } else {
            permissionLauncher.launch(Manifest.permission.READ_CALENDAR)
        }
    }

    RisoExpandableSection(
        expanded = isExpanded,
        onExpandedChange = { isExpanded = it },
        modifier = modifier,
        title = {
            CalendarSectionTitle(
                isExpanded = isExpanded,
                isEnabled = settings.isEnabled,
                selectedNames = selectedNames,
            )
        },
    ) {
        CalendarOptions(
            settings = settings,
            uiState = uiState,
            onEnabledChange = { enabled ->
                if (!enabled) callbacks.onDisable() else requestCalendarAccess()
            },
            onOpenPicker = requestCalendarAccess,
            onSettingsChange = callbacks.onSettingsChange,
        )
    }

    if (uiState.isPickerVisible) {
        CalendarPickerDialog(
            sources = uiState.sources,
            selectedIds = uiState.draftSelectedIds,
            onToggle = callbacks.onToggleDraft,
            onConfirm = callbacks.onConfirmPicker,
            onDismiss = callbacks.onDismissPicker,
        )
    }
}

@Composable
private fun RowScope.CalendarSectionTitle(
    isExpanded: Boolean,
    isEnabled: Boolean,
    selectedNames: String,
) {
    val isStatusVisible = !isExpanded && isEnabled
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = stringResource(R.string.calendar_section_title),
            fontWeight = FontWeight.Bold,
            style = RisoTheme.typography.title,
        )
        if (isStatusVisible && selectedNames.isNotEmpty()) {
            Text(
                text = selectedNames,
                style = RisoTheme.typography.supporting,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (isStatusVisible) {
        CalendarEnabledBadge()
    }
}

@Composable
private fun CalendarEnabledBadge() {
    Text(
        text = stringResource(R.string.calendar_status_on),
        color = RisoTheme.colors.surface,
        fontWeight = FontWeight.Bold,
        style = RisoTheme.typography.label,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .background(
                color = RisoTheme.colors.content,
                shape = RisoTheme.shapes.control,
            )
            .padding(
                horizontal = RisoTheme.spacing.small,
                vertical = RisoTheme.spacing.extraSmall,
            ),
    )
}

private fun selectedCalendarNames(
    settings: CalendarOverlaySettings,
    sources: List<CalendarSource>,
): String = sources
    .filter { source -> source.id in settings.selectedCalendarIds }
    .joinToString { source -> source.displayName }

@Composable
private fun CalendarOptions(
    settings: CalendarOverlaySettings,
    uiState: CalendarUiState,
    onEnabledChange: (Boolean) -> Unit,
    onOpenPicker: () -> Unit,
    onSettingsChange: (CalendarOverlaySettings) -> Unit,
) = Column(
    modifier = Modifier.padding(start = RisoTheme.spacing.medium),
    verticalArrangement = Arrangement.spacedBy(RisoTheme.spacing.small),
) {
    RisoSwitchRow(checked = settings.isEnabled, onCheckedChange = onEnabledChange) {
        Text(stringResource(R.string.calendar_enable))
    }
    if (uiState.issue != null) Text(text = uiState.issue.displayText())
    if (settings.isEnabled) {
        RisoButton(onClick = onOpenPicker, emphasis = RisoButtonEmphasis.Strong) {
            val selectedNames = selectedCalendarNames(settings, uiState.sources)
            Text(selectedNames.ifEmpty { stringResource(R.string.calendar_choose) })
        }
        RisoOptionGroup(
            label = stringResource(R.string.calendar_horizon),
            options = listOf(
                stringResource(R.string.calendar_horizon_today) to CalendarHorizon.TODAY,
                stringResource(R.string.calendar_horizon_24_hours) to CalendarHorizon.NEXT_24_HOURS,
                stringResource(R.string.calendar_horizon_7_days) to CalendarHorizon.NEXT_7_DAYS,
            ),
            selected = settings.horizon,
            onSelectionChange = { horizon -> onSettingsChange(settings.copy(horizon = horizon)) },
        )
        RisoOptionGroup(
            label = stringResource(R.string.calendar_position),
            options = listOf(
                stringResource(R.string.calendar_top_left) to OverlayCorner.TOP_LEFT,
                stringResource(R.string.calendar_top_right) to OverlayCorner.TOP_RIGHT,
                stringResource(R.string.calendar_bottom_left) to OverlayCorner.BOTTOM_LEFT,
                stringResource(R.string.calendar_bottom_right) to OverlayCorner.BOTTOM_RIGHT,
            ),
            selected = settings.corner,
            onSelectionChange = { corner -> onSettingsChange(settings.copy(corner = corner)) },
        )
        RisoOptionGroup(
            label = stringResource(R.string.calendar_size),
            options = listOf(
                stringResource(R.string.calendar_small) to OverlaySize.SMALL,
                stringResource(R.string.calendar_medium) to OverlaySize.MEDIUM,
                stringResource(R.string.calendar_large) to OverlaySize.LARGE,
            ),
            selected = settings.size,
            onSelectionChange = { size -> onSettingsChange(settings.copy(size = size)) },
        )
    }
}

@Composable
private fun CalendarPickerDialog(
    sources: List<CalendarSource>,
    selectedIds: Set<Long>,
    onToggle: (Long) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    RisoPickerDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.calendar_choose),
        primaryPane = {
            LazyColumn {
                items(items = sources, key = CalendarSource::id) { source ->
                    CalendarSourceRow(
                        source = source,
                        isSelected = source.id in selectedIds,
                        onToggle = { onToggle(source.id) },
                    )
                }
            }
        },
        dismiss = RisoPickerAction(stringResource(R.string.calendar_cancel), onDismiss),
        confirm = RisoPickerAction(stringResource(R.string.calendar_done), onConfirm),
    )
}

@Composable
private fun CalendarSourceRow(
    source: CalendarSource,
    isSelected: Boolean,
    onToggle: () -> Unit,
) {
    RisoCheckboxRow(
        checked = isSelected,
        onCheckedChange = { onToggle() },
        modifier = Modifier.padding(vertical = RisoTheme.spacing.small),
    ) {
        Column {
            Text(source.displayName, fontWeight = FontWeight.Bold)
            Text(source.accountName)
            if (source.isPrimary) Text(stringResource(R.string.calendar_primary))
        }
    }
}

@Composable
@ReadOnlyComposable
private fun CalendarUiIssue.displayText(): String = stringResource(
    when (this) {
        CalendarUiIssue.PERMISSION_REQUIRED -> R.string.calendar_permission_required
        CalendarUiIssue.NO_CALENDARS -> R.string.calendar_no_sources
        CalendarUiIssue.SOURCES_UNAVAILABLE -> R.string.calendar_sources_unavailable
    },
)
