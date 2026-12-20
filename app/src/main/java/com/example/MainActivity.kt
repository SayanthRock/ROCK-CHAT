package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.LocalPreferences
import com.example.core.NetworkConnectivityObserver
import com.example.core.PreferencesStore
import com.example.core.attemptAutoSignIn
import com.example.core.signOutFromRockChat
import com.example.data.model.OnlineState
import com.example.data.model.UiState
import com.example.data.repository.ChatRepository
import com.example.data.repository.UserRepository
import com.example.ui.components.RockChatLogo
import com.example.ui.screens.AdaptiveChatShell
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.RockChatTheme
import com.example.ui.viewmodel.ChatWorkspaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RockChatAppRoot()
        }
    }
}

@Composable
private fun RockChatAppRoot() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val preferencesStore = remember(appContext) { PreferencesStore(appContext) }
    val localPrefs by preferencesStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = LocalPreferences())

    RockChatTheme(themeMode = localPrefs.themeMode) {
        var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
        var checkingAutoAuth by remember { mutableStateOf(currentUser == null) }
        val scope = rememberCoroutineScope()
        val credentialManager = remember(context) { CredentialManager.create(context) }

        DisposableEffect(Unit) {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }

        LaunchedEffect(Unit) {
            if (currentUser == null) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                        checkingAutoAuth = false
                    },
                    onUnauthenticated = {
                        checkingAutoAuth = false
                    },
                    scope = scope
                )
            } else {
                checkingAutoAuth = false
            }
        }

        when {
            checkingAutoAuth -> {
                SplashLoadingScreen()
            }
            currentUser == null -> {
                WelcomeAuthScreen(
                    onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                    }
                )
            }
            else -> {
                val user = currentUser!!
                val uid = user.uid
                key(uid) {
                    val db = remember(appContext) {
                        FirebaseFirestore.getInstance(
                            appContext.getString(R.string.firestore_database_id)
                        )
                    }
                    val userRepository = remember(db) { UserRepository(db) }
                    val chatRepository = remember(db) { ChatRepository(db) }
                    val connectivityObserver = remember(appContext) { NetworkConnectivityObserver(appContext) }

                    LaunchedEffect(uid) {
                        userRepository.ensureAccountInitialized(
                            email = user.email,
                            defaultTheme = localPrefs.themeMode
                        )
                    }

                    val workspaceViewModel: ChatWorkspaceViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                ChatWorkspaceViewModel(
                                    currentUid = uid,
                                    appContext = appContext,
                                    userRepository = userRepository,
                                    chatRepository = chatRepository,
                                    preferencesStore = preferencesStore,
                                    connectivityObserver = connectivityObserver
                                )
                            }
                        }
                    )

                    // Lifecycle presence updates (online on resume, away on stop)
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner, uid) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_RESUME -> workspaceViewModel.setPresence(OnlineState.ONLINE)
                                Lifecycle.Event.ON_STOP -> workspaceViewModel.setPresence(OnlineState.AWAY)
                                else -> Unit
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    val myProfileState by workspaceViewModel.myProfileState.collectAsStateWithLifecycle()
                    val isSavingProfile by workspaceViewModel.isSavingProfile.collectAsStateWithLifecycle()

                    when (val profileState = myProfileState) {
                        is UiState.Loading -> SplashLoadingScreen()
                        is UiState.Success -> {
                            if (profileState.data == null) {
                                OnboardingScreen(
                                    uid = uid,
                                    initialDisplayName = user.displayName.orEmpty(),
                                    email = user.email,
                                    isSaving = isSavingProfile,
                                    onComplete = { name, username, bio, avatar, cover, discoverable ->
                                        workspaceViewModel.saveProfile(
                                            displayName = name,
                                            username = username,
                                            bio = bio,
                                            avatarData = avatar,
                                            coverData = cover,
                                            discoverable = discoverable
                                        )
                                    }
                                )
                            } else {
                                AdaptiveChatShell(
                                    currentUid = uid,
                                    userEmail = user.email,
                                    viewModel = workspaceViewModel,
                                    onSignOut = {
                                        signOutFromRockChat(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onBeforeSignOut = { workspaceViewModel.prepareSignOut() },
                                            onSignOutComplete = { currentUser = null }
                                        )
                                    }
                                )
                            }
                        }
                        is UiState.Error -> {
                            // Allow user to retry or sign out cleanly if profile fetch failed
                            AdaptiveChatShell(
                                currentUid = uid,
                                userEmail = user.email,
                                viewModel = workspaceViewModel,
                                onSignOut = {
                                    signOutFromRockChat(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onBeforeSignOut = { workspaceViewModel.prepareSignOut() },
                                        onSignOutComplete = { currentUser = null }
                                    )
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
private fun SplashLoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            RockChatLogo(size = 64.dp)
            Spacer(Modifier.height(22.dp))
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.5.dp
            )
        }
    }
}
