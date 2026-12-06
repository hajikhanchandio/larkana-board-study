package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.configureAppCheck
import com.example.data.model.ThemeMode
import com.example.data.preferences.UserPreferencesRepository
import com.example.ui.navigation.LarkanaAppRoot
import com.example.ui.theme.LarkanaBoardStudyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Initialize FirebaseApp and Firebase App Check before Compose UI, ViewModels, Auth, Firestore, or AI Logic.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val preferencesRepo = remember { UserPreferencesRepository(applicationContext) }
            val themeMode by preferencesRepo.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val dailyReminderEnabled by preferencesRepo.dailyReminderEnabled.collectAsStateWithLifecycle(initialValue = true)

            LarkanaBoardStudyTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LarkanaAppRoot(
                        preferencesRepo = preferencesRepo,
                        themeMode = themeMode,
                        dailyReminderEnabled = dailyReminderEnabled
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }
}
