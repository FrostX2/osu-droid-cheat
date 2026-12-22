package com.osudroid.cheats

import com.osudroid.game.CursorEvent
import com.osudroid.mods.*
import com.osudroid.utils.ModHashMap
import ru.nsu.ccfit.zuev.osu.Config
import ru.nsu.ccfit.zuev.osu.game.GameObject
import ru.nsu.ccfit.zuev.osu.game.GameplaySpinner
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * Implements the Arc client cheat list on top of the existing mod and gameplay systems.
 */
object ArcCheats {

    /**
     * Applies the configured cheat mods to the effective gameplay mod set.
     */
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

        val timewarp = Config.getCheatTimewarp()
        if (timewarp > 0f && abs(timewarp - 1f) > 0.001f) {
            // Timewarp overrides the selected speed mods with a single deterministic rate.
            mods.remove(ModDoubleTime::class)
            mods.remove(ModHalfTime::class)
            mods.remove(ModNightCore::class)
            mods.remove(ModOldNightCore::class)
            mods.remove(ModCustomSpeed::class)
            mods.put(ModCustomSpeed(timewarp))
        }

        val forcedAr = Config.getCheatArChanger()
        val forcedCs = Config.getCheatCsChanger()
        if (forcedAr >= 0f || forcedCs >= 0f) {
            val adjustment = mods.ofType<ModDifficultyAdjust>() ?: ModDifficultyAdjust()

            if (forcedAr >= 0f) {
                adjustment.ar = forcedAr
            }

            if (forcedCs >= 0f) {
                adjustment.cs = forcedCs
            }

            mods.put(adjustment)
        }
    }

    /**
     * Applies Maple Aim Assist and Aim Correction to a cursor event using the current gameplay target.
     */
    @JvmStatic
    fun applyAimAssist(event: CursorEvent, target: GameObject?, hitRadius: Float) {
        if (target == null || target is GameplaySpinner) {
            return
        }

        val mode = Config.getCheatAimAssist()
        val modeStrength = aimAssistStrength(mode)
        val correctionEnabled = Config.isCheatAimCorrection()

        if (modeStrength <= 0f && !correctionEnabled) {
            return
        }

        val targetPosition = target.getAimAssistPosition()
        val deltaX = targetPosition.x - event.position.x
        val deltaY = targetPosition.y - event.position.y
        val distance = hypot(deltaX.toDouble(), deltaY.toDouble()).toFloat()

        if (distance <= 0.001f) {
            return
        }

        val radius = max(hitRadius, 1f)

        if (correctionEnabled && distance <= radius * AIM_CORRECTION_RADIUS_MULTIPLIER) {
            event.setScreenPosition(targetPosition.x, targetPosition.y)
            return
        }

        if (modeStrength <= 0f) {
            return
        }

        val activationRadius = max(radius * aimAssistRadiusMultiplier(mode), aimAssistMinimumRadius(mode))
        if (distance > activationRadius) {
            return
        }

        event.setScreenPosition(
            event.position.x + deltaX * modeStrength,
            event.position.y + deltaY * modeStrength
        )
    }

    /**
     * Returns the pull strength of the given Maple Aim Assist mode, or `0` when disabled.
     */
    @JvmStatic
    fun aimAssistStrength(mode: String?): Float = when (mode?.lowercase()) {
        "v1" -> 0.14f
        "v2" -> 0.28f
        "v3" -> 0.45f
        else -> 0f
    }

    private fun aimAssistRadiusMultiplier(mode: String?): Float = when (mode?.lowercase()) {
        "v1" -> 2.5f
        "v2" -> 3.5f
        "v3" -> 5f
        else -> 0f
    }

    private fun aimAssistMinimumRadius(mode: String?): Float = when (mode?.lowercase()) {
        "v1" -> 80f
        "v2" -> 120f
        "v3" -> 180f
        else -> 0f
    }

    private const val AIM_CORRECTION_RADIUS_MULTIPLIER = 1.15f
}
