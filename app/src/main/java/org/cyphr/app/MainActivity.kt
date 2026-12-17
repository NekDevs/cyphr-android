package org.cyphr.app

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.NamedNavArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.cyphr.app.ui.CyphrFloatingNavDock
import org.cyphr.app.ui.CyphrPrimaryPillButton
import org.cyphr.app.ui.theme.CyphrTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cyphr.app.crypto.PAYLOAD_BEGIN_DELIMITER
import org.cyphr.app.crypto.PAYLOAD_END_DELIMITER
import org.cyphr.app.ui.theme.CyphrTheme

class MainActivity : FragmentActivity() {

    private val cryptoViewModel: CryptoViewModel by viewModels()
    private val unlockViewModel: UnlockViewModel by viewModels()
    private var wentToBackground = false
    private var foregroundCount by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        CryptoState.viewModel = cryptoViewModel
        enableEdgeToEdge()
        handleSendIntent(intent)

        setContent {
            var forceDarkTheme by rememberSaveable { mutableStateOf<Boolean?>(null) }
            var onboardingCompleted by remember { mutableStateOf<Boolean?>(null) }
            val systemDark = isSystemInDarkTheme()
            val effectiveDark = forceDarkTheme ?: systemDark
            LaunchedEffect(effectiveDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (effectiveDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (effectiveDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
            }
            CyphrTheme(forceDarkTheme = forceDarkTheme) {
                LaunchedEffect(Unit) {
                    withContext(Dispatchers.IO) {
                        AppSettings.preload(applicationContext)
                        unlockViewModel.biometricEnabled = AppSettings.isBiometricUnlockEnabled(applicationContext)
                    }
                    onboardingCompleted = AppSettings.isOnboardingCompleted(applicationContext)
                }
                when (val initState = cryptoViewModel.initializationState) {
                    is InitializationState.Error -> InitializationErrorScreen(
                        errorMessage = initState.message,
                        onRetry = { cryptoViewModel.clearInitializationError() }
                    )
                    is InitializationState.Loading -> {
                        LaunchedEffect(Unit) {
                            withContext(Dispatchers.IO) {
                                cryptoViewModel.initialize(applicationContext)
                            }
                        }
                        InitializationLoadingScreen()
                    }
                    is InitializationState.Ready -> when {
                        unlockViewModel.biometricEnabled && !unlockViewModel.isUnlocked ->
                            BiometricGate(onUnlocked = { unlockViewModel.isUnlocked = true })
                        onboardingCompleted == null -> InitializationLoadingScreen()
                        !onboardingCompleted!! ->
                            OnboardingScreen(onComplete = { onboardingCompleted = true })
                        else -> {
                    val navController = rememberNavController()
                    val snackbarHostState = remember { SnackbarHostState() }
                    val bg = MaterialTheme.colorScheme.surface

                    LaunchedEffect(unlockViewModel.isUnlocked, unlockViewModel.biometricEnabled, foregroundCount) {
                        if (unlockViewModel.isUnlocked || !unlockViewModel.biometricEnabled) {
                            try {
                                val cm = this@MainActivity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@LaunchedEffect
                                val clip = cm.primaryClip ?: return@LaunchedEffect
                                if (clip.itemCount > 0) {
                                    val text = clip.getItemAt(0).text?.toString()?.trim() ?: return@LaunchedEffect
                                    if (text == unlockViewModel.lastClipboardPayload) return@LaunchedEffect
                                    if (text.startsWith(PAYLOAD_BEGIN_DELIMITER) && text.endsWith(PAYLOAD_END_DELIMITER)) {
                                        val result = snackbarHostState.showSnackbar(
                                            message = this@MainActivity.getString(R.string.main_clipboard_detected),
                                            actionLabel = this@MainActivity.getString(R.string.main_inspect_action)
                                        )
                                        unlockViewModel.lastClipboardPayload = text
                                        if (result == SnackbarResult.ActionPerformed) {
                                            PendingPayload.inspectPayload = text
                                            PendingPayload.inspectTrigger++
                                            navController.navigate(Routes.INSPECT) {
                                                launchSingleTop = true
                                                popUpTo(Routes.LANDING) { inclusive = false }
                                            }
                                        }
                                    }
                                }
                             } catch (_: Exception) {
                                    Log.w("CyphrMain", "startActivity failed")
                                }
                        }
                    }

                    LaunchedEffect(PendingPayload.inspectPayload, PendingPayload.inspectTrigger) {
                        val currentRoute = navController.currentDestination?.route
                        if (PendingPayload.inspectPayload != null && currentRoute != Routes.INSPECT && currentRoute != Routes.SCAN_QR) {
                            navController.navigate(Routes.INSPECT) {
                                launchSingleTop = true
                                popUpTo(Routes.LANDING) { inclusive = false }
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize().background(bg)) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.LANDING
                        ) {
                            tabComposable(Routes.LANDING) {
                                HomeScreen(
                                    forceDarkTheme = forceDarkTheme,
                                    onNavigateToTransformText = { navController.navigate(Routes.TRANSFORM) },
                                    onNavigateToInspectPayload = { navController.navigate(Routes.INSPECT) },
                                    onNavigateToMyIdentity = { navController.navigate(Routes.MY_IDENTITY) },
                                    onNavigateToContactList = { navController.navigate(Routes.CONTACTS) },
                                    onNavigateToScanQr = { navController.navigate(Routes.SCAN_QR) },
                                    onNavigateToProfiles = { navController.navigate(Routes.PROFILES) },
                                    onNavigateToMessageLog = { navController.navigate(Routes.MESSAGE_LOG) },
                                    onNavigateToSettings = { navController.navigate(Routes.SETTINGS) },
                                    onToggleDarkMode = {
                                        forceDarkTheme = when (forceDarkTheme) {
                                            null -> true
                                            true -> false
                                            false -> null
                                        }
                                    }
                                )
                            }
                            animatedComposable(Routes.TRANSFORM) {
                                TransformTextScreen(
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                            animatedComposable(Routes.INSPECT) {
                                InspectPayloadScreen(
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                            animatedComposable(Routes.MY_IDENTITY) {
                                MyIdentityScreen(
                                    onNavigateBack = { navController.popBackStack() },
                                    onNavigateToQrCode = { blob ->
                                        navController.navigate(Routes.qrCode(blob))
                                    }
                                )
                            }
                            tabComposable(Routes.CONTACTS) {
                                ContactsListScreen(
                                    onNavigateBack = { navController.popBackStack() },
                                    onContactTap = { uuid ->
                                        navController.navigate(Routes.contactDetail(uuid))
                                    },
                                    onNavigateToScanQr = {
                                        navController.navigate(Routes.SCAN_QR)
                                    }
                                )
                            }
                            animatedComposable(Routes.SCAN_QR) {
                                QrScannerScreen(
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }

                            animatedComposable(
                                route = Routes.CONTACT_DETAIL,
                                arguments = listOf(
                                    navArgument("contactUuid") { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val contactUuid = backStackEntry.arguments
                                    ?.getString("contactUuid") ?: ""
                                ContactDetailScreen(
                                    contactUuid = contactUuid,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                            tabComposable(Routes.PROFILES) {
                                ProfileScreen(
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                            tabComposable(Routes.MESSAGE_LOG) {
                                MessageLogScreen(
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                            animatedComposable(Routes.SETTINGS) {
                                SettingsScreen(
                                    onNavigateBack = { navController.popBackStack() },
                                    onNavigateToReportBug = { navController.navigate(Routes.REPORT_BUG) }
                                )
                            }
                            animatedComposable(Routes.REPORT_BUG) {
                                ReportBugScreen(
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                            animatedComposable(
                                route = Routes.QR_CODE,
                                arguments = listOf(
                                    navArgument("blob") { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val blob = Uri.decode(
                                    backStackEntry.arguments?.getString("blob") ?: ""
                                )
                                QrCodeScreen(
                                    blob = blob,
                                    onNavigateBack = { navController.popBackStack() }
                                )
                            }
                        }
                        CyphrFloatingNavDockOverlay(
                            navController = navController,
                            snackbarHostState = snackbarHostState,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        wentToBackground = true
    }

    override fun onResume() {
        super.onResume()
        if (wentToBackground) {
            wentToBackground = false
            foregroundCount++
            if (AppSettings.isLoaded(this)) {
                unlockViewModel.biometricEnabled = AppSettings.isBiometricUnlockEnabled(this)
                if (unlockViewModel.biometricEnabled) {
                    unlockViewModel.isUnlocked = false
                }
            } else {
                lifecycleScope.launch {
                    val enabled = withContext(Dispatchers.IO) {
                        AppSettings.isBiometricUnlockEnabled(this@MainActivity)
                    }
                    unlockViewModel.biometricEnabled = enabled
                    if (enabled) {
                        unlockViewModel.isUnlocked = false
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleSendIntent(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            CryptoState.viewModel = null
            PendingPayload.clear()
        }
    }

    private fun handleSendIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (sharedText != null) {
                PendingPayload.inspectPayload = sharedText
                PendingPayload.inspectTrigger++
            }
        }
    }
}

@Composable
private fun InitializationLoadingScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.picker_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun InitializationErrorScreen(
    errorMessage: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.main_error_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onRetry) {
            Text(stringResource(R.string.main_retry))
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.main_error_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

object PendingPayload {
    var inspectPayload by mutableStateOf<String?>(null)
    var inspectTrigger by mutableIntStateOf(0)
    var contactBlob by mutableStateOf<String?>(null)
    var contactTrigger by mutableIntStateOf(0)

    fun clear() {
        inspectPayload = null
        inspectTrigger = 0
        contactBlob = null
        contactTrigger = 0
    }
}

@Composable
private fun CyphrFloatingNavDockOverlay(
    navController: NavHostController,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showFloatingDock = currentRoute == Routes.LANDING ||
        currentRoute == Routes.CONTACTS ||
        currentRoute == Routes.MESSAGE_LOG ||
        currentRoute == Routes.PROFILES

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SnackbarHost(hostState = snackbarHostState)
        AnimatedVisibility(
            visible = showFloatingDock,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(100))
        ) {
            CyphrFloatingNavDock(
                currentRoute = currentRoute,
                onSelectRoute = { route ->
                    if (route == Routes.LANDING) {
                        navController.popBackStack(Routes.LANDING, inclusive = false)
                    } else if (route != currentRoute) {
                        navController.navigate(route) {
                            popUpTo(Routes.LANDING) {
                                inclusive = false
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            )
        }
    }
}

private fun NavGraphBuilder.tabComposable(
    route: String,
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) {
    composable(
        route = route,
        enterTransition = { fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) },
        exitTransition = { fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing)) },
        popEnterTransition = { fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) },
        popExitTransition = { fadeOut(animationSpec = tween(140, easing = FastOutSlowInEasing)) },
        content = content
    )
}

private fun NavGraphBuilder.animatedComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit
) {
    composable(
        route = route,
        arguments = arguments,
        enterTransition = {
            slideInHorizontally(
                initialOffsetX = { it / 6 },
                animationSpec = tween(240, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing))
        },
        exitTransition = {
            slideOutHorizontally(
                targetOffsetX = { -it / 6 },
                animationSpec = tween(220, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing))
        },
        popEnterTransition = {
            slideInHorizontally(
                initialOffsetX = { -it / 6 },
                animationSpec = tween(240, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing))
        },
        popExitTransition = {
            slideOutHorizontally(
                targetOffsetX = { it / 6 },
                animationSpec = tween(220, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing))
        },
        content = content
    )
}
