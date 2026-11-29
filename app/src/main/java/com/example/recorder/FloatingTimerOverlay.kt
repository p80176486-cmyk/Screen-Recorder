package com.example.recorder

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.FormatUtils
import kotlin.math.abs

/**
 * System-wide floating timer pill drawn via [WindowManager] during active recording.
 * Displays live clip duration, recording/paused indicator, drag-to-reposition,
 * and collapsible Pause/Resume & Stop controls.
 */
class FloatingTimerOverlay(private val context: Context) {

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private var rootView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var statusDot: View? = null
    private var timerText: TextView? = null
    private var controlsContainer: LinearLayout? = null
    private var pauseButton: ImageButton? = null
    private var dotDrawable: GradientDrawable? = null

    private var controlsExpanded = true
    private var pulseTick = 0

    companion object {
        fun canDrawOverlay(context: Context): Boolean {
            return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        }
    }

    val isShowing: Boolean
        get() = rootView != null

    @SuppressLint("ClickableViewAccessibility")
    fun show(
        onTogglePause: () -> Unit,
        onStop: () -> Unit,
    ): Boolean {
        if (!canDrawOverlay(context)) return false
        if (rootView != null) return true

        val dm = context.resources.displayMetrics
        val density = dm.density
        fun dp(value: Int): Int = (value * density).toInt()

        val monoFont = runCatching {
            ResourcesCompat.getFont(context, R.font.jetbrains_mono)
        }.getOrNull() ?: Typeface.MONOSPACE

        val pillBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(28).toFloat()
            setColor(0xF5FFFFFF.toInt())
            setStroke(dp(1), 0xFFE3E8F3.toInt())
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg
            elevation = dp(8).toFloat()
            setPadding(dp(12), dp(6), dp(8), dp(6))
        }

        val dotBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFFFF3B5C.toInt())
        }
        dotDrawable = dotBg

        val dot = View(context).apply {
            background = dotBg
            layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                marginEnd = dp(8)
            }
        }
        statusDot = dot
        root.addView(dot)

        val timeView = TextView(context).apply {
            text = "00:00"
            setTextColor(0xFF0F172A.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create(monoFont, Typeface.BOLD)
            includeFontPadding = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = dp(6)
            }
        }
        timerText = timeView
        root.addView(timeView)

        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = if (controlsExpanded) View.VISIBLE else View.GONE
        }

        val pauseBtnBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF3B5BDB.toInt())
        }
        val pauseBtn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_overlay_pause)
            background = pauseBtnBg
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            contentDescription = "Pause recording"
            setPadding(dp(7), dp(7), dp(7), dp(7))
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                marginStart = dp(4)
                marginEnd = dp(6)
            }
            setOnClickListener { onTogglePause() }
        }
        pauseButton = pauseBtn
        controlsRow.addView(pauseBtn)

        val stopBtnBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFFFF3B5C.toInt())
        }
        val stopBtn = ImageButton(context).apply {
            setImageResource(R.drawable.ic_overlay_stop)
            background = stopBtnBg
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            contentDescription = "Stop and save recording"
            setPadding(dp(7), dp(7), dp(7), dp(7))
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            setOnClickListener { onStop() }
        }
        controlsRow.addView(stopBtn)

        controlsContainer = controlsRow
        root.addView(controlsRow)

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(96)
        }

        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var isDragging = false

        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val maxX = (dm.widthPixels - root.width).coerceAtLeast(0)
                        val maxY = (dm.heightPixels - root.height).coerceAtLeast(0)
                        params.x = (startX + dx).coerceIn(0, maxX)
                        params.y = (startY + dy).coerceIn(dp(24), maxY)
                        runCatching { windowManager.updateViewLayout(root, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        controlsExpanded = !controlsExpanded
                        controlsContainer?.visibility =
                            if (controlsExpanded) View.VISIBLE else View.GONE
                    }
                    true
                }
                else -> false
            }
        }

        return try {
            windowManager.addView(root, params)
            rootView = root
            layoutParams = params
            true
        } catch (_: Exception) {
            rootView = null
            layoutParams = null
            false
        }
    }

    fun update(elapsedMs: Long, isPaused: Boolean) {
        val view = rootView ?: return
        timerText?.text = FormatUtils.formatDuration(elapsedMs)
        if (isPaused) {
            dotDrawable?.setColor(0xFFF59F00.toInt())
            statusDot?.alpha = 1f
            pauseButton?.setImageResource(R.drawable.ic_overlay_play)
            pauseButton?.contentDescription = "Resume recording"
            timerText?.setTextColor(0xFF52607A.toInt())
        } else {
            pulseTick = (pulseTick + 1) % 4
            dotDrawable?.setColor(0xFFFF3B5C.toInt())
            statusDot?.alpha = if (pulseTick < 2) 1f else 0.4f
            pauseButton?.setImageResource(R.drawable.ic_overlay_pause)
            pauseButton?.contentDescription = "Pause recording"
            timerText?.setTextColor(Color.parseColor("#0F172A"))
        }
        val params = layoutParams
        if (params != null && view.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }

    fun dismiss() {
        val view = rootView ?: return
        rootView = null
        layoutParams = null
        statusDot = null
        timerText = null
        controlsContainer = null
        pauseButton = null
        dotDrawable = null
        runCatching {
            if (view.isAttachedToWindow) {
                windowManager.removeViewImmediate(view)
            } else {
                windowManager.removeView(view)
            }
        }
    }
}
