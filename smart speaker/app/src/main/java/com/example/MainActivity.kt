package com.example

import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.SpeakerControllerHolder
import com.example.firebase.SpeakerCloudRepository
import com.example.firebase.authStateFlow
import com.example.model.AppLanguage
import com.example.ui.MainScreen
import com.example.ui.SpeakerViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.SmartSpeakerTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.analytics
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseApp.getApps(this).isNotEmpty()) {
            Firebase.analytics
        }
        volumeControlStream = AudioManager.STREAM_MUSIC
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            SmartSpeakerTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var authLanguage by remember { mutableStateOf(AppLanguage.BENGALI) }

    AnimatedContent(
        targetState = currentUser,
        contentKey = { it?.uid },
        transitionSpec = {
            val enteringStudio = targetState != null
            val enter = fadeIn(tween(340)) +
                scaleIn(
                    initialScale = if (enteringStudio) 0.94f else 0.97f,
                    animationSpec = ExpressiveMotion.SpatialDefault
                ) +
                slideInVertically(
                    animationSpec = tween(380, easing = ExpressiveMotion.EmphasizedEasing),
                    initialOffsetY = { if (enteringStudio) it / 16 else -it / 16 }
                )
            val exit = fadeOut(tween(220)) +
                scaleOut(
                    targetScale = if (enteringStudio) 1.03f else 0.95f,
                    animationSpec = tween(220)
                ) +
                slideOutVertically(
                    animationSpec = tween(220, easing = ExpressiveMotion.EmphasizedEasing),
                    targetOffsetY = { if (enteringStudio) -it / 18 else it / 18 }
                )
            ContentTransform(enter, exit)
        },
        label = "rootAuthTransition"
    ) { user ->
        if (user == null) {
            AuthScreen(
                language = authLanguage,
                onToggleLanguage = {
                    authLanguage = if (authLanguage == AppLanguage.BENGALI) {
                        AppLanguage.ENGLISH
                    } else {
                        AppLanguage.BENGALI
                    }
                },
                onAuthSuccess = {}
            )
        } else {
            val uid = user.uid
            key(uid) {
                val speakerViewModel: SpeakerViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            val cloudRepository = SpeakerCloudRepository(db, auth)
                            val holder = SpeakerControllerHolder.getInstance(app)
                            SpeakerViewModel(
                                appContext = app,
                                holder = holder,
                                cloudRepository = cloudRepository,
                                currentUserId = uid,
                                userDisplayName = user.displayName,
                                userEmail = user.email
                            )
                        }
                    }
                )
                MainScreen(viewModel = speakerViewModel)
            }
        }
    }
}
