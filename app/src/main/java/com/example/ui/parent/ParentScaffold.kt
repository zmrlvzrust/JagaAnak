package com.example.ui.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.ScreenshotMonitor
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AlertSeverity
import com.example.data.AppCategory
import com.example.data.AppRule
import com.example.data.ApprovalRequest
import com.example.data.ChildDevice
import com.example.data.Family
import com.example.data.FamilyTask
import com.example.data.GeofenceZone
import com.example.data.LocationLog
import com.example.data.MirrorSession
import com.example.data.RequestStatus
import com.example.data.SafetyAlert
import com.example.data.TaskStatus
import com.example.data.UiState
import com.example.data.UsageLog
import com.example.ui.theme.JetBrainsMonoFamily

enum class ParentTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("Beranda", Icons.Rounded.Home, Icons.Outlined.Home, "tab_parent_home"),
    MIRROR("Layar", Icons.Rounded.ScreenshotMonitor, Icons.Outlined.ScreenshotMonitor, "tab_parent_mirror"),
    MISSIONS("Misi", Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents, "tab_parent_missions"),
    RULES("Aturan", Icons.Rounded.Tune, Icons.Outlined.Tune, "tab_parent_rules"),
    LOCATION("Lokasi", Icons.Rounded.LocationOn, Icons.Outlined.LocationOn, "tab_parent_location"),
}

