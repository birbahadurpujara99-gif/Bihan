package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firestore.PreferencesRepository
import com.example.data.model.CallStatus
import com.example.data.repository.AdminRepository
import com.example.data.repository.BihanRepository
import com.example.data.repository.MessagingRepository
import com.example.localization.AppLanguage
import com.example.localization.BihanLocalization
import com.example.ui.auth.AuthScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.CallScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VerificationScreen
import com.example.ui.theme.BihanBlue
import com.example.ui.theme.BihanEmerald
import com.example.ui.theme.BihanRed
import com.example.ui.theme.BihanTheme
import com.example.ui.viewmodel.BihanViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

sealed interface BihanRoute {
    data object Home : BihanRoute
    data object Reels : BihanRoute
    data class Explore(val initialQuery: String = "") : BihanRoute
    data object Messages : BihanRoute
    data class Profile(val userId: String, val isRootTab: Boolean = true) : BihanRoute
    data class ChatDetail(val conversationId: String, val peerId: String) : BihanRoute
    data object Notifications : BihanRoute
    data object Settings : BihanRoute
    data object Verification : BihanRoute
    data object Admin : BihanRoute
    data class ActiveCall(val callId: String) : BihanRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BihanTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { PreferencesRepository(context.applicationContext) }
    val language by prefsRepo.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val rememberSession by prefsRepo.rememberSessionFlow.collectAsStateWithLifecycle(initialValue = true)
    val rememberedAccounts by prefsRepo.rememberedAccountsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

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
            language = language,
            rememberedAccounts = rememberedAccounts,
            rememberSession = rememberSession,
            onLanguageChange = { lang -> scope.launch { prefsRepo.setLanguage(lang) } },
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: BihanViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        val bihanRepo = BihanRepository(db)
                        val messagingRepo = MessagingRepository(db, bihanRepository = bihanRepo)
                        val adminRepo = AdminRepository(db)
                        BihanViewModel(
                            bihanRepo = bihanRepo,
                            messagingRepo = messagingRepo,
                            adminRepo = adminRepo,
                            prefsRepo = PreferencesRepository(app),
                            currentUserId = uid,
                            currentDisplayName = user.displayName ?: "BIHAN User",
                            currentEmail = user.email,
                            currentPhotoUrl = user.photoUrl?.toString()
                        )
                    }
                }
            )
            BihanAuthenticatedShell(
                viewModel = viewModel,
                language = language,
                rememberSession = rememberSession,
                rememberedAccounts = rememberedAccounts,
                onRememberSessionChange = { rem -> scope.launch { prefsRepo.setRememberSession(rem) } },
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BihanAuthenticatedShell(
    viewModel: BihanViewModel,
    language: AppLanguage,
    rememberSession: Boolean,
    rememberedAccounts: List<com.example.data.firestore.RememberedAccount>,
    onRememberSessionChange: (Boolean) -> Unit,
    onSignedOut: () -> Unit
) {
    val strings = BihanLocalization.strings(language)
    val snackbarHostState = remember { SnackbarHostState() }

    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val privateInfo by viewModel.myPrivateInfo.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val likedPostIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val followingIds by viewModel.followingIds.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val calls by viewModel.calls.collectAsStateWithLifecycle()

    val blockedUids = privateInfo?.blockedUids.orEmpty()
    val savedPostIds = privateInfo?.savedPostIds.orEmpty()
    val unreadNotifCount = notifications.count { !it.readStatus }

    var backStack by remember { mutableStateOf<List<BihanRoute>>(listOf(BihanRoute.Home)) }
    val currentRoute = backStack.last()
    var showHomeComposer by remember { mutableStateOf(false) }

    fun navigateTo(route: BihanRoute, replaceRoot: Boolean = false) {
        backStack = if (replaceRoot) listOf(route) else backStack + route
    }

    fun navigateBack() {
        if (backStack.size > 1) {
            backStack = backStack.dropLast(1)
        }
    }

    BackHandler(enabled = backStack.size > 1) {
        navigateBack()
    }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val incomingRingingCall = remember(calls, currentRoute) {
        calls.firstOrNull {
            it.calleeId == viewModel.currentUserId &&
                it.status == CallStatus.RINGING.name &&
                currentRoute !is BihanRoute.ActiveCall
        }
    }

    if (currentRoute is BihanRoute.ActiveCall) {
        val activeCall = calls.firstOrNull { it.id == currentRoute.callId }
        if (activeCall != null) {
            CallScreen(
                viewModel = viewModel,
                call = activeCall,
                onClose = { navigateBack() }
            )
            return
        }
    }

    val showMainChrome = currentRoute is BihanRoute.Home ||
        currentRoute is BihanRoute.Reels ||
        currentRoute is BihanRoute.Explore ||
        currentRoute is BihanRoute.Messages ||
        (currentRoute is BihanRoute.Profile && currentRoute.isRootTab)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && showMainChrome) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(Modifier.size(12.dp))
                    BihanNavDestinations.entries.forEach { dest ->
                        val selected = isRouteSelected(currentRoute, dest)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTo(dest.toRoute(viewModel.currentUserId), replaceRoot = true) },
                            icon = { Icon(if (selected) dest.activeIcon else dest.inactiveIcon, contentDescription = dest.label(strings)) },
                            label = { Text(dest.label(strings)) }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.navigationBars,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (showMainChrome && currentRoute !is BihanRoute.Reels && !(currentRoute is BihanRoute.Profile && currentRoute.isRootTab)) {
                        TopAppBar(
                            windowInsets = WindowInsets.statusBars,
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_bihan_logo),
                                        contentDescription = "BIHAN logo",
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                    Column {
                                        Text(
                                            text = "${strings.appName} ${strings.appSubtitle}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = BihanBlue
                                        )
                                    }
                                }
                            },
                            actions = {
                                Surface(
                                    onClick = {
                                        val next = if (language == AppLanguage.ENGLISH) AppLanguage.NEPALI else AppLanguage.ENGLISH
                                        viewModel.setLanguage(next)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .testTag("topbar_language_toggle")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Language, contentDescription = "Switch language", tint = BihanBlue, modifier = Modifier.size(16.dp))
                                        Text(if (language == AppLanguage.ENGLISH) "नेपाली" else "EN", style = MaterialTheme.typography.labelMedium, color = BihanBlue)
                                    }
                                }

                                IconButton(
                                    onClick = { navigateTo(BihanRoute.Notifications) },
                                    modifier = Modifier.testTag("topbar_notifications_btn")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadNotifCount > 0) {
                                                Badge { Text("$unreadNotifCount") }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Notifications, contentDescription = strings.notifications)
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                        )
                    }
                },
                floatingActionButton = {
                    if (currentRoute is BihanRoute.Home) {
                        FloatingActionButton(
                            onClick = { showHomeComposer = true },
                            containerColor = BihanBlue,
                            contentColor = Color.White,
                            shape = CircleShape,
                            modifier = Modifier.testTag("home_create_post_fab")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = strings.createPost)
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && showMainChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            BihanNavDestinations.entries.forEach { dest ->
                                val selected = isRouteSelected(currentRoute, dest)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.toRoute(viewModel.currentUserId), replaceRoot = true) },
                                    icon = { Icon(if (selected) dest.activeIcon else dest.inactiveIcon, contentDescription = dest.label(strings)) },
                                    label = { Text(dest.label(strings), maxLines = 1) },
                                    modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (val route = currentRoute) {
                        is BihanRoute.Home -> HomeFeedScreen(
                            viewModel = viewModel,
                            strings = strings,
                            myProfile = myProfile,
                            blockedUids = blockedUids,
                            savedPostIds = savedPostIds,
                            likedPostIds = likedPostIds,
                            platformSettings = platformSettings,
                            onOpenProfile = { uid -> navigateTo(BihanRoute.Profile(uid, isRootTab = false)) },
                            onSearchHashtag = { tag -> navigateTo(BihanRoute.Explore("#$tag"), replaceRoot = true) },
                            showComposerInitially = showHomeComposer,
                            onComposerDismissed = { showHomeComposer = false }
                        )
                        is BihanRoute.Reels -> ReelsScreen(
                            viewModel = viewModel,
                            strings = strings,
                            blockedUids = blockedUids,
                            likedPostIds = likedPostIds,
                            savedPostIds = savedPostIds,
                            onOpenProfile = { uid -> navigateTo(BihanRoute.Profile(uid, isRootTab = false)) }
                        )
                        is BihanRoute.Explore -> ExploreScreen(
                            viewModel = viewModel,
                            strings = strings,
                            initialQuery = route.initialQuery,
                            blockedUids = blockedUids,
                            likedPostIds = likedPostIds,
                            savedPostIds = savedPostIds,
                            followingIds = followingIds,
                            onOpenProfile = { uid -> navigateTo(BihanRoute.Profile(uid, isRootTab = false)) }
                        )
                        is BihanRoute.Messages -> MessagesScreen(
                            viewModel = viewModel,
                            strings = strings,
                            blockedUids = blockedUids,
                            onOpenConversation = { convId, peerId ->
                                navigateTo(BihanRoute.ChatDetail(convId, peerId))
                            },
                            onStartCall = { peer, callType ->
                                viewModel.startCall(peer, callType) { callId ->
                                    navigateTo(BihanRoute.ActiveCall(callId))
                                }
                            }
                        )
                        is BihanRoute.Profile -> ProfileScreen(
                            viewModel = viewModel,
                            profileUserId = route.userId,
                            strings = strings,
                            isAdmin = isAdmin,
                            likedPostIds = likedPostIds,
                            savedPostIds = savedPostIds,
                            followingIds = followingIds,
                            blockedUids = blockedUids,
                            showBackButton = !route.isRootTab,
                            onBack = { navigateBack() },
                            onOpenSettings = { navigateTo(BihanRoute.Settings) },
                            onOpenVerification = { navigateTo(BihanRoute.Verification) },
                            onOpenAdmin = { navigateTo(BihanRoute.Admin) },
                            onOpenProfile = { uid -> navigateTo(BihanRoute.Profile(uid, isRootTab = false)) },
                            onOpenChat = { convId, peerId -> navigateTo(BihanRoute.ChatDetail(convId, peerId)) },
                            onStartCall = { peer, callType ->
                                viewModel.startCall(peer, callType) { callId ->
                                    navigateTo(BihanRoute.ActiveCall(callId))
                                }
                            }
                        )
                        is BihanRoute.ChatDetail -> ChatDetailScreen(
                            viewModel = viewModel,
                            conversationId = route.conversationId,
                            peerId = route.peerId,
                            strings = strings,
                            onBack = { navigateBack() },
                            onOpenProfile = { uid -> navigateTo(BihanRoute.Profile(uid, isRootTab = false)) },
                            onStartCall = { peer, callType ->
                                viewModel.startCall(peer, callType) { callId ->
                                    navigateTo(BihanRoute.ActiveCall(callId))
                                }
                            }
                        )
                        is BihanRoute.Notifications -> NotificationsScreen(
                            viewModel = viewModel,
                            strings = strings,
                            onBack = { navigateBack() },
                            onOpenProfile = { uid -> navigateTo(BihanRoute.Profile(uid, isRootTab = false)) }
                        )
                        is BihanRoute.Settings -> SettingsScreen(
                            viewModel = viewModel,
                            strings = strings,
                            language = language,
                            rememberSession = rememberSession,
                            rememberedAccounts = rememberedAccounts,
                            isAdmin = isAdmin,
                            onRememberSessionChange = onRememberSessionChange,
                            onBack = { navigateBack() },
                            onOpenVerification = { navigateTo(BihanRoute.Verification) },
                            onOpenAdmin = { navigateTo(BihanRoute.Admin) },
                            onSignedOut = onSignedOut
                        )
                        is BihanRoute.Verification -> VerificationScreen(
                            viewModel = viewModel,
                            strings = strings,
                            onBack = { navigateBack() }
                        )
                        is BihanRoute.Admin -> AdminDashboardScreen(
                            viewModel = viewModel,
                            strings = strings,
                            onBack = { navigateBack() }
                        )
                        is BihanRoute.ActiveCall -> Unit
                    }

                    // Incoming call banner overlay
                    incomingRingingCall?.let { call ->
                        Card(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(12.dp)
                                .clickable { navigateTo(BihanRoute.ActiveCall(call.id)) },
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                            border = BorderStroke(1.dp, BihanBlue)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Incoming ${call.callType} Call", color = Color(0xFF38BDF8), style = MaterialTheme.typography.labelMedium)
                                    Text(call.callerName, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                }
                                IconButton(
                                    onClick = { viewModel.rejectCall(call.id) },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(BihanRed)
                                ) {
                                    Icon(Icons.Default.CallEnd, contentDescription = "Decline", tint = Color.White)
                                }
                                Spacer(Modifier.width(8.dp))
                                IconButton(
                                    onClick = {
                                        viewModel.acceptCall(call.id)
                                        navigateTo(BihanRoute.ActiveCall(call.id))
                                    },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(BihanEmerald)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = "Accept", tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class BihanNavDestinations(
    val activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    val inactiveIcon: androidx.compose.ui.graphics.vector.ImageVector
) {
    HOME(Icons.Filled.Home, Icons.Outlined.Home),
    REELS(Icons.Filled.Movie, Icons.Outlined.Movie),
    EXPLORE(Icons.Filled.Explore, Icons.Outlined.Explore),
    MESSAGES(Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    PROFILE(Icons.Filled.Person, Icons.Outlined.Person);

    fun label(strings: com.example.localization.BihanStrings): String = when (this) {
        HOME -> strings.feedTab
        REELS -> strings.reelsTab
        EXPLORE -> strings.exploreTab
        MESSAGES -> strings.messagesTab
        PROFILE -> strings.profileTab
    }

    fun toRoute(currentUid: String): BihanRoute = when (this) {
        HOME -> BihanRoute.Home
        REELS -> BihanRoute.Reels
        EXPLORE -> BihanRoute.Explore()
        MESSAGES -> BihanRoute.Messages
        PROFILE -> BihanRoute.Profile(currentUid, isRootTab = true)
    }
}

private fun isRouteSelected(route: BihanRoute, dest: BihanNavDestinations): Boolean = when (dest) {
    BihanNavDestinations.HOME -> route is BihanRoute.Home
    BihanNavDestinations.REELS -> route is BihanRoute.Reels
    BihanNavDestinations.EXPLORE -> route is BihanRoute.Explore
    BihanNavDestinations.MESSAGES -> route is BihanRoute.Messages
    BihanNavDestinations.PROFILE -> route is BihanRoute.Profile && route.isRootTab
}
