package com.pokescan.ai.ui.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.pokescan.ai.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

data class AuthUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _user = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val user = _user.asStateFlow()
    private val _ui = MutableStateFlow(AuthUiState())
    val ui = _ui.asStateFlow()

    private val listener = FirebaseAuth.AuthStateListener { _user.value = it.currentUser }

    init { auth.addAuthStateListener(listener) }
    override fun onCleared() { auth.removeAuthStateListener(listener) }

    fun login(email: String, password: String) = runAuth {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    fun register(email: String, password: String) = runAuth {
        auth.createUserWithEmailAndPassword(email.trim(), password).await()
    }

    fun resetPassword(email: String) {
        if (email.isBlank()) { _ui.value = AuthUiState(error = "Ingresa tu email"); return }
        viewModelScope.launch {
            _ui.value = AuthUiState(loading = true)
            _ui.value = runCatching { auth.sendPasswordResetEmail(email.trim()).await() }.fold(
                { AuthUiState(message = "Email de recuperación enviado a ${email.trim()}") },
                { AuthUiState(error = it.toAuthMessage()) }
            )
        }
    }

    // Credential Manager requiere contexto de Activity, no Application
    fun googleSignIn(activityContext: Context) {
        viewModelScope.launch {
            _ui.value = AuthUiState(loading = true)
            _ui.value = runCatching {
                val option = GetSignInWithGoogleOption
                    .Builder(appContext.getString(R.string.default_web_client_id)).build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val result = CredentialManager.create(activityContext)
                    .getCredential(activityContext, request)
                val token = GoogleIdTokenCredential.createFrom(result.credential.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
            }.fold({ AuthUiState() }, { AuthUiState(error = it.toAuthMessage()) })
        }
    }

    fun clearMessages() { _ui.value = AuthUiState() }

    private fun runAuth(block: suspend () -> Unit) {
        if (_ui.value.loading) return
        viewModelScope.launch {
            _ui.value = AuthUiState(loading = true)
            _ui.value = runCatching { block() }
                .fold({ AuthUiState() }, { AuthUiState(error = it.toAuthMessage()) })
        }
    }

    private fun Throwable.toAuthMessage(): String = when (this) {
        is FirebaseAuthInvalidUserException -> "No existe una cuenta con ese email"
        is FirebaseAuthInvalidCredentialsException -> "Email o contraseña incorrectos"
        is FirebaseAuthUserCollisionException -> "Ese email ya está registrado"
        is FirebaseAuthWeakPasswordException -> "La contraseña debe tener al menos 6 caracteres"
        else -> localizedMessage ?: "Error de autenticación"
    }
}
