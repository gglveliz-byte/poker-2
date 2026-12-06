package com.pokescan.ai.ui.panel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.pokescan.ai.BuildConfig
import com.pokescan.ai.R
import com.pokescan.ai.ai.AiRepository
import com.pokescan.ai.data.*
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlin.math.max

@HiltViewModel
class PanelViewModel @Inject constructor(
    private val prefs: UserPreferences,
    private val local: LocalPreferences,
    private val ai: AiRepository,
    @ApplicationContext private val context: Context,
    val overlay: OverlayState
) : ViewModel() {
    private val uid = if (BuildConfig.LOCAL_MODE) "local" else checkNotNull(FirebaseAuth.getInstance().uid)
    val busy = MutableStateFlow(false)
    val sheet = MutableStateFlow(false)
    val answer = MutableStateFlow<String?>(null)
    init { reload() }

    private fun current() = BuildConfig.LOCAL_MODE || FirebaseAuth.getInstance().uid == uid

    fun clearAnswer() { answer.value = null }

    fun analyze(uri: Uri) {
        if (busy.value) return
        val config = overlay.settings.value
        if (config == null) {
            overlay.notice.value = "Abre Configuración y guarda el modelo primero."
            return
        }
        busy.value = true
        viewModelScope.launch {
            try {
                val jpeg = withContext(Dispatchers.IO) { loadJpeg(uri) }
                val move = ai.ask(jpeg, config, fresh = true)
                if (move == context.getString(R.string.fallback)) {
                    overlay.notice.value = "No se pudo analizar la captura. Comprueba que se vea la mesa y que el servidor esté encendido."
                } else {
                    answer.value = move
                }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                overlay.notice.value = "No se pudo leer esa imagen. Prueba con otra captura."
            } finally { busy.value = false }
        }
    }

    private fun loadJpeg(uri: Uri): ByteArray {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > 1536) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        var bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("imagen vacía")
        try {
            val out = ByteArrayOutputStream()
            while (true) {
                out.reset()
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 60, out))
                if (out.size() < 400000) return out.toByteArray()
                val old = bitmap
                bitmap = Bitmap.createScaledBitmap(old, max(1, old.width * 4 / 5), max(1, old.height * 4 / 5), true)
                old.recycle()
            }
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    fun reload() {
        busy.value = true
        viewModelScope.launch {
            try {
                val value = withTimeout(9000) {
                    if (BuildConfig.LOCAL_MODE) local.read() else prefs.read(uid)
                }
                if (current()) overlay.settings.value = value
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (current()) {
                    overlay.settings.value = null
                    overlay.notice.value = if (BuildConfig.LOCAL_MODE)
                        "No se pudo cargar la configuración local."
                    else "No se pudo cargar la configuración. Revisa Firestore y la conexión."
                }
            } finally { busy.value = false }
        }
    }

    fun save(value: Settings) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            try {
                withTimeout(10000) {
                    if (BuildConfig.LOCAL_MODE) local.save(value) else prefs.save(uid, value)
                }
                if (current()) {
                    overlay.settings.value = value
                    sheet.value = false
                }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                overlay.notice.value = if (BuildConfig.LOCAL_MODE)
                    "No se pudo guardar la configuración local."
                else "Error al guardar. Revisa la conexión y las reglas de Firestore."
            } finally { busy.value = false }
        }
    }
}
