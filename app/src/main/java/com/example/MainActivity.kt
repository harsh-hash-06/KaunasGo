package com.example

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.UserPrefsSnapshot
import com.example.ui.MainViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.AuthViewModel
import com.example.ui.navigation.KaunasGoApp
import com.example.ui.theme.KaunasGoTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )

        val container = (application as KaunasGoApplication).container

        setContent {
            val prefs by container.preferencesStore.prefsFlow
                .collectAsStateWithLifecycle(initialValue = UserPrefsSnapshot())
            val currentUser by container.authRepository.authStateFlow()
                .collectAsStateWithLifecycle(initialValue = container.firebaseAuth.currentUser)

            val baseContext = LocalContext.current
            val localizedContext = remember(baseContext, prefs.languageCode) {
                createLocalizedContext(baseContext, prefs.languageCode)
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalActivityResultRegistryOwner provides this@MainActivity,
                LocalOnBackPressedDispatcherOwner provides this@MainActivity,
            ) {
                KaunasGoTheme {
                    val user = currentUser
                    if (user == null) {
                        val authViewModel: AuthViewModel = viewModel(
                            key = "auth_vm",
                            factory = viewModelFactory {
                                initializer { AuthViewModel(container.authRepository) }
                            },
                        )
                        AuthScreen(viewModel = authViewModel)
                    } else {
                        key(user.uid) {
                            val mainViewModel: MainViewModel = viewModel(
                                key = user.uid,
                                factory = viewModelFactory {
                                    initializer {
                                        MainViewModel(
                                            userId = user.uid,
                                            authRepository = container.authRepository,
                                            transitRepository = container.transitRepository,
                                            journeyPlanner = container.journeyPlanner,
                                            favouritesRepository = container.favouritesRepository,
                                            prefsStore = container.preferencesStore,
                                        )
                                    }
                                },
                            )
                            KaunasGoApp(viewModel = mainViewModel)
                        }
                    }
                }
            }
        }
    }
}

fun createLocalizedContext(base: Context, languageCode: String): Context {
    val locale = Locale.forLanguageTag(if (languageCode == "lt") "lt" else "en")
    val config = Configuration(base.resources.configuration).apply {
        setLocale(locale)
    }
    val configContext = base.createConfigurationContext(config)
    return object : ContextWrapper(base) {
        override fun getResources(): Resources = configContext.resources
        override fun getAssets(): AssetManager = configContext.assets
        override fun createConfigurationContext(overrideConfiguration: Configuration): Context {
            return configContext.createConfigurationContext(overrideConfiguration)
        }
    }
}
