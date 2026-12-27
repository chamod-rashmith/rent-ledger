package com.example

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.RentLedgerRepository
import com.example.ui.RentLedgerApp
import com.example.ui.RentLedgerViewModel
import com.example.ui.adaptive.ProvideAdaptiveLayoutInfo
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.RentLedgerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Allow edge-to-edge bottom navigation bar colors to extend seamlessly to screen edge
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            RentLedgerTheme {
                ProvideAdaptiveLayoutInfo {
                    Box(modifier = Modifier.fillMaxSize()) {
                        RentLedgerRoot()
                        StatusBarProtection(
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }
                }
            }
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
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            color.copy(alpha = 0.92f),
                            color.copy(alpha = 0.65f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
    }
}

@Composable
private fun RentLedgerRoot() {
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
                ),
            )
            RentLedgerApp(
                viewModel = viewModel,
                userDisplayName = user.displayName,
                userEmail = user.email,
                userPhotoUrl = user.photoUrl?.toString(),
            )
        }
    }
}
