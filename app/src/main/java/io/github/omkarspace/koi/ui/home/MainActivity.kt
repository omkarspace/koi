package io.github.omkarspace.koi.ui.home

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import io.github.omkarspace.koi.KoiApplication
import io.github.omkarspace.koi.core.util.AndroidIntentHelper
import io.github.omkarspace.koi.core.util.FormatUtils
import io.github.omkarspace.koi.core.util.StowHaptics
import io.github.omkarspace.koi.data.engine.QueueTaskStatus
import io.github.omkarspace.koi.ui.components.DisclaimerBottomSheet
import io.github.omkarspace.koi.ui.components.DockedAudioMiniPlayer
import io.github.omkarspace.koi.ui.components.KoiMotion
import io.github.omkarspace.koi.ui.components.StowActionButton
import io.github.omkarspace.koi.ui.components.StowDarkBlock
import io.github.omkarspace.koi.ui.components.StowFloatingSnackbarHost
import io.github.omkarspace.koi.ui.components.koiEdgeSwipeBack
import io.github.omkarspace.koi.ui.components.koiPressable
import io.github.omkarspace.koi.ui.components.koiReducedSpec
import io.github.omkarspace.koi.ui.components.rememberKoiReducedMotion
import io.github.omkarspace.koi.ui.library.LibraryScreen
import io.github.omkarspace.koi.ui.library.LibraryViewModel
import io.github.omkarspace.koi.ui.queue.QueueScreen
import io.github.omkarspace.koi.ui.settings.SettingsScreen
import io.github.omkarspace.koi.ui.settings.SettingsViewModel
import io.github.omkarspace.koi.ui.theme.StowTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class MainActivity : FragmentActivity() {

    companion object {
        const val EXTRA_QUICK_PASTE = "extra_quick_paste"
        private const val STATE_LAST_AUTO_PASTED = "state_last_auto_pasted"
        private const val STATE_PENDING_QUICK_PASTE = "state_pending_quick_paste"
    }

    private var lastAutoPastedClip: String? = null
    private var pendingQuickPaste: Boolean = false
    private val clipboardSuggestionFlow = MutableStateFlow<String?>(null)
    private val vaultUnlockedFlow = MutableStateFlow(false)
    private val vaultMessageFlow = MutableStateFlow<String?>(null)
    private val quickPasteSwitchEvent = MutableStateFlow(0)

    private val homeViewModel: HomeViewModel by viewModels {
        val app = application as KoiApplication
        HomeViewModel.provideFactory(app.container)
    }

    private val libraryViewModel: LibraryViewModel by viewModels {
        val app = application as KoiApplication
        LibraryViewModel.provideFactory(app.container)
    }

    private val settingsViewModel: SettingsViewModel by viewModels {
        val app = application as KoiApplication
        SettingsViewModel.provideFactory(app.container)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lastAutoPastedClip = savedInstanceState?.getString(STATE_LAST_AUTO_PASTED)
        pendingQuickPaste = savedInstanceState?.getBoolean(STATE_PENDING_QUICK_PASTE, false)
            ?: (intent?.getBooleanExtra(EXTRA_QUICK_PASTE, false) == true)

        val audioController = (application as KoiApplication).container.audioPlayerController

        setContent {
            val settingsState by settingsViewModel.uiState.collectAsState()
            val clipboardSuggestion by clipboardSuggestionFlow.collectAsState()
            val audioState by audioController.state.collectAsState()
            val rootView = LocalView.current

            val queueSummary by remember {
                homeViewModel.queueTasks
                    .map { list ->
                        val active = list.filter {
                            it.status == QueueTaskStatus.DOWNLOADING || it.status == QueueTaskStatus.QUEUED
                        }
                        val avgPct = if (active.isEmpty()) 0f else {
                            (active.sumOf { it.percent }.toFloat() / (active.size * 100f)).coerceIn(0f, 1f)
                        }
                        val completedCount = list.count { it.status == QueueTaskStatus.COMPLETED }
                        Triple(active.size, avgPct, completedCount)
                    }
                    .distinctUntilChanged()
            }.collectAsState(initial = Triple(0, 0f, 0))

            val completedCount = queueSummary.third

            var prevCompleted by remember { mutableIntStateOf(-1) }
            LaunchedEffect(completedCount) {
                if (prevCompleted >= 0 && completedCount > prevCompleted) {
                    StowHaptics.successPulse(rootView)
                }
                prevCompleted = completedCount
            }

            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (settingsState.themeMode) {
                "LIGHT" -> false
                "DARK" -> true
                else -> systemDark
            }

            LaunchedEffect(settingsState.vaultLockEnabled) {
                if (settingsState.vaultLockEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { }

            LaunchedEffect(settingsState.isLoaded, settingsState.fairUseAccepted) {
                if (settingsState.isLoaded && settingsState.fairUseAccepted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            StowTheme(
                darkTheme = darkTheme,
                amoledDark = settingsState.amoledDark,
                dynamicColor = settingsState.dynamicColor
            ) {
                // Zero-Tab Pure Spatial Navigation:
                // 0 = Living Zen Pond (Home), 1 = Active Queue, 2 = MUBI Poster Archive
                var selectedScreen by rememberSaveable { mutableIntStateOf(0) }
                var showSettings by rememberSaveable { mutableStateOf(false) }
                val vaultUnlocked by vaultUnlockedFlow.collectAsState()
                val vaultMessage by vaultMessageFlow.collectAsState()
                val quickPasteSeq by quickPasteSwitchEvent.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                val isVaultLocked = settingsState.vaultLockEnabled && !vaultUnlocked
                val hasMiniPlayer = audioState.activeItem != null
                val floatingAudioPad = if (hasMiniPlayer) 88.dp else 18.dp
                val reducedMotion = rememberKoiReducedMotion()
                val fluidFloatSpec = koiReducedSpec(reducedMotion, KoiMotion.FluidFloatSpring)
                val spatialOffsetSpec = koiReducedSpec(reducedMotion, KoiMotion.SpatialIntOffsetSpring)
                val spatialSizeSpec = koiReducedSpec(reducedMotion, KoiMotion.SpatialIntSizeSpring)

                LaunchedEffect(vaultMessage) {
                    vaultMessage?.let { msg ->
                        snackbarHostState.showSnackbar(msg)
                        vaultMessageFlow.value = null
                    }
                }

                LaunchedEffect(quickPasteSeq) {
                    if (quickPasteSeq > 0) {
                        showSettings = false
                        selectedScreen = 0
                    }
                }

                LaunchedEffect(settingsState.isLoaded, settingsState.fairUseAccepted, settingsState.clipboardAutoDetect) {
                    if (settingsState.isLoaded && settingsState.fairUseAccepted && hasWindowFocus()) {
                        inspectClipboard(forceFromTile = pendingQuickPaste)
                        pendingQuickPaste = false
                    }
                }

                BackHandler(enabled = showSettings) {
                    showSettings = false
                }
                BackHandler(enabled = !showSettings && selectedScreen != 0) {
                    selectedScreen = 0
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    AnimatedContent(
                        targetState = selectedScreen,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(fluidFloatSpec) togetherWith fadeOut(fluidFloatSpec)
                            } else if (targetState == 2 && initialState == 0) {
                                (slideInVertically(spatialOffsetSpec) { it / 7 } +
                                    fadeIn(fluidFloatSpec) +
                                    scaleIn(fluidFloatSpec, initialScale = 0.97f)) togetherWith
                                    (fadeOut(fluidFloatSpec) + scaleOut(fluidFloatSpec, targetScale = 0.98f))
                            } else if (targetState == 0 && initialState == 2) {
                                (fadeIn(fluidFloatSpec) + scaleIn(fluidFloatSpec, initialScale = 0.98f)) togetherWith
                                    (slideOutVertically(spatialOffsetSpec) { it / 7 } + fadeOut(fluidFloatSpec))
                            } else {
                                (fadeIn(fluidFloatSpec) + scaleIn(fluidFloatSpec, initialScale = 0.985f)) togetherWith
                                    fadeOut(fluidFloatSpec)
                            }
                        },
                        label = "koi_spatial_transition",
                        modifier = Modifier.fillMaxSize()
                    ) { screen ->
                        when (screen) {
                            0 -> HomeScreen(
                                viewModel = homeViewModel,
                                libraryViewModel = libraryViewModel,
                                snackbarHostState = snackbarHostState,
                                clipboardSuggestion = clipboardSuggestion,
                                onUseClipboardSuggestion = { url ->
                                    clipboardSuggestionFlow.value = null
                                    lastAutoPastedClip = url
                                    homeViewModel.onPaste(url)
                                },
                                onDismissClipboardSuggestion = {
                                    lastAutoPastedClip = clipboardSuggestion
                                    clipboardSuggestionFlow.value = null
                                },
                                onOpenQueue = { selectedScreen = 1 },
                                onOpenLibrary = { selectedScreen = 2 },
                                onOpenSettings = { showSettings = true },
                                onUpdateYtDlp = {
                                    showSettings = true
                                    settingsViewModel.updateYtDlpEngine()
                                },
                                onPlayAudio = { item -> audioController.playItem(item) },
                                audioTimeLabel = if (audioState.activeItem != null) {
                                    FormatUtils.formatTimeMs(audioState.positionMs)
                                } else null,
                                hasMiniPlayer = hasMiniPlayer,
                                bottomBarPadding = floatingAudioPad,
                                isVaultLocked = isVaultLocked,
                                isObscured = showSettings
                            )
                            1 -> Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .koiEdgeSwipeBack(onBack = { selectedScreen = 0 })
                                    .statusBarsPadding()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 44.dp)
                                            .clip(CircleShape)
                                            .koiPressable {
                                                StowHaptics.tick(rootView)
                                                selectedScreen = 0
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "← POND",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 44.dp)
                                            .clip(CircleShape)
                                            .koiPressable {
                                                StowHaptics.tick(rootView)
                                                selectedScreen = 2
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "ARCHIVE →",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                QueueScreen(
                                    homeViewModel = homeViewModel,
                                    onOpenSettings = { showSettings = true },
                                    bottomBarPadding = floatingAudioPad + 16.dp
                                )
                            }
                            2 -> {
                                if (isVaultLocked) {
                                    VaultLockedView(
                                        onBackToPond = { selectedScreen = 0 },
                                        onUnlockClick = {
                                            authenticateVault { vaultUnlockedFlow.value = true }
                                        }
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .statusBarsPadding()
                                    ) {
                                        LibraryScreen(
                                            viewModel = libraryViewModel,
                                            snackbarHostState = snackbarHostState,
                                            onRedownloadUrl = { sourceUrl ->
                                                selectedScreen = 0
                                                homeViewModel.redownloadSourceUrl(sourceUrl)
                                            },
                                            onBackToPond = { selectedScreen = 0 },
                                            onOpenSettings = { showSettings = true },
                                            onPlayAudio = { item -> audioController.playItem(item) },
                                            bottomBarPadding = floatingAudioPad + 16.dp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating Spinning-Disc Audio Tape Puck (only visible when podcast/audio is playing!)
                    AnimatedVisibility(
                        visible = hasMiniPlayer && !showSettings,
                        enter = slideInVertically(spatialOffsetSpec) { it / 2 } +
                            fadeIn(fluidFloatSpec) +
                            expandVertically(spatialSizeSpec),
                        exit = slideOutVertically(spatialOffsetSpec) { it / 2 } +
                            fadeOut(fluidFloatSpec) +
                            shrinkVertically(spatialSizeSpec),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        DockedAudioMiniPlayer(
                            state = audioState,
                            onTogglePlayPause = { audioController.togglePlayPause() },
                            onCycleSpeed = { audioController.cycleSpeed() },
                            onSeekBack15s = { audioController.seekBy(-15_000L) },
                            onSeekForward15s = { audioController.seekBy(15_000L) },
                            onCycleSleepTimer = { audioController.cycleSleepTimer() },
                            onDismiss = { audioController.stopAndDismiss() }
                        )
                    }

                    // Clean Slide-In Settings Overlay (with 1:1 edge-swipe-right back to Pond)
                    AnimatedVisibility(
                        visible = showSettings,
                        enter = if (reducedMotion) fadeIn(fluidFloatSpec) else (
                            slideInVertically(spatialOffsetSpec) { it / 6 } +
                                fadeIn(fluidFloatSpec) +
                                scaleIn(fluidFloatSpec, initialScale = 0.98f)
                            ),
                        exit = if (reducedMotion) fadeOut(fluidFloatSpec) else (
                            slideOutVertically(spatialOffsetSpec) { it / 6 } +
                                fadeOut(fluidFloatSpec)
                            )
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .koiEdgeSwipeBack(onBack = { showSettings = false }),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            SettingsScreen(
                                viewModel = settingsViewModel,
                                libraryViewModel = libraryViewModel,
                                snackbarHostState = snackbarHostState,
                                isVaultLocked = isVaultLocked,
                                onUnlockVault = { onUnlocked ->
                                    authenticateVault {
                                        vaultUnlockedFlow.value = true
                                        onUnlocked()
                                    }
                                },
                                onBack = { showSettings = false }
                            )
                        }
                    }

                    // Top-aligned global Snackbar host
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 8.dp)
                    ) {
                        StowFloatingSnackbarHost(hostState = snackbarHostState)
                    }

                    if (settingsState.isLoaded && !settingsState.fairUseAccepted) {
                        DisclaimerBottomSheet(
                            onAccept = {
                                settingsViewModel.setFairUseAccepted(true)
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        lastAutoPastedClip?.let { outState.putString(STATE_LAST_AUTO_PASTED, it) }
        outState.putBoolean(STATE_PENDING_QUICK_PASTE, pendingQuickPaste)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_QUICK_PASTE, false)) {
            pendingQuickPaste = true
            quickPasteSwitchEvent.value += 1
        }
    }

    override fun onStop() {
        super.onStop()
        vaultUnlockedFlow.value = false
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            inspectClipboard(forceFromTile = pendingQuickPaste)
            pendingQuickPaste = false
        }
    }

    private fun authenticateVault(onSuccess: () -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val biometricManager = BiometricManager.from(this)
        when (biometricManager.canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> { /* proceed to prompt */ }
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                onSuccess()
                return
            }
            else -> {
                vaultMessageFlow.value = "Biometric authentication is unavailable right now"
                return
            }
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        vaultMessageFlow.value = errString.toString().ifBlank { "Authentication failed" }
                    }
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Koi Archive")
            .setSubtitle("Verify your identity to access saved media")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(promptInfo)
    }

    private fun inspectClipboard(forceFromTile: Boolean) {
        val settings = settingsViewModel.uiState.value
        if (!settings.isLoaded || !settings.fairUseAccepted) {
            return
        }
        if (!forceFromTile && !settings.clipboardAutoDetect) {
            return
        }
        val raw = AndroidIntentHelper.readClipboardText(this)
        if (raw.isBlank()) return
        val url = FormatUtils.extractUrls(raw).firstOrNull() ?: return

        val isKnownMediaLink = FormatUtils.isKnownMediaDomain(url)
        if (forceFromTile) {
            lastAutoPastedClip = url
            clipboardSuggestionFlow.value = null
            quickPasteSwitchEvent.value += 1
            homeViewModel.onPaste(url)
        } else if (isKnownMediaLink && url != lastAutoPastedClip) {
            clipboardSuggestionFlow.value = url
            if (!settings.incognitoMode) {
                homeViewModel.prefetchUrl(url)
            }
        }
    }
}

@Composable
private fun VaultLockedView(
    onBackToPond: () -> Unit,
    onUnlockClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .defaultMinSize(minHeight = 44.dp)
                .clip(CircleShape)
                .koiPressable(onClick = onBackToPond)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "↓ POND",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        StowDarkBlock(modifier = Modifier.align(Alignment.Center)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(15.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Archive locked",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Authenticate with biometrics or device PIN to view your saved media.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                StowActionButton(
                    text = "Unlock Archive",
                    onClick = onUnlockClick,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
