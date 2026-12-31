package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppPreferences
import com.example.data.AppPreferencesRepository
import com.example.data.RentLedgerRepository
import com.example.domain.CurrencyFormat
import com.example.notifications.LedgerNotificationHelper
import com.example.notifications.RentReminderScheduler
import com.example.ui.RentLedgerApp
import com.example.ui.RentLedgerViewModel
import com.example.ui.adaptive.ProvideAdaptiveLayoutInfo
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.RentLedgerTheme
import com.example.ui.theme.resolveDarkTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var pendingDestinationRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LedgerNotificationHelper.ensureNotificationChannels(applicationContext)
        pendingDestinationRoute = intent?.getStringExtra(LedgerNotificationHelper.EXTRA_START_DESTINATION)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Allow edge-to-edge bottom navigation bar colors to extend seamlessly to screen edge
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val appContext = LocalContext.current.applicationContext
            val preferencesRepository = remember(appContext) {
                AppPreferencesRepository(appContext)
            }
            val appPreferences by preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = AppPreferences(),
            )
            val isDark = resolveDarkTheme(appPreferences.themeMode)

            // Keep global reactive currency in sync with persisted settings
            val activeCurrency = appPreferences.currency
            SideEffect {
                CurrencyFormat.activeCurrency = activeCurrency
            }

            // Keep daily WorkManager reminder schedule aligned with notification preferences
            LaunchedEffect(appPreferences.notificationsEnabled, appPreferences.reminderHour) {
                RentReminderScheduler.syncSchedule(appContext, appPreferences)
            }

            // Keep edge-to-edge system bar icon contrast in sync with in-app theme switches
            val appliedDarkHolder = remember { arrayOfNulls<Boolean>(1) }
            SideEffect {
                if (appliedDarkHolder[0] != isDark) {
                    appliedDarkHolder[0] = isDark
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.auto(
                            lightScrim = AndroidColor.TRANSPARENT,
                            darkScrim = AndroidColor.TRANSPARENT,
                            detectDarkMode = { isDark },
                        ),
                        navigationBarStyle = SystemBarStyle.auto(
                            lightScrim = AndroidColor.TRANSPARENT,
                            darkScrim = AndroidColor.TRANSPARENT,
                            detectDarkMode = { isDark },
                        ),
                    )
                }
            }

            RentLedgerTheme(
                themeMode = appPreferences.themeMode,
                useDynamicColor = appPreferences.useDynamicColor,
            ) {
                ProvideAdaptiveLayoutInfo {
                    Box(modifier = Modifier.fillMaxSize()) {
                        RentLedgerRoot(
                            preferencesRepository = preferencesRepository,
                            pendingDestinationRoute = pendingDestinationRoute,
                            onConsumePendingDestination = { pendingDestinationRoute = null },
                        )
                        StatusBarProtection(
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(LedgerNotificationHelper.EXTRA_START_DESTINATION)?.let { route ->
            pendingDestinationRoute = route
        }
    }
}

@Composable
private fun StatusBarProtection(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.background,
) {
    val statusBarHeight = with(LocalDensity.current) {
        (WindowInsets.statusBars.getTop(this) * 1.15f).toDp()
    }
    if (statusBarHeight.value > 0f) {
        Spacer(
            modifier = modifier
                .fillMaxWidth()
                .height(statusBarHeight)
                .drawWithCache {
                    val brush = Brush.verticalGradient(
                        colors = listOf(
                            color.copy(alpha = 0.92f),
                            color.copy(alpha = 0.65f),
                            Color.Transparent,
                        ),
                    )
                    onDrawBehind {
                        drawRect(brush = brush)
                    }
                },
        )
    }
}

@Composable
private fun RentLedgerRoot(
    preferencesRepository: AppPreferencesRepository,
    pendingDestinationRoute: String?,
    onConsumePendingDestination: () -> Unit,
) {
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
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
    } else {
        val uid = user.uid
        val appContext = LocalContext.current.applicationContext
        val repository = remember(appContext) { RentLedgerRepository(appContext) }
        key(uid) {
            val viewModel: RentLedgerViewModel = viewModel(
                key = uid,
                factory = RentLedgerViewModel.factory(
                    userId = uid,
                    repository = repository,
                    preferencesRepository = preferencesRepository,
                ),
            )
            RentLedgerApp(
                viewModel = viewModel,
                userDisplayName = user.displayName,
                userEmail = user.email,
                userPhotoUrl = user.photoUrl?.toString(),
                pendingDestinationRoute = pendingDestinationRoute,
                onConsumePendingDestination = onConsumePendingDestination,
            )
        }
    }
}
