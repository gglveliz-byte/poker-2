package com.pokescan.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pokescan.ai.ui.auth.AuthViewModel
import com.pokescan.ai.ui.auth.LoginScreen
import com.pokescan.ai.ui.panel.PanelScreen
import com.pokescan.ai.ui.theme.PokeScanTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PokeScanTheme {
                val authViewModel: AuthViewModel = hiltViewModel()
                val user by authViewModel.user.collectAsStateWithLifecycle()
                if (user == null) LoginScreen(authViewModel) else PanelScreen()
            }
        }
    }
}
