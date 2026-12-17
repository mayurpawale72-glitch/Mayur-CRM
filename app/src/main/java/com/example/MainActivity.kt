package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AppLanguage
import com.example.core.configureAppCheck
import com.example.data.AiRepository
import com.example.data.BizGrowRepository
import com.example.data.ExternalApiClient
import com.example.ui.BizGrowAppShell
import com.example.ui.MainViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.theme.BizGrowTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureAppCheck(this, intent)
        setContent {
            BizGrowRoot()
        }
    }
}

@Composable
private fun BizGrowRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var guestLanguage by remember { mutableStateOf(AppLanguage.ENGLISH) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        BizGrowTheme(
            darkTheme = isSystemInDarkTheme(),
            isMarathi = guestLanguage == AppLanguage.MARATHI
        ) {
            AuthScreen(
                language = guestLanguage,
                onToggleLanguage = {
                    guestLanguage = if (guestLanguage == AppLanguage.ENGLISH) {
                        AppLanguage.MARATHI
                    } else {
                        AppLanguage.ENGLISH
                    }
                },
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
    } else {
        key(user.uid) {
            val viewModel: MainViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    addInitializer(MainViewModel::class) {
                        MainViewModel(
                            repo = BizGrowRepository(context.applicationContext),
                            aiRepo = AiRepository(),
                            externalApi = ExternalApiClient(),
                            currentUserId = user.uid,
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName ?: "BizGrow User"
                        )
                    }
                }
            )
            val language by viewModel.language.collectAsStateWithLifecycle()
            val darkMode by viewModel.darkMode.collectAsStateWithLifecycle()

            BizGrowTheme(
                darkTheme = darkMode,
                isMarathi = language == AppLanguage.MARATHI
            ) {
                BizGrowAppShell(
                    viewModel = viewModel,
                    onSignOut = {
                        signOutUser(credentialManager, scope) {
                            currentUser = null
                        }
                    }
                )
            }
        }
    }
}
