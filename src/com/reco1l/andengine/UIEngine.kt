package com.reco1l.andengine

import android.app.Activity
import android.view.*
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.reco1l.andengine.component.*
import com.reco1l.andengine.ui.*
import com.rian.andengine.HUD
import com.rian.andengine.timing.IClockProvider
import com.rian.andengine.timing.PresentedFrameClock
import com.rian.andengine.timing.ThrottledFrameClock
import org.anddev.andengine.engine.Engine
import org.anddev.andengine.engine.options.EngineOptions
import org.anddev.andengine.entity.IEntity
import org.anddev.andengine.entity.scene.*
import org.anddev.andengine.input.touch.*
import org.anddev.andengine.opengl.view.PresentedFrameBatch
import org.anddev.andengine.util.annotation.GLThread
import javax.microedition.khronos.opengles.*
import kotlin.math.*
import org.anddev.andengine.engine.camera.Camera
import java.util.concurrent.ConcurrentLinkedQueue

class UIEngine(val context: Activity, options: EngineOptions) : Engine(options),
    IClockProvider<ThrottledFrameClock> {
    override val clock = ThrottledFrameClock()

    /**
     * Measures the rate at which frames are presented to the display.
     */
    val presentedClock = PresentedFrameClock()

    @Volatile var renderedFramesPerSecond = 0f
        private set

    @Volatile var inputLatencyMs = Float.NaN
        private set

    private val pendingInputTimes = ConcurrentLinkedQueue<Long>()
    private var renderWindowStart = 0L
    private var renderWindowFrames = 0

    /**
     * The global HUD used for overlays (menus, dialogs, etc).
     */
    val overlay = HUD().also { it.updateClock(clock) }

    /**
     * The resource manager for loading and accessing UI resources (fonts, textures, etc).
     */
    val resources = UIResourceManager(context)

    /**
     * The current focused entity.
     */
    var focusedEntity: UIComponent? = null
        set(value) {
            if (value != null && value !is IFocusable) {
                throw IllegalArgumentException("value must be an instance of IFocusable")
            }

            if (field != value) {
                (field as? IFocusable)?.onBlur()
                field = value

                if (value != null) {
                    value.onFocus()

                    val (_, sceneY) = value.convertLocalToSceneCoordinates(0f, value.height)
                    val (_, surfaceY) = camera.convertSceneToSurfaceCoordinates(0f, sceneY, invertYAxis = false)

                    focusedEntitySurfacePositionY = surfaceY
                }
            }
        }


    private var focusedEntitySurfacePositionY = 0f


    init {
        current = this
        camera.hud = overlay
    }


    override fun onDrawScene(pGL: GL10) {
        val focusedEntity = focusedEntity

        if (focusedEntity != null) {

            if (focusedEntity is UITextInput) {

                val keyboardHeight = ViewCompat.getRootWindowInsets(context.window.decorView)
                    ?.getInsets(WindowInsetsCompat.Type.ime())
                    ?.bottom
                    ?.toFloat() ?: 0f

                val offset = max(0f, focusedEntitySurfacePositionY - (surfaceHeight - keyboardHeight))

                val (_, sceneOffset) = camera.convertSurfaceToSceneCoordinates(0f, offset)

                // Current scene isn't supposed to have any other position rather than 0,0
                // so we assume it is safe to override the position.
                scene.setPosition(0f, -sceneOffset)
                scene.childScene?.setPosition(0f, -sceneOffset)
                overlay.setPosition(0f, -sceneOffset)
            }

        } else {
            scene.setPosition(0f, 0f)
            scene.childScene?.setPosition(0f, 0f)
            overlay.setPosition(0f, 0f)
        }

        super.onDrawScene(pGL)
        recordRenderedFrame()
    }


    /**
     * Called when the skin is changed.
     */
    fun onSkinChange() {
        val scene = scene ?: return

        fun IEntity.propagateSkinChange() {

            if (this is ISkinnable) {
                onSkinChanged()
            }

            forEach { it.propagateSkinChange() }
        }

        scene.propagateSkinChange()
    }

    /**
     * Called when the theme is changed.
     */
    fun onThemeChange(theme: Theme) {
        val scene = scene ?: return

        fun IEntity.propagateThemeChange() {

            if (this is UIComponent) {
                onThemeChanged(theme)
            }

            if (this is Scene) {
                childScene?.propagateThemeChange()
            }

            forEach { it.propagateThemeChange() }
        }

        scene.propagateThemeChange()
    }

    /**
     * Called when a key is pressed.
     */
    fun onKeyPress(keyCode: Int, event: KeyEvent): Boolean {

        fun IEntity.propagateKeyPress(keyCode: Int, event: KeyEvent): Boolean {

            if (this is UIComponent && onKeyPress(keyCode, event)) {
                return true
            }

            for (i in childCount - 1 downTo 0) {
                if (getChild(i).propagateKeyPress(keyCode, event)) {
                    return true
                }
            }

            return false
        }

        if (overlay.propagateKeyPress(keyCode, event)) {
            return true
        }

        val scene = scene ?: return false

        if (scene.childScene?.propagateKeyPress(keyCode, event) == true) {
            return true
        }

        return scene.propagateKeyPress(keyCode, event)
    }


    override fun onTouchHUD(camera: Camera, event: TouchEvent): Boolean {

        if (checkFocusedEntityBounds(event)) {
            return true
        }

        return super.onTouchHUD(camera, event)
    }


    override fun onTouchScene(scene: Scene, event: TouchEvent): Boolean {

        if (checkFocusedEntityBounds(event)) {
            return true
        }

        return super.onTouchScene(scene, event)
    }

    override fun onTouchEvent(event: TouchEvent): Boolean {
        val eventTime = event.eventTime
        if (eventTime > 0L) pendingInputTimes.add(eventTime * 1_000_000L)
        return super.onTouchEvent(event)
    }

    private fun recordRenderedFrame() {
        val now = System.nanoTime()

        if (renderWindowStart == 0L) {
            renderWindowStart = now
            renderWindowFrames = 1
            return
        }

        renderWindowFrames++
        val elapsed = now - renderWindowStart

        if (elapsed >= 250_000_000L) {
            renderedFramesPerSecond = renderWindowFrames * 1e9f / elapsed
            renderWindowStart = now
            renderWindowFrames = 0
        }
    }

    @GLThread
    override fun onPresentedFrames(pBatch: PresentedFrameBatch) {
        if (pBatch.wasReset) {
            presentedClock.reset()
            pendingInputTimes.clear()
            inputLatencyMs = Float.NaN
        }

        for (i in 0 until pBatch.count) {
            val presentTime = pBatch.presentTimes[i]
            presentedClock.onFramePresented(presentTime)

            while (true) {
                val inputTime = pendingInputTimes.peek() ?: break
                if (inputTime > presentTime) break
                pendingInputTimes.poll()
                inputLatencyMs = (presentTime - inputTime) / 1_000_000f
            }
        }

        if (!pBatch.isAvailable) {
            pendingInputTimes.clear()
            inputLatencyMs = Float.NaN
        }

        presentedClock.isAvailable = pBatch.isAvailable
    }

    override fun onUpdate(pNanosecondsElapsed: Long) {
        clock.processFrame()

        super.onUpdate((clock.elapsedFrameTime * 1e9).toLong())
    }

    override fun setScene(scene: Scene?) {
        mScene?.onDetached()
        super.setScene(scene)
        scene?.onAttached()
    }

    /**
     * Checks whether a [TouchEvent] is outside the bounds of [focusedEntity] and blurs [focusedEntity] if so.
     *
     * @param event The [TouchEvent] to check against the [focusedEntity]'s bounds.
     * @return `true` if [focusedEntity] exists and was blurred, `false` otherwise.
     */
    private fun checkFocusedEntityBounds(event: TouchEvent): Boolean {
        val focusedEntity = focusedEntity

        if (focusedEntity != null) {
            val (left, top) = focusedEntity.convertLocalToSceneCoordinates(0f, 0f)
            val (right, bottom) = focusedEntity.convertLocalToSceneCoordinates(focusedEntity.width, focusedEntity.height)

            if (event.x < left || event.x > right || event.y < top || event.y > bottom) {
                (focusedEntity as IFocusable).blur()
                return true
            }
        }

        return false
    }

    companion object {

        @JvmStatic
        lateinit var current: UIEngine
            private set

    }
}