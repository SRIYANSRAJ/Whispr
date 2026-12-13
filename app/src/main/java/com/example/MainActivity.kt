package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.service.WhisprGraph
import com.example.ui.WhisprAppShell
import com.example.ui.WhisprViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.theme.WhisprAccent
import com.example.ui.theme.WhisprTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val coordinator = WhisprGraph.coordinator(applicationContext)

        setContent {
            WhisprTheme {
                val currentUser by Firebase.auth.authStateFlow()
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

                val scope = rememberCoroutineScope()
                val credentialManager = remember(this) { CredentialManager.create(this) }
                var checkingAutoSignIn by remember { mutableStateOf(currentUser == null) }

                LaunchedEffect(Unit) {
                    if (currentUser == null) {
                        attemptAutoSignIn(
                            context = this@MainActivity,
                            credentialManager = credentialManager,
                            scope = scope,
                            onAuthSuccess = { checkingAutoSignIn = false },
                            onUnauthenticated = { checkingAutoSignIn = false },
                        )
                    } else {
                        checkingAutoSignIn = false
                    }
                }

                when {
                    checkingAutoSignIn && currentUser == null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = WhisprAccent)
                        }
                    }
                    currentUser == null -> {
                        AuthScreen(onAuthSuccess = { checkingAutoSignIn = false })
                    }
                    else -> {
                        val user = currentUser!!
                        key(user.uid) {
                            val vm: WhisprViewModel = viewModel(
                                key = user.uid,
                                factory = viewModelFactory {
                                    initializer {
                                        WhisprViewModel(
                                            coordinator = coordinator,
                                            currentUserId = user.uid,
                                        )
                                    }
                                }
                            )
                            WhisprAppShell(
                                viewModel = vm,
                                userEmail = user.email,
                                userDisplayName = user.displayName,
                            )
                        }
                    }
                }
            }
        }
    }
}
