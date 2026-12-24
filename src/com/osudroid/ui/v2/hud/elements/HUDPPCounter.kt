package com.osudroid.ui.v2.hud.elements

import com.osudroid.mods.ModRelax
import com.osudroid.ui.v2.hud.HUDElement
import com.osudroid.ui.v2.SpriteFont
import com.rian.framework.RollingDoubleCounter
import ru.nsu.ccfit.zuev.osu.Config
import ru.nsu.ccfit.zuev.osu.DifficultyAlgorithm
import ru.nsu.ccfit.zuev.osu.game.GameScene
import ru.nsu.ccfit.zuev.skins.OsuSkin
import kotlin.math.roundToInt

class HUDPPCounter : HUDElement() {

    override val name = "PP counter"

    private val sprite = SpriteFont(OsuSkin.get().scorePrefix)

    private var value = 0
        set(value) {
            if (field != value) {
                field = value
                updateText()
            }
        }

    private var displayedRelax = false
    private var displayedAlgorithm: DifficultyAlgorithm? = null

    private val counter = RollingDoubleCounter(0.0).apply { rollingDuration = 1f }

    init {
        registerUpdateHandler(counter)
        attachChild(sprite)
        displayedAlgorithm = Config.getDifficultyAlgorithm()
        updateText()
        onContentChanged()
    }

    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        // The NaN check here is necessary as calculations may result in NaN values, which should not be displayed.
        // This is not a foolproof solution, but is enough to prevent crashes from happening.
        // Until the source of the NaN values is found and fixed, this must remain in place.
        counter.targetValue = game.stat.pp.takeIf { !it.isNaN() } ?: 0.0
        updateDisplayState(game)
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        value = counter.currentValue.roundToInt()

        super.onManagedUpdate(deltaTimeSec)
    }

    private fun updateDisplayState(game: GameScene) {
        // Keep the marker tied to the score/replay mods. Gameplay-only cheats (such as Relax Hack)
        // must not leak RX into normal plays or diverge from the replay's mod set.
        val relax = game.stat?.getMod()?.contains(ModRelax::class) == true
        val algorithm = Config.getDifficultyAlgorithm()

        if (relax != displayedRelax || algorithm != displayedAlgorithm) {
            displayedRelax = relax
            displayedAlgorithm = algorithm
            updateText()
        }
    }

    private fun updateText() {
        val magnitude = value
        val relax = if (displayedRelax) " RX " else ""
        val suffix = if (displayedAlgorithm == DifficultyAlgorithm.droid) "dpp" else "pp"
        sprite.text = "$magnitude$relax$suffix"
    }
}
