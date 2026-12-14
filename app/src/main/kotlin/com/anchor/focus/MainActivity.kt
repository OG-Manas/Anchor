package com.anchor.focus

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
import com.anchor.focus.data.preferences.AnchorSettings
import com.anchor.focus.ui.theme.AnchorTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    val preferences = (application as AnchorApplication).preferences

    enableEdgeToEdge()
    setContent {
      val settings by preferences.settingsFlow.collectAsStateWithLifecycle(
        initialValue = AnchorSettings()
      )
      AnchorTheme(themeMode = settings.themeMode) {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background
        ) {
          MainNavigation()
        }
      }
    }
  }
}
