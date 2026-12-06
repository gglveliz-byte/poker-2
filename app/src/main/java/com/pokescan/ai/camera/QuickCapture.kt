package com.pokescan.ai.camera

import android.content.Context
import android.graphics.*
import android.hardware.display.DisplayManager
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.*
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

class QuickCapture(
    context: Context,
    private val projection: MediaProjection,
    stopped: () -> Unit
) : AutoCloseable {
    private val handler = Handler(Looper.getMainLooper())
    private val callback = object : MediaProjection.Callback() {
        override fun onStop() = stopped()
        override fun onCapturedContentResize(width: Int, height: Int) {
            if (width > 0 && height > 0) dimensions = size(width, height)
        }
    }
    private val wm = context.getSystemService(WindowManager::class.java)!!
    private val dpi = context.resources.displayMetrics.densityDpi
    private var dimensions = screen()
    private var closed = false
    private val display = projection.run {
        registerCallback(callback, handler)
        createVirtualDisplay("PokerScan", dimensions.x, dimensions.y, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, null, null, handler)
    }

    @Suppress("DEPRECATION")
    private fun screen(): Point {
        if (Build.VERSION.SDK_INT >= 30) {
            val bounds = wm.maximumWindowMetrics.bounds
            return size(bounds.width(), bounds.height())
        }
        val m = DisplayMetrics()
        wm.defaultDisplay.getRealMetrics(m)
        return size(m.widthPixels, m.heightPixels)
    }

    private fun size(w: Int, h: Int): Point {
        val scale = minOf(1.0, 1536.0 / max(w, h))
        return Point((w * scale).roundToInt().coerceAtLeast(1), (h * scale).roundToInt().coerceAtLeast(1))
    }

    // Una sesión y un solo VirtualDisplay. Solo se conecta una superficie al pulsar.
    suspend fun capture(): ByteArray = withContext(Dispatchers.Main.immediate) {
        check(!closed)
        val (w, h) = (if (Build.VERSION.SDK_INT >= 34) dimensions else screen()).let { it.x to it.y }
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        val frame = CompletableDeferred<Image>()
        var image: Image? = null
        try {
            reader.setOnImageAvailableListener({ src ->
                if (!frame.isCompleted && !closed) {
                    runCatching { src.acquireLatestImage() }.getOrNull()?.let {
                        image = it
                        frame.complete(it)
                    }
                }
            }, handler)
            display.resize(w, h, dpi)
            display.surface = reader.surface
            val shot = withTimeout(1400) { frame.await() }
            withContext(Dispatchers.Default) { encode(shot) }
        } finally {
            frame.cancel()
            reader.setOnImageAvailableListener(null, null)
            if (!closed) runCatching { display.surface = null }
            image?.close()
            reader.close()
        }
    }

    private fun encode(image: Image): ByteArray {
        val plane = image.planes.first()
        val w = image.width
        val h = image.height
        val stride = plane.rowStride / plane.pixelStride
        val padded = Bitmap.createBitmap(stride, h, Bitmap.Config.ARGB_8888)
        val bytes = plane.buffer
        if (bytes.remaining() >= padded.byteCount) padded.copyPixelsFromBuffer(bytes)
        else {
            val copy = java.nio.ByteBuffer.allocateDirect(padded.byteCount)
            copy.put(bytes)
            copy.rewind()
            padded.copyPixelsFromBuffer(copy)
        }
        var bitmap = Bitmap.createBitmap(padded, 0, 0, w, h)
        if (bitmap !== padded) padded.recycle()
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
        } finally { bitmap.recycle() }
    }

    override fun close() {
        if (closed) return
        closed = true
        projection.unregisterCallback(callback)
        display.release()
        projection.stop()
    }
}
