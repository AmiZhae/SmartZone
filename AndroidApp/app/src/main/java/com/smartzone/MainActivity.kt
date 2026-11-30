package com.smartzone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartzone.data.local.SmartZoneSession
import com.smartzone.ui.navigation.MainScreen
import com.smartzone.ui.screens.login.LoginScreen
import com.smartzone.ui.theme.*
import com.smartzone.viewmodel.DashboardViewModel
import com.smartzone.viewmodel.DashboardViewModelFactory
import com.smartzone.viewmodel.LoginViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {

        super.onCreate(savedInstanceState)

        enableEdgeToEdge(

            statusBarStyle = SystemBarStyle.dark(
                android.graphics.Color.TRANSPARENT
            ),

            navigationBarStyle = SystemBarStyle.dark(
                android.graphics.Color.TRANSPARENT
            )
        )

        setContent {

            SmartZoneTheme {

                SmartZoneApp()
            }
        }
    }
}

@Composable
fun SmartZoneApp(
    loginViewModel: LoginViewModel = viewModel()
) {

    val uiState by loginViewModel.uiState
        .collectAsStateWithLifecycle()

    when {

        uiState.isRestoringSession -> {

            SessionLoadingScreen()
        }

        uiState.isAuthenticated -> {

            val session =
                loginViewModel.getActiveSession()

            if (session != null) {

                AuthenticatedApp(
                    session = session,
                    onLogout = loginViewModel::logout
                )

            } else {

                LaunchedEffect(Unit) {
                    loginViewModel.logout()
                }

                SessionLoadingScreen()
            }
        }

        else -> {

            LoginScreen(
                uiState = uiState,

                onServerUrlChange =
                    loginViewModel::updateServerUrl,

                onSecurityKeyChange =
                    loginViewModel::updateSecurityKey,

                onRememberDeviceChange =
                    loginViewModel::updateRememberDevice,

                onLogin = loginViewModel::login
            )
        }
    }
}

@Composable
private fun AuthenticatedApp(
    session: SmartZoneSession,
    onLogout: () -> Unit
) {

    val sessionOwner = remember(session) {

        object : ViewModelStoreOwner {

            override val viewModelStore =
                ViewModelStore()
        }
    }

    DisposableEffect(sessionOwner) {

        onDispose {

            sessionOwner.viewModelStore.clear()
        }
    }

    val dashboardViewModel: DashboardViewModel =
        viewModel(

            viewModelStoreOwner = sessionOwner,

            factory = DashboardViewModelFactory(
                session
            )
        )

    MainScreen(
        session = session,
        dashboardViewModel = dashboardViewModel,
        onLogout = onLogout
    )
}

@Composable
fun SessionLoadingScreen() {

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = SmartZoneBackground
    ) {

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {

            Column(
                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {

                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = SmartZonePrimary,
                    modifier = Modifier.size(72.dp)
                )

                Spacer(Modifier.height(24.dp))

                Text(
                    text = "SmartZone AI",
                    color = SmartZoneTextPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(30.dp))

                CircularProgressIndicator(
                    modifier = Modifier.size(30.dp),
                    color = SmartZonePrimary,
                    strokeWidth = 3.dp
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Verifying secure session...",
                    color = SmartZoneTextSecondary,
                    fontSize = 13.sp
                )
            }
        }
    }
}