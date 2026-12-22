package com.osudroid.cheats

import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.preference.PreferenceManager
import com.osudroid.license.LicenseManager
import com.osudroid.resources.R.string
import ru.nsu.ccfit.zuev.osu.Config
import ru.nsu.ccfit.zuev.osuplus.R
import java.util.Locale
import kotlin.math.min

/**
 * Draggable system overlay containing quick controls for the Arc cheats. It is only shown while a
 * valid license key is active and the overlay permission has been granted.
 */
object ArcFloatingMenu {

    private val mainHandler = Handler(Looper.getMainLooper())

    private var appContext: Context? = null
    private var windowManager: WindowManager? = null
    private var preferences: SharedPreferences? = null
    private var launcherView: View? = null
    private var launcherParams: WindowManager.LayoutParams? = null
    private var panelView: View? = null

    @JvmStatic
    fun update(context: Context, enabled: Boolean) {
        val app = context.applicationContext
        mainHandler.post {
            val allowed = enabled && LicenseManager.isLicensed(app) && Settings.canDrawOverlays(app)
            if (allowed) {
                attach(app)
            } else {
                detach()
            }
        }
    }

    @JvmStatic
    fun hide() {
        mainHandler.post { detach() }
    }

    private fun attach(app: Context) {
        if (launcherView != null) {
            return
        }

        val wm = app.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val themed = ContextThemeWrapper(app, R.style.AppTheme)

        appContext = app
        windowManager = wm
        preferences = PreferenceManager.getDefaultSharedPreferences(app)

        val launcherSize = dp(themed, 52)
        val launcher = TextView(themed).apply {
            text = "ARC"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            background = rounded(0xE6F37373.toInt(), launcherSize / 2f, 0x99FFFFFF.toInt(), dp(themed, 1))
            elevation = dp(themed, 6).toFloat()
            contentDescription = "Arc Cheats"
        }

        val lp = WindowManager.LayoutParams(
            launcherSize,
            launcherSize,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(themed, 14)
            y = dp(themed, 72)
        }

        val touchSlop = ViewConfiguration.get(themed).scaledTouchSlop
        launcher.setOnTouchListener(object : View.OnTouchListener {
            private var downRawX = 0f
            private var downRawY = 0f
            private var startX = 0
            private var startY = 0
            private var dragging = false

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = event.rawX
                        downRawY = event.rawY
                        startX = lp.x
                        startY = lp.y
                        dragging = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - downRawX
                        val dy = event.rawY - downRawY
                        if (!dragging && (kotlin.math.abs(dx) > touchSlop || kotlin.math.abs(dy) > touchSlop)) {
                            dragging = true
                        }
                        if (dragging) {
                            lp.x = startX + dx.toInt()
                            lp.y = startY + dy.toInt()
                            try {
                                wm.updateViewLayout(v, lp)
                            } catch (_: Exception) {
                            }
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!dragging) {
                            togglePanel(themed)
                        }
                        return true
                    }
                    MotionEvent.ACTION_CANCEL -> return true
                }
                return false
            }
        })

        try {
            wm.addView(launcher, lp)
            launcherView = launcher
            launcherParams = lp
        } catch (_: Exception) {
            detach()
        }
    }

    private fun detach() {
        detachPanel()
        val launcher = launcherView
        val wm = windowManager
        if (launcher != null && wm != null) {
            try {
                wm.removeView(launcher)
            } catch (_: Exception) {
            }
        }
        launcherView = null
        launcherParams = null
        if (launcher == null) {
            appContext = null
            windowManager = null
            preferences = null
        }
    }

    private fun detachPanel() {
        val panel = panelView
        val wm = windowManager
        if (panel != null && wm != null) {
            try {
                wm.removeView(panel)
            } catch (_: Exception) {
            }
        }
        panelView = null
    }

    private fun togglePanel(context: Context) {
        if (panelView != null) {
            detachPanel()
        } else {
            showPanel(context)
        }
    }

    private fun showPanel(context: Context) {
        val wm = windowManager ?: return
        val prefs = preferences ?: return
        val app = appContext ?: return

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xF2161622.toInt(), dp(context, 14).toFloat(), 0x66363653.toInt(), dp(context, 1))
            setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
        }

        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(context).apply {
            text = context.getString(string.arc_floating_title)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        titleRow.addView(TextView(context).apply {
            text = context.getString(string.arc_floating_key_valid)
            setTextColor(Color.rgb(124, 252, 154))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(context, 6), 0, dp(context, 6), 0)
        })
        val close = TextView(context).apply {
            text = "×"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            gravity = Gravity.CENTER
            setPadding(dp(context, 10), 0, dp(context, 10), 0)
            setOnClickListener { detachPanel() }
        }
        titleRow.addView(close)
        root.addView(titleRow)

        val scroll = ScrollView(context)
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(context, 4), 0, dp(context, 4))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        addAimAssistControl(context, content, prefs)
        addSeekControl(context, content, prefs, "Aim Correction", "cheatAimCorrectionStrength", 0, 100, 0) { "$it%" }
        addToggleControl(context, content, prefs, "Relax Hack", "cheatRelaxHack")
        addToggleControl(context, content, prefs, "Timewarp", "cheatTimewarpEnabled")
        addSeekControl(context, content, prefs, "Timewarp Speed", "cheatTimewarpValue", 50, 300, 100) {
            String.format(Locale.US, "%.2fx", it / 100f)
        }
        addToggleControl(context, content, prefs, "AR Changer", "cheatArChangerEnabled")
        addSeekControl(context, content, prefs, "AR Override", "cheatArChangerValue", 0, 1100, 500) {
            String.format(Locale.US, "%.2f", it / 100f)
        }
        addToggleControl(context, content, prefs, "CS Changer", "cheatCsChangerEnabled")
        addSeekControl(context, content, prefs, "CS Override", "cheatCsChangerValue", 0, 1100, 400) {
            String.format(Locale.US, "%.2f", it / 100f)
        }
        addToggleControl(context, content, prefs, "HD Remover", "cheatHdRemover")
        addToggleControl(context, content, prefs, "FL Remover", "cheatFlRemover")

        val metrics = app.resources.displayMetrics
        val width = min(dp(context, 390), (metrics.widthPixels * 0.86f).toInt())
        val height = min(dp(context, 450), (metrics.heightPixels * 0.84f).toInt())
        val lp = WindowManager.LayoutParams(
            width,
            height,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        try {
            wm.addView(root, lp)
            panelView = root
        } catch (_: Exception) {
            panelView = null
        }
    }

    private fun addAimAssistControl(context: Context, parent: LinearLayout, prefs: SharedPreferences) {
        val button = actionButton(context)
        fun refresh() {
            val mode = prefs.getString("cheatAimAssist", "off") ?: "off"
            button.text = context.getString(string.arc_floating_aim_assist) + ": " + when (mode) {
                "v1" -> "V1"
                "v2" -> "V2"
                "v3" -> "V3"
                else -> "Off"
            }
        }
        refresh()
        button.setOnClickListener {
            val current = prefs.getString("cheatAimAssist", "off") ?: "off"
            val next = when (current) {
                "off" -> "v1"
                "v1" -> "v2"
                "v2" -> "v3"
                else -> "off"
            }
            prefs.edit().putString("cheatAimAssist", next).apply()
            Config.reloadCheatConfig(appContext)
            refresh()
        }
        parent.addView(button)
    }

    private fun addToggleControl(
        context: Context,
        parent: LinearLayout,
        prefs: SharedPreferences,
        label: String,
        key: String
    ) {
        val checkBox = CheckBox(context).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            buttonTintList = ColorStateList.valueOf(Color.parseColor("#F37373"))
            isChecked = prefs.getBoolean(key, false)
            setPadding(0, dp(context, 2), 0, dp(context, 2))
        }
        checkBox.setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
            prefs.edit().putBoolean(key, checked).apply()
            Config.reloadCheatConfig(appContext)
        }
        parent.addView(checkBox)
    }

    private fun addSeekControl(
        context: Context,
        parent: LinearLayout,
        prefs: SharedPreferences,
        label: String,
        key: String,
        minValue: Int,
        maxValue: Int,
        defaultValue: Int,
        formatter: (Int) -> String
    ) {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(context, 4), 0, dp(context, 2))
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val labelView = TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val valueView = TextView(context).apply {
            setTextColor(Color.rgb(178, 178, 204))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        header.addView(labelView)
        header.addView(valueView)

        val initial = prefs.getInt(key, defaultValue).coerceIn(minValue, maxValue)
        val seekBar = SeekBar(context).apply {
            max = maxValue - minValue
            progress = initial - minValue
        }
        valueView.text = formatter(initial)
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = minValue + progress
                valueView.text = formatter(value)
                if (fromUser) {
                    prefs.edit().putInt(key, value).apply()
                    Config.reloadCheatConfig(appContext)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        row.addView(header)
        row.addView(seekBar)
        parent.addView(row)
    }

    private fun actionButton(context: Context): TextView = TextView(context).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        gravity = Gravity.CENTER_VERTICAL
        background = rounded(0xFF363653.toInt(), dp(context, 8).toFloat())
        setPadding(dp(context, 10), dp(context, 9), dp(context, 10), dp(context, 9))
        isClickable = true
        isFocusable = true
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun rounded(color: Int, radius: Float, strokeColor: Int? = null, strokeWidth: Int = 0): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(color)
            if (strokeColor != null && strokeWidth > 0) {
                setStroke(strokeWidth, strokeColor)
            }
        }
    }

    private fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
