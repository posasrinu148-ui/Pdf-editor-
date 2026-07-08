package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.with
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppDatabase
import com.example.data.RecentFileRepository
import com.example.ui.PdfViewModel
import com.example.ui.PdfViewModelFactory
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: PdfViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize Database and Repository
        val database = AppDatabase.getDatabase(this)
        val repository = RecentFileRepository(database.recentFileDao())
        val factory = PdfViewModelFactory(repository)

        // Initialize ViewModel
        viewModel = ViewModelProvider(this, factory)[PdfViewModel::class.java]

        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkMode by remember { mutableStateOf(systemDark) }

            MyApplicationTheme(darkTheme = isDarkMode) {
                MainAppLayout(
                    viewModel = viewModel,
                    isDarkMode = isDarkMode,
                    onToggleTheme = { isDarkMode = !isDarkMode }
                )
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun MainAppLayout(
    viewModel: PdfViewModel,
    isDarkMode: Boolean,
    onToggleTheme: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var currentScreen by remember { mutableStateOf("home") }

    // Listen to Toast Messages from ViewModel and display in Snackbar
    LaunchedEffect(key1 = true) {
        viewModel.toastMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                fadeIn() with fadeOut()
            },
            label = "screen_navigation"
        ) { screen ->
            when (screen) {
                "home" -> {
                    HomeScreen(
                        viewModel = viewModel,
                        isDarkMode = isDarkMode,
                        onToggleTheme = onToggleTheme,
                        onNavigateToEditor = { currentScreen = "editor" },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
                "editor" -> {
                    EditorScreen(
                        viewModel = viewModel,
                        onNavigateBack = { currentScreen = "home" },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
