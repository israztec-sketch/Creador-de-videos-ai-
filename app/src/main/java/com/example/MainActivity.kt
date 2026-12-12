package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.VoiceSynthesisEngine
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.AiStudioEngine
import com.example.data.LocalMediaStore
import com.example.data.ProjectRepository
import com.example.ui.AuthScreen
import com.example.ui.LiveDirectorScreen
import com.example.ui.ProjectPlayerScreen
import com.example.ui.ProjectsLibraryScreen
import com.example.ui.StudioCreateScreen
import com.example.ui.theme.CineGuionTheme
import com.example.ui.theme.CinemaViolet
import com.example.ui.theme.CinemaVoid
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.TimelineGold
import com.example.ui.theme.VoiceCyan
import com.example.video.VideoExportEngine
import com.example.viewmodel.LiveDirectorViewModel
import com.example.viewmodel.ProjectsUiState
import com.example.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            CineGuionTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CineGuionRoot()
                }
            }
        }
    }
}

private enum class StudioTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    STUDIO(R.string.nav_studio, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "tab_studio"),
    DIRECTOR(R.string.nav_director, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "tab_director"),
    PROJECTS(R.string.nav_projects, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "tab_projects")
}

@Composable
private fun CineGuionRoot() {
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
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedStudioShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedStudioShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val studioViewModel: StudioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val mediaStore = LocalMediaStore(app)
                StudioViewModel(
                    repository = ProjectRepository(db),
                    mediaStore = mediaStore,
                    aiEngine = AiStudioEngine(),
                    voiceEngine = VoiceSynthesisEngine(app),
                    exportEngine = VideoExportEngine(app, mediaStore),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val liveDirectorViewModel: LiveDirectorViewModel = viewModel(
        key = "live_$currentUserId",
        factory = viewModelFactory {
            initializer { LiveDirectorViewModel() }
        }
    )

    var selectedTab by remember { mutableStateOf(StudioTab.STUDIO) }
    val activeProjectId by studioViewModel.activeProjectId.collectAsStateWithLifecycle()
    val projectsState by studioViewModel.projectsState.collectAsStateWithLifecycle()

    val activeProject = remember(activeProjectId, projectsState) {
        val id = activeProjectId ?: return@remember null
        (projectsState as? ProjectsUiState.Success)?.projects?.firstOrNull { it.id == id }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        if (activeProject != null) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                ProjectPlayerScreen(
                    project = activeProject,
                    viewModel = studioViewModel,
                    onBack = { studioViewModel.selectProject(null) },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        } else if (useRail) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Row {
                        NavigationRail(
                            containerColor = CinemaVoid
                        ) {
                            StudioTab.entries.forEach { tab ->
                                val isSelected = selectedTab == tab
                                val tabAccent = when (tab) {
                                    StudioTab.STUDIO -> StudioCrimson
                                    StudioTab.DIRECTOR -> VoiceCyan
                                    StudioTab.PROJECTS -> TimelineGold
                                }
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = tabAccent,
                                        selectedTextColor = tabAccent,
                                        indicatorColor = tabAccent.copy(alpha = 0.18f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            StudioCrimson.copy(alpha = 0.35f),
                                            VoiceCyan.copy(alpha = 0.35f),
                                            CinemaViolet.copy(alpha = 0.25f)
                                        )
                                    )
                                )
                        )
                    }

                    StudioTabContent(
                        selectedTab = selectedTab,
                        studioViewModel = studioViewModel,
                        liveDirectorViewModel = liveDirectorViewModel,
                        userDisplayName = userDisplayName,
                        userEmail = userEmail,
                        onSwitchTab = { selectedTab = it },
                        onSignOut = {
                            liveDirectorViewModel.stopLiveSession()
                            studioViewModel.stopAudioPlayback()
                            signOutUser(credentialManager, scope)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            StudioCrimson.copy(alpha = 0.55f),
                                            VoiceCyan.copy(alpha = 0.55f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        NavigationBar(
                            containerColor = CinemaVoid,
                            tonalElevation = 0.dp
                        ) {
                            StudioTab.entries.forEach { tab ->
                                val isSelected = selectedTab == tab
                                val tabAccent = when (tab) {
                                    StudioTab.STUDIO -> StudioCrimson
                                    StudioTab.DIRECTOR -> VoiceCyan
                                    StudioTab.PROJECTS -> TimelineGold
                                }
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = tabAccent,
                                        selectedTextColor = tabAccent,
                                        indicatorColor = tabAccent.copy(alpha = 0.18f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                StudioTabContent(
                    selectedTab = selectedTab,
                    studioViewModel = studioViewModel,
                    liveDirectorViewModel = liveDirectorViewModel,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail,
                    onSwitchTab = { selectedTab = it },
                    onSignOut = {
                        liveDirectorViewModel.stopLiveSession()
                        studioViewModel.stopAudioPlayback()
                        signOutUser(credentialManager, scope)
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun StudioTabContent(
    selectedTab: StudioTab,
    studioViewModel: StudioViewModel,
    liveDirectorViewModel: LiveDirectorViewModel,
    userDisplayName: String,
    userEmail: String,
    onSwitchTab: (StudioTab) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (selectedTab) {
        StudioTab.STUDIO -> StudioCreateScreen(
            viewModel = studioViewModel,
            onOpenProject = { projectId -> studioViewModel.selectProject(projectId) },
            onOpenLiveDirector = { onSwitchTab(StudioTab.DIRECTOR) },
            modifier = modifier
        )
        StudioTab.DIRECTOR -> LiveDirectorScreen(
            viewModel = liveDirectorViewModel,
            onApplyToStudio = { script, speed, emotion ->
                if (script.isNotBlank()) {
                    studioViewModel.updateScript(script)
                }
                studioViewModel.updateVoiceSpeed(speed)
                studioViewModel.updateVoiceEmotion(emotion)
                onSwitchTab(StudioTab.STUDIO)
            },
            modifier = modifier
        )
        StudioTab.PROJECTS -> ProjectsLibraryScreen(
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            viewModel = studioViewModel,
            onOpenProject = { projectId -> studioViewModel.selectProject(projectId) },
            onCreateNew = { onSwitchTab(StudioTab.STUDIO) },
            onSignOut = onSignOut,
            modifier = modifier
        )
    }
}
