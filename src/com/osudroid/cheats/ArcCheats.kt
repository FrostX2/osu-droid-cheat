package com.osudroid.cheats

import com.osudroid.game.CursorEvent
import com.osudroid.mods.*
import com.osudroid.utils.ModHashMap
import ru.nsu.ccfit.zuev.osu.Config
import ru.nsu.ccfit.zuev.osu.game.GameObject
import ru.nsu.ccfit.zuev.osu.game.GameplaySpinner
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max

/** Local practice assists applied to a gameplay-only copy of the selected mod set. */
object ArcCheats {

    private data class AimSmoothingState(
        var mode: String,
        var offsetX: Float = 0f,
        var offsetY: Float = 0f,
        var lastEventTime: Long = 0L
    )

    private val aimSmoothing = HashMap<Int, AimSmoothingState>()

    /** Build the mod set used by gameplay without changing selected mods or replay/stat metadata. */
    @JvmStatic
    fun createEffectiveMods(userMods: ModHashMap): ModHashMap = userMods.deepCopy().also(::applyMods)

    /** Apply gameplay-only changes to an internal mod copy. */
    @JvmStatic
    fun applyMods(mods: ModHashMap) {
        if (Config.isCheatHdRemover()) {
            mods.remove(ModHidden::class)
        }

        if (Config.isCheatFlRemover()) {
            mods.remove(ModFlashlight::class)
        }

        if (Config.isCheatRelaxHack() && !mods.contains(ModRelax::class)) {
            mods.put(ModRelax())
        }

        if (Config.isCheatTimewarpEnabled()) {
            // Timewarp overrides the track rate without changing the user's selected rate mods.
            mods.entries
                .filter { (_, mod) -> mod is IModApplicableToTrackRate }
                .forEach { (key, _) -> mods.remove(key) }

            val timewarp = Config.getCheatTimewarp()
            if (timewarp > 0f && abs(timewarp - 1f) > 0.0001f) {
                mods.put(ModArcTimewarp(timewarp))
            }
        }

        val arEnabled = Config.isCheatArChangerEnabled()
        val csEnabled = Config.isCheatCsChangerEnabled()
        if (arEnabled || csEnabled) {
            val adjustment = mods.ofType<ModDifficultyAdjust>() ?: ModDifficultyAdjust()
            if (arEnabled) adjustment.ar = Config.getCheatArChanger()
            if (csEnabled) adjustment.cs = Config.getCheatCsChanger()
            mods.put(adjustment)
        }
    }

    /** Applies a smoothed aim adjustment to the current input event. */
    @JvmStatic
    @JvmOverloads
    fun applyAimAssist(event: CursorEvent, target: GameObject?, hitRadius: Float, cursorId: Int = 0) {
        val mode = Config.getCheatAimAssist().lowercase()
        val rawX = event.position.x
        val rawY = event.position.y

        if (mode == "off") {
            aimSmoothing.remove(cursorId)
            return
        }

        // Each press starts a fresh smoothed response, even if the previous stroke ended without an UP event.
        if (event.isActionDown) {
            aimSmoothing.remove(cursorId)
        }

        val state = aimSmoothing.getOrPut(cursorId) { AimSmoothingState(mode) }
        if (state.mode != mode) {
            state.mode = mode
            state.offsetX = 0f
            state.offsetY = 0f
        }

        val validTarget = target?.takeUnless { it is GameplaySpinner }
        val targetPosition = validTarget?.getAimAssistPosition()
        val dx = targetPosition?.x?.minus(rawX) ?: 0f
        val dy = targetPosition?.y?.minus(rawY) ?: 0f
        val distance = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        val radius = max(hitRadius, 1f)
        val strength = aimAssistStrength(mode)
        val activationRadius = aimAssistActivationRadius(mode, radius)

        val desiredOffsetX: Float
        val desiredOffsetY: Float
        if (targetPosition != null && strength > 0f && distance <= activationRadius) {
            desiredOffsetX = dx * strength
            desiredOffsetY = dy * strength
        } else {
            desiredOffsetX = 0f
            desiredOffsetY = 0f
        }

        val elapsedMillis = if (state.lastEventTime == 0L) {
            16f
        } else {
            (event.systemTime - state.lastEventTime).toFloat().coerceIn(1f, 50f)
        }
        state.lastEventTime = event.systemTime

        // Smooth the assistance offset rather than snapping the input to the target.
        val smoothing = (1f - exp(-elapsedMillis / AIM_SMOOTHING_MILLIS))
            .coerceIn(0f, AIM_SMOOTHING_MAX_STEP)
        state.offsetX += (desiredOffsetX - state.offsetX) * smoothing
        state.offsetY += (desiredOffsetY - state.offsetY) * smoothing

        if (abs(state.offsetX) > 0.01f || abs(state.offsetY) > 0.01f) {
            event.setScreenPosition(rawX + state.offsetX, rawY + state.offsetY)
        }

        if (event.isActionUp) {
            aimSmoothing.remove(cursorId)
        }
    }

    @JvmStatic
    fun resetAimAssist(cursorId: Int) {
        aimSmoothing.remove(cursorId)
    }

    /** Strength of the selected aim mode. Aim correction gets its strength from its separate slider. */
    @JvmStatic
    fun aimAssistStrength(mode: String?): Float = when (mode?.lowercase()) {
        "correction" -> Config.getCheatAimCorrectionStrength()
        "v1" -> 0.12f
        "v2" -> 0.26f
        "v3" -> 0.42f
        else -> 0f
    }

    private fun aimAssistActivationRadius(mode: String, radius: Float): Float = when (mode) {
        "correction" -> radius * 1.4f
        "v1" -> max(radius * 2.5f, 80f)
        "v2" -> max(radius * 3.5f, 120f)
        "v3" -> max(radius * 5f, 180f)
        else -> 0f
    }

    private const val AIM_SMOOTHING_MILLIS = 42f
    private const val AIM_SMOOTHING_MAX_STEP = 0.35f
}

/** Internal time override stored only in the gameplay-effective mod set. */
private class ModArcTimewarp(private val multiplier: Float) : Mod(), IModApplicableToTrackRate {
    override val name = "Timewarp"
    override val acronym = "TW"
    override val description = "Internal timewarp rate override."
    override val type = ModType.Conversion
    override val isRanked = true
    override val isUserPlayable = false

    override fun applyToRate(time: Double, rate: Float): Float = multiplier
}
