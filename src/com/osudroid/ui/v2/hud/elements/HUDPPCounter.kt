package com.osudroid.ui.v2.hud.elements

import com.osudroid.ui.v2.hud.HUDElement
import com.osudroid.ui.v2.SpriteFont
import com.reco1l.andengine.container.Orientation
import com.reco1l.andengine.container.UILinearContainer
import com.reco1l.andengine.text.UIText
import com.rian.framework.RollingDoubleCounter
import ru.nsu.ccfit.zuev.osu.Config
import ru.nsu.ccfit.zuev.osu.DifficultyAlgorithm
import ru.nsu.ccfit.zuev.osu.ResourceManager
import ru.nsu.ccfit.zuev.osu.game.GameHelper
import ru.nsu.ccfit.zuev.osu.game.GameScene
import ru.nsu.ccfit.zuev.skins.OsuSkin
import kotlin.math.roundToInt

class HUDPPCounter : HUDElement() {

    override val name = "PP counter"

    // The skin score font only contains digits and the pp/dpp/accuracy glyphs, so the
    // Relax marker uses the regular bitmap font instead of being skipped by SpriteFont.
    private val textContainer = UILinearContainer().apply {
        orientation = Orientation.Horizontal
    }

    private val valueSprite = SpriteFont(OsuSkin.get().scorePrefix)

    private val relaxMarker = UIText().apply {
        font = ResourceManager.getInstance().getFont("bigFont")
        text = ""
        isVisible = false
    }

    private val suffixSprite = SpriteFont(OsuSkin.get().scorePrefix)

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
        textContainer.attachChild(valueSprite)
        textContainer.attachChild(relaxMarker)
        textContainer.attachChild(suffixSprite)
        attachChild(textContainer)
        updateDisplayState()
        onContentChanged()
    }

    override fun onGameplayUpdate(game: GameScene, secondsElapsed: Float) {
        // The NaN check here is necessary as calculations may result in NaN values, which should not be displayed.
        // This is not a foolproof solution, but is enough to prevent crashes from happening.
        // Until the source of the NaN values is found and fixed, this must remain in place.
        counter.targetValue = game.stat.pp.takeIf { !it.isNaN() } ?: 0.0
        updateDisplayState()
    }

    override fun onManagedUpdate(deltaTimeSec: Float) {
        value = counter.currentValue.roundToInt()
        updateDisplayState()

        super.onManagedUpdate(deltaTimeSec)
    }

    private fun updateDisplayState() {
        val relax = GameHelper.isRelax()
        val algorithm = Config.getDifficultyAlgorithm()

        if (relax != displayedRelax || algorithm != displayedAlgorithm) {
            displayedRelax = relax
            displayedAlgorithm = algorithm
            updateText()
        }
    }

    private fun updateText() {
        valueSprite.text = value.toString()
        relaxMarker.text = if (displayedRelax) " RX " else ""
        relaxMarker.isVisible = displayedRelax
        alignRelaxMarker()
        suffixSprite.text = if (displayedAlgorithm == DifficultyAlgorithm.droid) "dpp" else "pp"
    }

    private fun alignRelaxMarker() {
        val markerHeight = relaxMarker.font?.lineHeight?.toFloat() ?: relaxMarker.height
        relaxMarker.y = ((valueSprite.height - markerHeight) / 2f).coerceAtLeast(0f)
    }
}
