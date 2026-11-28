package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.ai.GeminiIntentClassifier
import com.example.data.firestore.OpenJarvisRepository
import com.example.data.model.CommandLog
import com.example.data.model.IntentClassificationResult
import com.example.data.prefs.ApiKeyStore
import com.example.device.MobileControlExecutor
import com.example.security.configureAppCheck
import com.example.service.JarvisAlwaysOnService
import com.example.service.JarvisRuntimeCoordinator
import com.example.ui.AssistantPrefsStore
import com.example.ui.OpenJarvisViewModel
import com.example.ui.activity.ActivityScreen
import com.example.ui.assistant.AssistantScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.components.JarvisAvatarImage
import com.example.ui.home.HomeScreen
import com.example.ui.modules.ModulesScreen
import com.example.ui.settings.ConnectionsScreen
import com.example.ui.settings.PhoneControlScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldSoft
import com.example.ui.theme.CardPlum
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.OpenJarvisTheme
import com.example.ui.theme.VioletBorder
import com.example.voice.VoicePipelineManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_CHAT = "chat"
const val ROUTE_HISTORY = "history"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_CONNECTIONS = "connections"
const val ROUTE_MODULES = "modules"
const val ROUTE_PHONE_CONTROL = "phone_control"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val BottomDestinations = listOf(
    NavDestination(
        route = ROUTE_HOME,
        labelRes = R.string.tab_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    NavDestination(
        route = ROUTE_CHAT,
        labelRes = R.string.tab_chat,
        selectedIcon = Icons.Filled.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline,
        testTag = "nav_chat"
    ),
    NavDestination(
        route = ROUTE_HISTORY,
        labelRes = R.string.tab_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    NavDestination(
        route = ROUTE_SETTINGS,
        labelRes = R.string.tab_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            OpenJarvisTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = auth.currentUser
    )
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            OpenJarvisAuthenticatedShell(
                currentUserId = user.uid,
                userEmail = user.email,
                userName = user.displayName
            )
        }
    }
}

