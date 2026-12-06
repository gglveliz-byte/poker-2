package com.pokescan.ai.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.widget.TextViewCompat
import com.pokescan.ai.R
import de.hdodenhof.circleimageview.CircleImageView
import kotlin.math.abs

/** Vistas del overlay (separado del servicio para respetar el límite de líneas). */
object OverlayViews {

    const val ACCENT = 0xFFFFCB05.toInt() // amarillo Pokémon, legible sobre el juego

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun bubble(context: Context): CircleImageView = CircleImageView(context).apply {
        setImageResource(R.drawable.ic_bubble)
        alpha = 0.85f
        borderWidth = dp(context, 2)
        borderColor = ACCENT
    }

    fun bubbleParams(context: Context): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            dp(context, 56), dp(context, 56),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(context, 8)
            y = dp(context, 160)
        }

    fun cardParams(context: Context): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            (context.resources.displayMetrics.widthPixels * 0.92f).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(context, 72)
        }

    fun spinnerCard(context: Context): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundResource(R.drawable.bg_overlay_card)
        setPadding(dp(context, 20), dp(context, 16), dp(context, 20), dp(context, 16))
        addView(ProgressBar(context).apply {
            indeterminateDrawable.setTint(ACCENT)
        }, LinearLayout.LayoutParams(dp(context, 26), dp(context, 26)))
        addView(TextView(context).apply {
            text = "Analizando jugada…"
            setTextColor(0xFFE8ECF4.toInt())
            textSize = 16f
            setPadding(dp(context, 14), 0, 0, 0)
        })
    }

    fun resultCard(context: Context, text: String): TextView = TextView(context).apply {
        this.text = text
        maxLines = 1
        gravity = Gravity.CENTER
        setTextColor(ACCENT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        setBackgroundResource(R.drawable.bg_overlay_card)
        setPadding(dp(context, 20), dp(context, 16), dp(context, 20), dp(context, 16))
        // autoSize para no truncar la recomendación (requisito)
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
            this, 12, 22, 1, TypedValue.COMPLEX_UNIT_SP
        )
    }
}

/** Arrastre + tap + long press para la burbuja (tipo Messenger). */
class BubbleTouchListener(
    private val wm: WindowManager,
    private val view: View,
    private val params: WindowManager.LayoutParams,
    private val onTap: () -> Unit,
    private val onLongPress: () -> Unit
) : View.OnTouchListener {

    private val handler = Handler(Looper.getMainLooper())
    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false
    private var longPressFired = false
    private val longPress = Runnable { longPressFired = true; onLongPress() }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(v: View, e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX; downY = e.rawY
                startX = params.x; startY = params.y
                moved = false; longPressFired = false
                handler.postDelayed(longPress, 600)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX
                val dy = e.rawY - downY
                if (abs(dx) > 10 || abs(dy) > 10) moved = true
                if (moved) {
                    handler.removeCallbacks(longPress)
                    params.x = startX + dx.toInt()
                    params.y = startY + dy.toInt()
                    runCatching { wm.updateViewLayout(view, params) }
                }
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPress)
                if (!moved && !longPressFired) onTap()
            }
            MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(longPress)
        }
        return true
    }
}
