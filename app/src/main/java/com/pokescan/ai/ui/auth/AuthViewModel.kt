package com.pokescan.ai.ui.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.*
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.*
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.*
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

data class Session(val user: FirebaseUser? = null, val busy: Boolean = false, val notice: String? = null)

@HiltViewModel
class AuthViewModel @Inject constructor(@ApplicationContext context: Context) : ViewModel() {
    private val auth = FirebaseApp.getApps(context).firstOrNull()?.let { FirebaseAuth.getInstance(it) }
    private val state = MutableStateFlow(Session(auth?.currentUser,
        notice = if (auth == null) "Configura Firebase con google-services.json y recompila." else null))
    val session = state.asStateFlow()
    private val listener = FirebaseAuth.AuthStateListener { provider ->
        state.update { it.copy(user = provider.currentUser) }
    }

    init { auth?.addAuthStateListener(listener) }
    override fun onCleared() { auth?.removeAuthStateListener(listener) }
    fun dismiss() { state.update { it.copy(notice = null) } }

    private fun execute(block: suspend FirebaseAuth.() -> String?) {
        if (state.value.busy) return
        state.update { it.copy(busy = true, notice = null) }
        viewModelScope.launch {
            val message = try {
                auth?.let { block(it) } ?: if (auth == null) "Falta configurar Firebase." else null
            } catch (e: CancellationException) {
                throw e
            } catch (_: GetCredentialCancellationException) {
                null
            } catch (_: FirebaseAuthWeakPasswordException) {
                "La contraseña no cumple los requisitos."
            } catch (_: FirebaseAuthUserCollisionException) {
                "Este correo ya está registrado."
            } catch (_: FirebaseAuthInvalidCredentialsException) {
                "Revisa tus credenciales."
            } catch (_: Exception) {
                "No se pudo completar la solicitud. Revisa la conexión y la cuenta."
            }
            state.value = Session(auth?.currentUser, notice = message)
        }
    }

    fun email(email: String, password: String, register: Boolean) = execute {
        if (register) createUserWithEmailAndPassword(email.trim(), password).await()
        else signInWithEmailAndPassword(email.trim(), password).await()
        null
    }

    fun reset(email: String) = execute {
        sendPasswordResetEmail(email.trim()).await()
        "Revisa tu correo para restablecer la contraseña."
    }

    fun google(activity: Activity) = execute {
        val res = activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName)
        if (res == 0) return@execute "Activa Google en Firebase y actualiza google-services.json."
        val option = GetSignInWithGoogleOption.Builder(activity.getString(res)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val result = CredentialManager.create(activity).getCredential(activity, request)
        val token = GoogleIdTokenCredential.createFrom(result.credential.data).idToken
        signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        null
    }

    fun logout() {
        auth?.signOut()
        state.value = Session()
    }
}
