package com.example.ui.navigation

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.components.HomeTab
import com.example.ui.components.IrcBottomNavigationBar
import com.example.ui.components.IrcNavigationRail
import com.example.ui.components.IrcTopStatusHeader
import com.example.ui.screens.BootSplashScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.InviteCodeScreen
import com.example.ui.screens.LoginLoadingScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.RecoverPasswordScreen
import com.example.ui.screens.RegisterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LocalIrcColors
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.MainViewModel
import kotlinx.serialization.Serializable

@Serializable
object BootRoute

@Serializable
object LoginRoute

@Serializable
data class LoginLoadingRoute(
    val nick: String,
)

@Serializable
object RegisterRoute

@Serializable
object RecoverRoute

@Serializable
object HomeRoute

@Serializable
data class ChatRoute(
    val peerUserId: String,
    val peerNick: String,
)

@Composable
fun IrcNavGraph(
    mainViewModel: MainViewModel,
) {
    val navController = rememberNavController()
    val bootState by mainViewModel.bootState.collectAsStateWithLifecycle()
    val authState by mainViewModel.authState.collectAsStateWithLifecycle()
    val inviteState by mainViewModel.inviteState.collectAsStateWithLifecycle()
    val approvedContacts by mainViewModel.approvedContacts.collectAsStateWithLifecycle()
    val pendingRequests by mainViewModel.pendingRequests.collectAsStateWithLifecycle()
    val connectionStatus by mainViewModel.connectionStatus.collectAsStateWithLifecycle()
    val currentNick by mainViewModel.currentNick.collectAsStateWithLifecycle()
    val uiSettings by mainViewModel.uiSettings.collectAsStateWithLifecycle()
    val settingsFeedback by mainViewModel.settingsFeedback.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = BootRoute,
    ) {
        composable<BootRoute> {
            BootSplashScreen(
                bootState = bootState,
                onNavigateToLogin = {
                    navController.navigate(LoginRoute) {
                        popUpTo<BootRoute> { inclusive = true }
                    }
                },
                onNavigateToHome = {
                    navController.navigate(HomeRoute) {
                        popUpTo<BootRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<LoginRoute> {
            LoginScreen(
                authState = authState,
                onLogin = { identifier, password ->
                    mainViewModel.login(identifier, password) {
                        val loggedNick = mainViewModel.currentNick.value
                        navController.navigate(LoginLoadingRoute(nick = loggedNick)) {
                            popUpTo<LoginRoute> { inclusive = true }
                        }
                    }
                },
                onNavigateToRegister = {
                    mainViewModel.clearAuthFeedback()
                    navController.navigate(RegisterRoute)
                },
                onNavigateToRecover = {
                    mainViewModel.clearAuthFeedback()
                    mainViewModel.resetRecoverWizard()
                    navController.navigate(RecoverRoute)
                },
            )
        }

        composable<LoginLoadingRoute> { backStackEntry ->
            val route: LoginLoadingRoute = backStackEntry.toRoute()
            LoginLoadingScreen(
                nick = route.nick,
                onFinished = {
                    navController.navigate(HomeRoute) {
                        popUpTo<LoginLoadingRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<RegisterRoute> {
            RegisterScreen(
                authState = authState,
                onRegister = { nick, email, password, confirm ->
                    mainViewModel.register(nick, email, password, confirm) {
                        navController.navigate(HomeRoute) {
                            popUpTo<LoginRoute> { inclusive = true }
                        }
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable<RecoverRoute> {
            RecoverPasswordScreen(
                authState = authState,
                onRequestCode = { email -> mainViewModel.requestRecoveryCode(email) },
                onConfirmReset = { code, newPassword ->
                    mainViewModel.confirmPasswordReset(code, newPassword) {
                        navController.popBackStack()
                    }
                },
                onBackToStepOne = { mainViewModel.resetRecoverWizard() },
                onBack = { navController.popBackStack() },
            )
        }

        composable<HomeRoute> {
            var selectedTab by rememberSaveable { mutableStateOf(HomeTab.CONTACTS) }
            val irc = LocalIrcColors.current

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(irc.background),
            ) {
                val useRail = maxWidth >= 720.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars),
                ) {
                    IrcTopStatusHeader(
                        nick = currentNick,
                        connectionStatus = connectionStatus,
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        if (useRail) {
                            IrcNavigationRail(
                                selectedTab = selectedTab,
                                onSelectTab = { tab ->
                                    selectedTab = tab
                                    if (tab != HomeTab.SETTINGS) mainViewModel.clearSettingsFeedback()
                                    if (tab == HomeTab.INVITE || tab == HomeTab.CONTACTS) {
                                        mainViewModel.refreshContactsAndInvite()
                                    }
                                },
                                modifier = Modifier.fillMaxHeight(),
                            )
                        }

                        Box(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 720.dp)
                                    .fillMaxSize(),
                            ) {
                                when (selectedTab) {
                                    HomeTab.CONTACTS -> {
                                        ContactsScreen(
                                            approvedContacts = approvedContacts,
                                            pendingRequests = pendingRequests,
                                            onOpenChat = { contact ->
                                                navController.navigate(
                                                    ChatRoute(
                                                        peerUserId = contact.userId,
                                                        peerNick = contact.nick,
                                                    )
                                                )
                                            },
                                            onAcceptRequest = { req ->
                                                mainViewModel.acceptRequest(req.relationshipId)
                                            },
                                            onRejectRequest = { req ->
                                                mainViewModel.rejectRequest(req.relationshipId, req.userId)
                                            },
                                            onOpenInviteTab = { selectedTab = HomeTab.INVITE },
                                        )
                                    }
                                    HomeTab.INVITE -> {
                                        InviteCodeScreen(
                                            inviteState = inviteState,
                                            onRegenerateCode = { mainViewModel.regenerateInviteCode() },
                                            onSendInviteRequest = { code -> mainViewModel.sendInviteRequest(code) },
                                            onBackToContacts = { selectedTab = HomeTab.CONTACTS },
                                        )
                                    }
                                    HomeTab.SETTINGS -> {
                                        SettingsScreen(
                                            uiSettings = uiSettings,
                                            feedbackMessage = settingsFeedback,
                                            onSelectTheme = { mainViewModel.setTheme(it) },
                                            onSelectFontScale = { mainViewModel.setFontScale(it) },
                                            onToggleShowSeconds = { mainViewModel.setShowSeconds(it) },
                                            onToggleSoundEnabled = { mainViewModel.setSoundEnabled(it) },
                                            onSelectSoundPreset = { mainViewModel.setSoundPreset(it) },
                                            onPreviewSoundPreset = { mainViewModel.previewSoundPreset(it) },
                                            onExportAllBackup = { pwd -> mainViewModel.generateEncryptedBackup(pwd) },
                                            onImportAllBackup = { json, pwd ->
                                                mainViewModel.restoreEncryptedBackup(json, pwd)
                                            },
                                            onNotifyFeedback = { mainViewModel.notifySettingsFeedback(it) },
                                            onLogout = {
                                                mainViewModel.logout {
                                                    navController.navigate(LoginRoute) {
                                                        popUpTo<HomeRoute> { inclusive = true }
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!useRail) {
                        IrcBottomNavigationBar(
                            selectedTab = selectedTab,
                            onSelectTab = { tab ->
                                selectedTab = tab
                                if (tab != HomeTab.SETTINGS) mainViewModel.clearSettingsFeedback()
                                if (tab == HomeTab.INVITE || tab == HomeTab.CONTACTS) {
                                    mainViewModel.refreshContactsAndInvite()
                                }
                            },
                        )
                    }
                }
            }
        }

        composable<ChatRoute> { backStackEntry ->
            val route: ChatRoute = backStackEntry.toRoute()
            val app = LocalContext.current.applicationContext as Application
            val chatViewModel: ChatViewModel = viewModel(
                key = "chat_${route.peerUserId}",
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return ChatViewModel(app, route.peerUserId) as T
                    }
                },
            )

            val contact by chatViewModel.contact.collectAsStateWithLifecycle()
            val messages by chatViewModel.messages.collectAsStateWithLifecycle()
            val isPeerTyping by chatViewModel.isPeerTyping.collectAsStateWithLifecycle()
            val inputText by chatViewModel.inputText.collectAsStateWithLifecycle()
            val myNick by chatViewModel.myNick.collectAsStateWithLifecycle()
            val statusBanner by chatViewModel.statusBanner.collectAsStateWithLifecycle()

            ChatScreen(
                contact = contact,
                peerFallbackNick = route.peerNick,
                myNick = myNick,
                messages = messages,
                isPeerTyping = isPeerTyping,
                inputText = inputText,
                statusBanner = statusBanner,
                onInputChange = chatViewModel::onInputChanged,
                onSend = chatViewModel::sendCurrentInput,
                onMarkRead = chatViewModel::markRead,
                onClearScreen = chatViewModel::clearScreen,
                onExportEncryptedBackup = { pwd -> chatViewModel.exportChatBackup(pwd) },
                onRemoveContact = {
                    chatViewModel.removeContact { navController.popBackStack() }
                },
                onBlockContact = {
                    chatViewModel.blockContact { navController.popBackStack() }
                },
                onBack = {
                    mainViewModel.refreshMyNickFromCache()
                    navController.popBackStack()
                },
            )
        }
    }
}
