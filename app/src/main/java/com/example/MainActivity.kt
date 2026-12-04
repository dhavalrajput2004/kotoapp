package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.KotoAudioEngine
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.KotoFirestoreRepository
import com.example.ui.KotoAuthScreen
import com.example.ui.KotoChatScreen
import com.example.viewmodel.KotoChatViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KotoAppNavigation()
        }
    }
}

@Composable
fun KotoAppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        KotoAuthScreen(onAuthSuccess = {})
    } else {
        val currentUserId = user.uid
        key(currentUserId) {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }

            val chatViewModel: KotoChatViewModel = viewModel(
                key = currentUserId,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        KotoChatViewModel(
                            repository = KotoFirestoreRepository(db = db),
                            currentUserId = currentUserId,
                            audioEngine = KotoAudioEngine(app)
                        )
                    }
                }
            )

            KotoChatScreen(
                viewModel = chatViewModel,
                onSignOutRequested = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onBeforeSignOut = {
                            chatViewModel.stopAllBeforeSignOut()
                        }
                    )
                }
            )
        }
    }
}