@Composable
fun ParentScaffold(
    family: Family,
    devicesState: UiState<List<ChildDevice>>,
    selectedDevice: ChildDevice?,
    requestsState: UiState<List<ApprovalRequest>>,
    appRulesState: UiState<List<AppRule>>,
    geofencesState: UiState<List<GeofenceZone>>,
    alertsState: UiState<List<SafetyAlert>>,
    usageLogsState: UiState<List<UsageLog>>,
    mirrorSessionState: UiState<MirrorSession?>,
    tasksState: UiState<List<FamilyTask>>,
    locationLogsState: UiState<List<LocationLog>>,
    snackbarHostState: SnackbarHostState,
    onSelectDevice: (String) -> Unit,
    onToggleLock: (ChildDevice, String) -> Unit,
    onAddBonusMinutes: (ChildDevice, Int) -> Unit,
    onUpdateDailyLimit: (ChildDevice, Int) -> Unit,
    onUpdateSchedule: (ChildDevice, Boolean, String, String, Boolean, String, String) -> Unit,
    onUpdateWeekendSchedule: (ChildDevice, Boolean, Int, String, String) -> Unit,
    onUpdateProtections: (ChildDevice, Boolean, Boolean) -> Unit,
    onUpdateKeywords: (ChildDevice, List<String>) -> Unit,
    onSendParentMessage: (ChildDevice, String) -> Unit,
    onTriggerRingDevice: (ChildDevice) -> Unit,
    onCreateTask: (ChildDevice, String, String, Int) -> Unit,
    onResolveTask: (FamilyTask, Boolean) -> Unit,
    onDeleteTask: (String) -> Unit,
    onResolveRequest: (ApprovalRequest, Boolean, String) -> Unit,
    onSaveAppRule: (String, String, String, AppCategory, Int, Boolean, String?) -> Unit,
    onDeleteAppRule: (String) -> Unit,
    onAddGeofence: (String, Double, Double, Int) -> Unit,
    onToggleGeofence: (GeofenceZone) -> Unit,
    onDeleteGeofence: (String) -> Unit,
    onAcknowledgeAlert: (String) -> Unit,
    onClearSos: (ChildDevice) -> Unit,
    onMirrorViewerChanged: (Boolean) -> Unit,
    onRegenerateCode: () -> Unit,
    onUpdatePin: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onSwitchRole: () -> Unit,
    onSignOut: () -> Unit,
) {
    var currentTab by remember { mutableStateOf(ParentTab.HOME) }
    var showSettings by remember { mutableStateOf(false) }

    BackHandler(enabled = currentTab != ParentTab.HOME) {
        currentTab = ParentTab.HOME
    }

    val pendingCount = ((requestsState as? UiState.Success)?.data ?: emptyList())
        .count { it.parsedStatus == RequestStatus.PENDING }
    val submittedTaskCount = ((tasksState as? UiState.Success)?.data ?: emptyList())
        .count { it.parsedStatus == TaskStatus.SUBMITTED }
    val highAlertCount = ((alertsState as? UiState.Success)?.data ?: emptyList())
        .count { !it.acknowledged && it.parsedSeverity == AlertSeverity.HIGH }

    val devices = (devicesState as? UiState.Success)?.data ?: emptyList()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        ParentTab.entries.forEach { tab ->
                            val badgeNum = when (tab) {
                                ParentTab.MISSIONS -> submittedTaskCount
                                ParentTab.RULES -> pendingCount
                                ParentTab.LOCATION -> highAlertCount
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeNum > 0) {
                                                Badge { Text(badgeNum.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (currentTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.padding(top = 12.dp))
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "JagaAnak",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.padding(top = 20.dp))
                        ParentTab.entries.forEach { tab ->
                            val badgeNum = when (tab) {
                                ParentTab.MISSIONS -> submittedTaskCount
                                ParentTab.RULES -> pendingCount
                                ParentTab.LOCATION -> highAlertCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeNum > 0) Badge { Text(badgeNum.toString()) }
                                        }
                                    ) {
                                        Icon(
                                            if (currentTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Clean header bar
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 860.dp)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = family.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        Text(
                                            text = "Kode Pairing: ${family.pairingCode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFamily,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showSettings = true },
                                    modifier = Modifier.testTag("parent_settings_button"),
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "Pengaturan Keluarga")
                                }
                            }

                            if (devices.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    devices.forEach { dev ->
                                        FilterChip(
                                            selected = selectedDevice?.id == dev.id,
                                            onClick = { onSelectDevice(dev.id) },
                                            label = { Text(dev.childName) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .widthIn(max = 860.dp),
                    ) {
                        when (currentTab) {
                            ParentTab.HOME -> ParentHomeScreen(
                                family = family,
                                devicesState = devicesState,
                                selectedDevice = selectedDevice,
                                requestsState = requestsState,
                                usageLogsState = usageLogsState,
                                alertsState = alertsState,
                                tasksState = tasksState,
                                onToggleLock = onToggleLock,
                                onAddBonusMinutes = onAddBonusMinutes,
                                onSendParentMessage = onSendParentMessage,
                                onTriggerRingDevice = onTriggerRingDevice,
                                onOpenMirrorTab = { currentTab = ParentTab.MIRROR },
                                onOpenRulesTab = { currentTab = ParentTab.RULES },
                                onOpenMissionsTab = { currentTab = ParentTab.MISSIONS },
                                onResolveRequest = onResolveRequest,
                                onClearSos = onClearSos,
                                onOpenSettings = { showSettings = true },
                            )
                            ParentTab.MIRROR -> ParentMirrorScreen(
                                selectedDevice = selectedDevice,
                                mirrorSessionState = mirrorSessionState,
                                onViewerChanged = onMirrorViewerChanged,
                                onToggleLock = onToggleLock,
                                onOpenSettings = { showSettings = true },
                            )
                            ParentTab.MISSIONS -> ParentTasksScreen(
                                selectedDevice = selectedDevice,
                                tasksState = tasksState,
                                onCreateTask = onCreateTask,
                                onResolveTask = onResolveTask,
                                onDeleteTask = onDeleteTask,
                            )
                            ParentTab.RULES -> ParentRulesScreen(
                                selectedDevice = selectedDevice,
                                requestsState = requestsState,
                                appRulesState = appRulesState,
                                onUpdateDailyLimit = onUpdateDailyLimit,
                                onUpdateSchedule = onUpdateSchedule,
                                onUpdateWeekendSchedule = onUpdateWeekendSchedule,
                                onUpdateProtections = onUpdateProtections,
                                onUpdateKeywords = onUpdateKeywords,
                                onResolveRequest = onResolveRequest,
                                onSaveAppRule = onSaveAppRule,
                                onDeleteAppRule = onDeleteAppRule,
                            )
                            ParentTab.LOCATION -> ParentLocationScreen(
                                selectedDevice = selectedDevice,
                                geofencesState = geofencesState,
                                alertsState = alertsState,
                                locationLogsState = locationLogsState,
                                onTriggerRingDevice = onTriggerRingDevice,
                                onAddGeofence = onAddGeofence,
                                onToggleGeofence = onToggleGeofence,
                                onDeleteGeofence = onDeleteGeofence,
                                onAcknowledgeAlert = onAcknowledgeAlert,
                                onClearSos = onClearSos,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        ParentSettingsDialog(
            family = family,
            devices = devices,
            onDismiss = { showSettings = false },
            onRegenerateCode = onRegenerateCode,
            onUpdatePin = onUpdatePin,
            onVerifyPin = onVerifyPin,
            onSwitchRole = {
                showSettings = false
                onSwitchRole()
            },
            onSignOut = {
                showSettings = false
                onSignOut()
            },
        )
    }
}
