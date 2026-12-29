package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.DeviceRole
import com.example.data.JagaAnakRepository
import com.example.data.SessionStore
import com.example.data.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.child.ChildHomeScreen
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.onboarding.RoleAndSetupScreen
import com.example.ui.parent.ParentScaffold
import com.example.ui.theme.JagaAnakTheme
import com.example.viewmodel.JagaAnakViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JagaAnakTheme {
                JagaAnakAuthGate()
            }
        }
    }
}

@Composable
private fun JagaAnakAuthGate() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            JagaAnakAppRoot(
                currentUserId = user.uid,
                userEmail = user.email.orEmpty(),
            )
        }
    }
}

@Composable
private fun JagaAnakAppRoot(
    currentUserId: String,
    userEmail: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val vm: JagaAnakViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            addInitializer(JagaAnakViewModel::class) {
                JagaAnakViewModel(
                    currentUserId = currentUserId,
                    repository = JagaAnakRepository(context.applicationContext),
                    sessionStore = SessionStore(context.applicationContext),
                )
            }
        },
    )

    val session by vm.session.collectAsStateWithLifecycle()
    val familiesState by vm.familiesState.collectAsStateWithLifecycle()
    val activeFamily by vm.activeFamily.collectAsStateWithLifecycle()
    val devicesState by vm.devicesState.collectAsStateWithLifecycle()
    val selectedDevice by vm.selectedDevice.collectAsStateWithLifecycle()
    val requestsState by vm.requestsState.collectAsStateWithLifecycle()
    val appRulesState by vm.appRulesState.collectAsStateWithLifecycle()
    val geofencesState by vm.geofencesState.collectAsStateWithLifecycle()
    val alertsState by vm.alertsState.collectAsStateWithLifecycle()
    val usageLogsState by vm.usageLogsState.collectAsStateWithLifecycle()
    val mirrorSessionState by vm.mirrorSessionState.collectAsStateWithLifecycle()
    val tasksState by vm.tasksState.collectAsStateWithLifecycle()
    val locationLogsState by vm.locationLogsState.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        val msg = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    val handleSignOut: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = { vm.clearLocalSessionBeforeSignOut() },
        )
    }

    val fam = activeFamily
    when {
        familiesState is UiState.Loading && fam == null -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                LoadingStateCard("Memuat profil keluarga...")
            }
        }
        familiesState is UiState.Error && fam == null -> {
            val errMsg = (familiesState as UiState.Error).message
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ErrorStateCard(
                        message = errMsg,
                        onRetry = handleSignOut,
                    )
                }
            }
        }
        session.role == DeviceRole.NONE || fam == null -> {
            val existingFamilies = (familiesState as? UiState.Success)?.data ?: emptyList()
            RoleAndSetupScreen(
                existingFamilies = existingFamilies,
                userEmail = userEmail,
                busy = busy,
                onCreateParentFamily = vm::createFamilyAsParent,
                onOpenExistingFamilyAsParent = vm::useExistingFamilyAsParent,
                onPairChildDevice = vm::pairDeviceAsChild,
                onSignOut = handleSignOut,
            )
        }
        session.role == DeviceRole.CHILD -> {
            ChildHomeScreen(
                family = fam,
                device = selectedDevice,
                requestsState = requestsState,
                tasksState = tasksState,
                snackbarHostState = snackbarHostState,
                onSubmitExtraTime = vm::submitExtraTimeRequest,
                onSubmitApkRequest = vm::submitApkApprovalRequest,
                onSubmitTaskDone = vm::submitTaskDone,
                onMarkMessageRead = vm::markParentMessageRead,
                onStopRingDevice = vm::stopRingDevice,
                onTriggerSos = vm::triggerSos,
                onSyncTelemetry = vm::syncChildTelemetry,
                onVerifyPin = vm::verifyParentPin,
                onSwitchRole = vm::switchRoleToSelection,
                onSignOut = handleSignOut,
            )
        }
        else -> {
            ParentScaffold(
                family = fam,
                devicesState = devicesState,
                selectedDevice = selectedDevice,
                requestsState = requestsState,
                appRulesState = appRulesState,
                geofencesState = geofencesState,
                alertsState = alertsState,
                usageLogsState = usageLogsState,
                mirrorSessionState = mirrorSessionState,
                tasksState = tasksState,
                locationLogsState = locationLogsState,
                snackbarHostState = snackbarHostState,
                onSelectDevice = vm::selectDevice,
                onToggleLock = vm::toggleDeviceLock,
                onAddBonusMinutes = vm::addBonusMinutes,
                onUpdateDailyLimit = vm::updateDailyLimit,
                onUpdateSchedule = vm::updateSchedule,
                onUpdateWeekendSchedule = vm::updateWeekendSchedule,
                onUpdateProtections = vm::updateProtectionToggles,
                onUpdateKeywords = vm::updateBlockedKeywords,
                onSendParentMessage = vm::sendParentMessage,
                onTriggerRingDevice = vm::triggerRingDevice,
                onCreateTask = vm::createTask,
                onResolveTask = vm::resolveTask,
                onDeleteTask = vm::deleteTask,
                onResolveRequest = vm::resolveRequest,
                onSaveAppRule = vm::saveAppRule,
                onDeleteAppRule = vm::deleteAppRule,
                onAddGeofence = vm::addGeofence,
                onToggleGeofence = vm::toggleGeofence,
                onDeleteGeofence = vm::deleteGeofence,
                onAcknowledgeAlert = vm::acknowledgeAlert,
                onClearSos = vm::clearSos,
                onMirrorViewerChanged = vm::setMirrorViewerActive,
                onRegenerateCode = vm::regeneratePairingCode,
                onUpdatePin = vm::updateParentPin,
                onVerifyPin = vm::verifyParentPin,
                onSwitchRole = vm::switchRoleToSelection,
                onSignOut = handleSignOut,
            )
        }
    }
}
