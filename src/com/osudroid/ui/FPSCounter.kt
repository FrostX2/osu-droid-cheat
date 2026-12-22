package com.osudroid.ui

import com.edlplan.framework.easing.Easing
import com.reco1l.framework.Color4
import com.osudroid.math.Interpolation
import com.reco1l.andengine.Anchor
import com.reco1l.andengine.UIEngine
import com.reco1l.andengine.shape.UIBox
import com.reco1l.andengine.text.UIText
import com.reco1l.framework.math.Vec4
import java.util.Formatter
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt
import org.anddev.andengine.util.annotation.UpdateThread
import ru.nsu.ccfit.zuev.osu.Config
import ru.nsu.ccfit.zuev.osu.ResourceManager
import ru.nsu.ccfit.zuev.osu.GlobalManager.getInstance as getGlobal

/**
 * Represents an FPS counter.
 */
class FPSCounter : UIText() {
    private val updateClock
        get() = UIEngine.current.clock


    @UpdateThread
    private var isTrackingPresentedFrames = false

    //region Counting logic

    /**
     * The current frame rate.
     */
    var displayedFpsCount = 0f
        private set

    /**
     * The average frame time in seconds.
     */
    var displayedFrameTime = 0f
        private set

    private var aimFPS = 0f

    private val dampTime = 0.1f

    private val stringBuilder = StringBuilder(24)
    private val formatter = Formatter(stringBuilder, Locale.US)

    //endregion

    //region Display logic

    private var lastDisplayedFps = 0
    private var lastDisplayedLogicRate = 0
    private var lastDisplayedFrameTime = 0f
    private var lastLatencyText = "--.-"

    private var timeSinceLastUpdate = 0f
    private val updateInterval = 0.1f

    private var isDisplayed = false
    private var timeSinceLastSignificantChange = 0f
    private var wasVisible = false

    private val idleAlpha = 0.7f
    private val displayTimeout = 2f
    private val fadeDuration = 0.3f

    private val minimumTextColor = Color4(0xed1121)
    private val middleTextColor = Color4(0xebc247)
    private val maximumTextColor = Color4(0xccff99)

    init {
        font = ResourceManager.getInstance().getFont("smallFont")
        padding = Vec4(6f, 4f)
        anchor = Anchor.BottomRight
        origin = Anchor.BottomRight
        alignment = Anchor.Center

        background = UIBox().apply {
            cornerRadius = 8f
            applyTheme = {
                color = it.accentColor * 0.1f
                alpha = 0.8f
            }
        }
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        isVisible = Config.isShowFPS()

        updatePresentedFrameTracking()

        if (isVisible) {
            if (!wasVisible) {
                requestDisplay()
            }

            wasVisible = true
            timeSinceLastSignificantChange += updateClock.timeInfo.elapsed

            updateFPS()

            if (isDisplayed && timeSinceLastSignificantChange > displayTimeout) {
                fadeTo(idleAlpha, fadeDuration, Easing.OutQuint)
                isDisplayed = false
            }
        } else {
            wasVisible = false
        }

        super.onManagedUpdate(deltaTimeSec)
    }

    private fun requestDisplay() {
        timeSinceLastSignificantChange = 0f

        if (!isDisplayed) {
            fadeIn(fadeDuration, Easing.OutQuint)
            isDisplayed = true
        }
    }


    private fun updatePresentedFrameTracking() {
        val shouldTrack = isVisible
        if (shouldTrack != isTrackingPresentedFrames) {
            isTrackingPresentedFrames = shouldTrack
            getGlobal().mainActivity.setPresentedFrameTrackingEnabled(shouldTrack)
        }
    }

    private fun updateFPS() {
        val elapsed = updateClock.timeInfo.elapsed
        if (elapsed > 10f) return

        val aimRatesChanged = updateAimFPS()
        val engine = UIEngine.current
        val newFps = engine.renderedFramesPerSecond
        val newUps = updateClock.framesPerSecond

        val oldFps = displayedFpsCount
        displayedFpsCount = Interpolation.dampContinuously(
            displayedFpsCount, newFps, dampTime, elapsed
        )

        val latency = engine.inputLatencyMs
        val hasSignificantChanges = aimRatesChanged ||
            kotlin.math.abs(displayedFpsCount - oldFps) >= 1f ||
            FPSCounterRules.isBelowTarget(displayedFpsCount, 0f, aimFPS)

        if (hasSignificantChanges) requestDisplay()

        timeSinceLastUpdate += elapsed
        if (!hasSignificantChanges && timeSinceLastUpdate < updateInterval) return

        val fps = displayedFpsCount.roundToInt()
        val ups = newUps.roundToInt()
        val latencyText = if (latency.isFinite() && latency >= 0f) {
            String.format(Locale.US, "%.1f", latency)
        } else {
            "--.-"
        }

        if (!hasSignificantChanges && fps == lastDisplayedFps &&
            ups == lastDisplayedLogicRate && latencyText == lastLatencyText
        ) return

        timeSinceLastUpdate = 0f
        lastDisplayedFps = fps
        lastDisplayedLogicRate = ups
        lastLatencyText = latencyText

        stringBuilder.setLength(0)
        formatter.format("%sms|%dFPS|%dUPS", latencyText, fps, ups)
        text = stringBuilder.toString()
        updateColor()
    }

    private fun updateAimFPS(): Boolean {
        val refreshRate = getGlobal().mainActivity.refreshRate

        val redrawCap = Config.getFrameLimiter().targetFps
        val newAimFPS = if (redrawCap > 0) min(redrawCap.toFloat(), refreshRate) else refreshRate

        if (aimFPS != newAimFPS) {
            aimFPS = newAimFPS
            return true
        }

        return false
    }

    private fun updateColor() {
        val performanceRatio = displayedFpsCount / aimFPS
        val red: Float
        val green: Float
        val blue: Float

        if (performanceRatio < 0.5f) {
            val t = (performanceRatio / 0.5f).coerceIn(0f, 1f)

            red = Interpolation.linear(minimumTextColor.red, middleTextColor.red, t)
            green = Interpolation.linear(minimumTextColor.green, middleTextColor.green, t)
            blue = Interpolation.linear(minimumTextColor.blue, middleTextColor.blue, t)
        } else {
            val t = ((performanceRatio - 0.5f) / 0.4f).coerceIn(0f, 1f)

            red = Interpolation.linear(middleTextColor.red, maximumTextColor.red, t)
            green = Interpolation.linear(middleTextColor.green, maximumTextColor.green, t)
            blue = Interpolation.linear(middleTextColor.blue, maximumTextColor.blue, t)
        }

        setColor(red, green, blue)
    }

    //endregion

    //region Reset

    override fun reset() {
        super.reset()

        displayedFpsCount = 0f
        displayedFrameTime = 0f
        lastDisplayedFps = 0
        lastDisplayedLogicRate = 0
        lastDisplayedFrameTime = 0f
        lastLatencyText = "--.-"
        timeSinceLastUpdate = 0f
        isDisplayed = false
        timeSinceLastSignificantChange = 0f
        wasVisible = false
    }

    //endregion
}