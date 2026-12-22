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
 * Implements the Arc client cheat list on top of the existing gameplay systems.
 */
object ArcCheats {

    /**
     * Builds the mod set used internally for gameplay while leaving the user's selected mods untouched.
     */
    @JvmStatic
    fun createEffectiveMods(userMods: ModHashMap): ModHashMap {
        val effectiveMods = userMods.deepCopy()
        if (Config.isArcLicenseValid()) {
            applyMods(effectiveMods)
        }
        return effectiveMods
    }

    /**
     * Applies the configured cheats to an internal effective mod set. This must only be called on a copy,
     * never on the user's selected mods.
     */
    @JvmStatic
    fun applyMods(mods: ModHashMap) {
        if (!Config.isArcLicenseValid()) {
            return
        }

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

            if (arEnabled) {
                adjustment.ar = Config.getCheatArChanger()
            }

            if (csEnabled) {
                adjustment.cs = Config.getCheatCsChanger()
            }

            mods.put(adjustment)
        }
    }

    /**
     * Applies Maple Aim Assist and Aim Correction to a cursor event using the current gameplay target.
     */
    @JvmStatic
    fun applyAimAssist(event: CursorEvent, target: GameObject?, hitRadius: Float) {
        if (!Config.isArcLicenseValid() || target == null || target is GameplaySpinner) {
            return
        }

        val mode = Config.getCheatAimAssist()
        val modeStrength = aimAssistStrength(mode)
        val correctionStrength = Config.getCheatAimCorrectionStrength()

        if (modeStrength <= 0f && correctionStrength <= 0f) {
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

        if (correctionStrength > 0f && distance <= radius * AIM_CORRECTION_RADIUS_MULTIPLIER) {
            event.setScreenPosition(
                event.position.x + deltaX * correctionStrength.coerceIn(0f, 1f),
                event.position.y + deltaY * correctionStrength.coerceIn(0f, 1f)
            )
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

/**
 * Internal rate override used for the Timewarp cheat. It is only placed in the effective mod set and is never
 * shown as a selected mod or written to scores and replays.
 */
private class ModArcTimewarp(private val multiplier: Float) : Mod(), IModApplicableToTrackRate {
    override val name = "Timewarp"
    override val acronym = "TW"
    override val description = "Internal timewarp rate override."
    override val type = ModType.Conversion
    override val isRanked = true
    override val isUserPlayable = false

    override fun applyToRate(time: Double, rate: Float): Float = multiplier
}
