package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppContainer
import com.example.ui.RentLedgerApp
import com.example.ui.RentLedgerViewModel
import com.example.ui.theme.RentLedgerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = AppContainer(applicationContext)
        setContent {
            RentLedgerTheme {
                val viewModel: RentLedgerViewModel = viewModel(
                    factory = RentLedgerViewModel.factory(appContainer.repository),
                )
                RentLedgerApp(viewModel = viewModel)
            }
        }
    }
}