@Composable
private fun OpenJarvisAuthenticatedShell(
    currentUserId: String,
    userEmail: String?,
    userName: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: OpenJarvisViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                OpenJarvisViewModel(
                    repository = OpenJarvisRepository(db),
                    classifier = GeminiIntentClassifier(),
                    prefsStore = AssistantPrefsStore(app),
                    apiKeyStore = ApiKeyStore(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val modulesState by viewModel.modulesState.collectAsStateWithLifecycle()
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val classificationState by viewModel.classificationState.collectAsStateWithLifecycle()
    val connectionTestState by viewModel.connectionTestState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val localApiKeys by viewModel.localApiKeys.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val handleImmediateControl: (IntentClassificationResult) -> Unit = { result ->
        val deviceCmd = result.slots[CommandLog.SLOT_DEVICE_COMMAND]
        if (MobileControlExecutor.isImmediateHardwareCommand(deviceCmd)) {
            val feedback = MobileControlExecutor.executeImmediateHardware(context, deviceCmd)
            if (!feedback.isNullOrBlank()) {
                scope.launch { snackbarHostState.showSnackbar(feedback) }
            }
        }
    }

    val voicePipeline = remember(currentUserId) {
        lateinit var manager: VoicePipelineManager
        manager = VoicePipelineManager(context) { finalTranscript ->
            viewModel.submitCommand(
                rawTranscript = finalTranscript,
                inputSource = "VOICE",
                onSpeakReply = { reply -> manager.speak(reply) },
                onClassificationSuccess = handleImmediateControl
            )
        }
        manager
    }

    LaunchedEffect(preferences.speechRate) {
        voicePipeline.setSpeechRate(preferences.speechRate)
    }

    LaunchedEffect(localApiKeys.elevenLabsApiKey, localApiKeys.elevenLabsVoiceId) {
        voicePipeline.configureElevenLabs(
            apiKey = localApiKeys.elevenLabsApiKey,
            voiceId = localApiKeys.elevenLabsVoiceId
        )
    }

    DisposableEffect(currentUserId) {
        onDispose {
            voicePipeline.release()
        }
    }

    val voiceState by voicePipeline.state.collectAsStateWithLifecycle()
    val isAlwaysOnRunning by JarvisRuntimeCoordinator.isAlwaysOnRunning.collectAsStateWithLifecycle()

    LaunchedEffect(isAlwaysOnRunning) {
        if (!isAlwaysOnRunning) {
            viewModel.refreshPreferences()
        }
    }

    LaunchedEffect(voiceState.isListening) {
        JarvisRuntimeCoordinator.setForegroundMicActive(voiceState.isListening)
    }

    LaunchedEffect(preferences.alwaysOnEnabled) {
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (preferences.alwaysOnEnabled && micGranted) {
            if (!JarvisRuntimeCoordinator.isAlwaysOnRunning.value) {
                JarvisAlwaysOnService.start(context)
            }
        } else {
            JarvisAlwaysOnService.stop(context)
        }
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val centerOrbMicLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voicePipeline.startListening()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.mic_permission_needed))
            }
        }
    }

    val handleCenterAvatarClick: () -> Unit = {
        voicePipeline.clearVoiceError()
        if (voiceState.isListening) {
            voicePipeline.stopListening()
        } else {
            if (currentRoute != ROUTE_HOME && currentRoute != ROUTE_CHAT) {
                navigateToTab(ROUTE_HOME)
            }
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                voicePipeline.startListening()
            } else {
                centerOrbMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    OpenJarvisTheme(themeMode = preferences.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail) {
                        FloatingPillBottomBar(
                            currentRoute = currentRoute,
                            isListening = voiceState.isListening,
                            customAvatarPath = preferences.customAvatarPath,
                            characterId = preferences.characterId,
                            onSelectTab = navigateToTab,
                            onCenterOrbClick = handleCenterAvatarClick
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = CardPlum
                        ) {
                            BottomDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route ||
                                    (dest.route == ROUTE_SETTINGS && currentRoute in setOf(
                                        ROUTE_CONNECTIONS,
                                        ROUTE_MODULES,
                                        ROUTE_PHONE_CONTROL
                                    ))
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(ROUTE_HOME) {
                            HomeScreen(
                                modulesState = modulesState,
                                classificationState = classificationState,
                                voiceState = voiceState,
                                preferences = preferences,
                                onStartListening = { voicePipeline.startListening() },
                                onStopListening = { voicePipeline.stopListening() },
                                onClearVoiceError = { voicePipeline.clearVoiceError() },
                                onSubmitPrompt = { prompt ->
                                    viewModel.submitCommand(
                                        rawTranscript = prompt,
                                        inputSource = "TEXT",
                                        onSpeakReply = { reply -> voicePipeline.speak(reply) },
                                        onClassificationSuccess = handleImmediateControl
                                    )
                                    navigateToTab(ROUTE_CHAT)
                                },
                                onOpenChat = { navigateToTab(ROUTE_CHAT) },
                                onOpenModules = { navController.navigate(ROUTE_MODULES) },
                                onOpenPhoneControl = { navController.navigate(ROUTE_PHONE_CONTROL) },
                                onSelectCharacter = { viewModel.setCharacterId(it) }
                            )
                        }

                        composable(ROUTE_CHAT) {
                            AssistantScreen(
                                modulesState = modulesState,
                                logsState = logsState,
                                classificationState = classificationState,
                                voiceState = voiceState,
                                preferences = preferences,
                                onStartListening = { voicePipeline.startListening() },
                                onStopListening = { voicePipeline.stopListening() },
                                onSubmitTextCommand = { command ->
                                    viewModel.submitCommand(
                                        rawTranscript = command,
                                        inputSource = "TEXT",
                                        onSpeakReply = { reply -> voicePipeline.speak(reply) },
                                        onClassificationSuccess = handleImmediateControl
                                    )
                                },
                                onToggleAutoSpeak = { viewModel.setAutoSpeak(it) },
                                onSpeakText = { voicePipeline.speak(it) },
                                onStopSpeaking = { voicePipeline.stopSpeaking() },
                                onClearVoiceError = { voicePipeline.clearVoiceError() },
                                onOpenModules = { navController.navigate(ROUTE_MODULES) },
                                onShowFeedback = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(ROUTE_HISTORY) {
                            ActivityScreen(
                                logsState = logsState,
                                onDeleteLog = { viewModel.deleteCommandLog(it) },
                                onClearLogs = { viewModel.clearCommandLogs() }
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                modulesState = modulesState,
                                logsState = logsState,
                                preferences = preferences,
                                localApiKeys = localApiKeys,
                                userEmail = userEmail,
                                userName = userName,
                                onOpenConnections = { navController.navigate(ROUTE_CONNECTIONS) },
                                onOpenHistory = { navigateToTab(ROUTE_HISTORY) },
                                onOpenPhoneControl = { navController.navigate(ROUTE_PHONE_CONTROL) },
                                onToggleAutoSpeak = { viewModel.setAutoSpeak(it) },
                                onToggleAlwaysOn = { enabled ->
                                    viewModel.setAlwaysOnEnabled(enabled)
                                    if (enabled) {
                                        JarvisAlwaysOnService.start(context)
                                    } else {
                                        JarvisAlwaysOnService.stop(context)
                                    }
                                },
                                onToggleWakePhrase = { viewModel.setWakePhraseRequired(it) },
                                onWakePhraseChange = { viewModel.setWakePhrase(it) },
                                onSpeechRateChange = { viewModel.setSpeechRate(it) },
                                onElevenLabsVoiceChange = { viewModel.saveElevenLabsVoice(it) },
                                onOrbStyleChange = { viewModel.setOrbStyle(it) },
                                onThemeModeChange = { viewModel.setThemeMode(it) },
                                onAvatarPathChange = { viewModel.setCustomAvatarPath(it) },
                                onCharacterChange = { viewModel.setCharacterId(it) },
                                onSignOut = {
                                    voicePipeline.stopListening()
                                    voicePipeline.stopSpeaking()
                                    viewModel.setAlwaysOnEnabled(false)
                                    JarvisAlwaysOnService.stop(context)
                                    signOut(credentialManager, scope)
                                },
                                onShowFeedback = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(ROUTE_CONNECTIONS) {
                            ConnectionsScreen(
                                localApiKeys = localApiKeys,
                                onBack = { navController.popBackStack() },
                                onSaveGeminiKey = { viewModel.saveGeminiKey(it) },
                                onSaveGroqKeys = { viewModel.saveGroqKeys(it) },
                                onSaveElevenLabsKey = { viewModel.saveElevenLabsKey(it) }
                            )
                        }

                        composable(ROUTE_MODULES) {
                            ModulesScreen(
                                modulesState = modulesState,
                                onToggleModule = { id, enabled ->
                                    viewModel.toggleModuleEnabled(id, enabled)
                                },
                                onCreateModule = { draft, onDone ->
                                    viewModel.createModule(draft, onDone)
                                },
                                onUpdateModule = { id, draft, onDone ->
                                    viewModel.updateModule(id, draft, onDone)
                                },
                                onDeleteModule = { id, onDone ->
                                    viewModel.deleteModule(id, onDone)
                                },
                                onRestoreStarterModules = {
                                    viewModel.restoreStarterModules()
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(ROUTE_PHONE_CONTROL) {
                            PhoneControlScreen(
                                preferences = preferences,
                                onToggleAlwaysOn = { enabled ->
                                    viewModel.setAlwaysOnEnabled(enabled)
                                    if (enabled) {
                                        JarvisAlwaysOnService.start(context)
                                    } else {
                                        JarvisAlwaysOnService.stop(context)
                                    }
                                },
                                onToggleAutoReply = { viewModel.setAutoReplyMessages(it) },
                                onSendManualSmartReply = { item ->
                                    viewModel.sendSmartReplyToIncoming(context, item)
                                },
                                onBack = { navController.popBackStack() },
                                onShowFeedback = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingPillBottomBar(
    currentRoute: String,
    isListening: Boolean,
    customAvatarPath: String?,
    characterId: String,
    onSelectTab: (String) -> Unit,
    onCenterOrbClick: () -> Unit
) {
    val settingsSubRoutes = setOf(ROUTE_CONNECTIONS, ROUTE_MODULES, ROUTE_PHONE_CONTROL)
    val leftItems = BottomDestinations.take(2)
    val rightItems = BottomDestinations.drop(2)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Floating Rounded Pill Bar
        Surface(
            color = CardPlum,
            shape = RoundedCornerShape(36.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .height(68.dp)
                .border(1.dp, VioletBorder, RoundedCornerShape(36.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                leftItems.forEach { dest ->
                    val selected = currentRoute == dest.route
                    FloatingNavTabItem(
                        destination = dest,
                        selected = selected,
                        onClick = { onSelectTab(dest.route) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Spacer reserved for elevated center circular avatar orb
                Spacer(modifier = Modifier.width(74.dp))

                rightItems.forEach { dest ->
                    val selected = currentRoute == dest.route ||
                        (dest.route == ROUTE_SETTINGS && currentRoute in settingsSubRoutes)
                    FloatingNavTabItem(
                        destination = dest,
                        selected = selected,
                        onClick = { onSelectTab(dest.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Elevated Center Circular Avatar/Orb Voice Button
        val ringBrush = if (isListening) {
            Brush.linearGradient(listOf(NeonMagenta, ElectricViolet, AmberGold))
        } else {
            Brush.linearGradient(listOf(AmberGoldSoft, AmberGold))
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(66.dp)
                .shadow(elevation = 12.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(CardPlum)
                .border(
                    width = if (isListening) 2.5.dp else 1.5.dp,
                    brush = ringBrush,
                    shape = CircleShape
                )
                .minimumInteractiveComponentSize()
                .clickable(onClick = onCenterOrbClick)
                .testTag("nav_center_orb"),
            contentAlignment = Alignment.Center
        ) {
            JarvisAvatarImage(
                customAvatarPath = customAvatarPath,
                characterId = characterId,
                contentDescription = if (isListening) "Stop voice input" else "Activate assistant voice",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun FloatingNavTabItem(
    destination: NavDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = stringResource(destination.labelRes)
    val tint = if (selected) AmberGold else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(destination.testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(width = 18.dp, height = 3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) AmberGold else Color.Transparent)
        )
    }
}
