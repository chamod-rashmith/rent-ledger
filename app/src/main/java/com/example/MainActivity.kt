package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.RentLedgerRepository
import com.example.ui.RentLedgerApp
import com.example.ui.RentLedgerViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.RentLedgerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RentLedgerTheme {
                RentLedgerRoot()
            }
        }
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
