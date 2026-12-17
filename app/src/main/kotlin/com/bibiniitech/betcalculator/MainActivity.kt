package com.bibiniitech.betcalculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bibiniitech.betcalculator.ui.BetculatorApp
import com.bibiniitech.betcalculator.ui.BetculatorViewModel
import com.bibiniitech.betcalculator.ui.theme.BetculatorTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    setContent {
      val vm: BetculatorViewModel = viewModel()
      val uiState by vm.uiState.collectAsStateWithLifecycle()

      BetculatorTheme(
        themeMode = uiState.preferences.themeMode,
        accentTheme = uiState.preferences.accentTheme,
      ) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          BetculatorApp(viewModel = vm)
        }
      }
    }
  }
}
