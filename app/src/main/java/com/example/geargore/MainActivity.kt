package com.example.geargore

import android.content.ClipData
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.view.ContentInfoCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.geargore.ui.screens.TicketDetailScreen
import com.example.geargore.ui.screens.TicketListScreen
import com.example.geargore.ui.theme.GearGoreTheme
import com.example.geargore.ui.theme.screens.TicketFormScreen
import com.example.geargore.viewmodel.TicketViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ViewCompat.setOnReceiveContentListener(
            window.decorView,
            arrayOf("image/*", "video/*", "application/*")
        ) { _, payload ->
            val split = payload.partition { item: ClipData.Item ->
                item.uri == null && item.intent == null
            }
            split.first
        }
        enableEdgeToEdge()
        setContent {
            val ticketViewModel: TicketViewModel = viewModel()
            val savedDark by ticketViewModel.darkThemePreference.collectAsState()
            val isDark = savedDark ?: isSystemInDarkTheme()

            GearGoreTheme(darkTheme = isDark) {
                GearGoreApp(
                    ticketViewModel = ticketViewModel,
                    isDark = isDark,
                    onToggleDark = { ticketViewModel.toggleDarkTheme(isDark) }
                )
            }
        }
    }
}

@Composable
fun GearGoreApp(
    ticketViewModel: TicketViewModel = viewModel(),
    isDark: Boolean = false,
    onToggleDark: () -> Unit = {}
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val actionMessage by ticketViewModel.actionMessage.collectAsState()

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            ticketViewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = "list"
            ) {
                composable("list") {
                    TicketListScreen(
                        viewModel = ticketViewModel,
                        isDark = isDark,
                        onToggleDark = onToggleDark,
                        onOpenDetail = { ticketId ->
                            navController.navigate("detail/$ticketId")
                        },
                        onCreateNew = {
                            navController.navigate("form")
                        }
                    )
                }

                composable(
                    route = "detail/{ticketId}",
                    arguments = listOf(navArgument("ticketId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val ticketId = backStackEntry.arguments?.getString("ticketId") ?: return@composable
                    TicketDetailScreen(
                        ticketId = ticketId,
                        viewModel = ticketViewModel,
                        onBack = { navController.popBackStack() },
                        onEditDraft = { draftId ->
                            navController.navigate("form?ticketId=$draftId")
                        }
                    )
                }

                composable(
                    route = "form?ticketId={ticketId}",
                    arguments = listOf(
                        navArgument("ticketId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { backStackEntry ->
                    val ticketId = backStackEntry.arguments?.getString("ticketId")
                    TicketFormScreen(
                        ticketId = ticketId,
                        viewModel = ticketViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}