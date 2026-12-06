package com.pokescan.ai.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

/**
 * Captura rápida CameraX sin PreviewView: bind → takePicture → unbind.
 * Comprime a JPEG 60% y reduce dimensiones hasta quedar bajo 400KB.
 */
object QuickCapture {

    private const val MAX_BYTES = 400 * 1024
    private const val JPEG_QUALITY = 60
    private const val MAX_DIM = 1024

    suspend fun capture(context: Context, owner: LifecycleOwner): ByteArray =
        withContext(Dispatchers.Main) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED
            ) throw SecurityException("Permiso CAMERA no concedido")

            val provider = ProcessCameraProvider.getInstance(context).await(context)
            val imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setTargetResolution(Size(1280, 720))
                .build()
            provider.unbindAll()
            provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, imageCapture)
            try {
                val raw = takePicture(context, imageCapture)
                withContext(Dispatchers.Default) { compress(raw) }
            } finally {
                provider.unbindAll()
            }
        }

    private suspend fun takePicture(context: Context, capture: ImageCapture): ByteArray =
        suspendCancellableCoroutine { cont ->
            capture.takePicture(
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val buffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining()).also { buffer.get(it) }
                        image.close()
                        cont.resume(bytes)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        cont.resumeWithException(exception)
                    }
                }
            )
        }

    private fun compress(raw: ByteArray): ByteArray {
        var bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return raw
        bitmap = scaled(bitmap, MAX_DIM)
        var out = jpeg(bitmap)
        // JPEG 60% fijo (requisito de latencia); si aún pesa, reducimos dimensiones
        var dim = MAX_DIM
        while (out.size > MAX_BYTES && dim > 480) {
            dim = (dim * 0.75f).toInt()
            bitmap = scaled(bitmap, dim)
            out = jpeg(bitmap)
        }
        return out
    }

    private fun scaled(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest
        return Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt(), true
        )
    }

    private fun jpeg(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().use {
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
        it.toByteArray()
    }

    private suspend fun <T> ListenableFuture<T>.await(context: Context): T =
        suspendCancellableCoroutine { cont ->
            addListener({
                runCatching { cont.resume(get()) }
                    .onFailure { cont.resumeWithException(it) }
            }, ContextCompat.getMainExecutor(context))
        }
}
