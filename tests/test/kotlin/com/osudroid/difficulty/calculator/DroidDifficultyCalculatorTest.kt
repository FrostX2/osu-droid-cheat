package com.osudroid.difficulty.calculator

import com.osudroid.GameMode
import com.osudroid.beatmaps.parser.BeatmapParser
import com.osudroid.mods.ModDoubleTime
import com.osudroid.mods.ModFlashlight
import com.osudroid.mods.ModNoFail
import com.osudroid.mods.ModPrecise
import com.osudroid.mods.ModRelax
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DroidDifficultyCalculatorTest {
    private val calculator = DroidDifficultyCalculator()

    @Test
    fun `Test difficulty adjustment mod retention`() {
        val retainedMods = calculator.retainDifficultyAdjustmentMods(
            listOf(ModDoubleTime(), ModPrecise(), ModNoFail())
        )

        Assert.assertEquals(retainedMods.size, 2)
        Assert.assertTrue(ModDoubleTime() in retainedMods)
        Assert.assertTrue(ModPrecise() in retainedMods)
    }

    @Test
    fun `Test difficulty calculation sample beatmap`() {
        val beatmap =
            BeatmapParser(
                TestResourceManager.getBeatmapFile(
                    "YOASOBI - Love Letter (ohm002) [Please accept my overflowing emotions.]"
                )!!
            ).parse(true, GameMode.Droid)

        calculator.calculate(beatmap).apply {
            // These results are off by a margin from server-side results due to floating point differences.
            Assert.assertEquals(1.8685609988004601, aimDifficulty, 1e-5)
            Assert.assertEquals(1.5232876547341971, tapDifficulty, 1e-5)
            Assert.assertEquals(0.7649500351332285, rhythmDifficulty, 1e-5)
            Assert.assertEquals(0.0801694219632239, readingDifficulty, 1e-5)
            Assert.assertEquals(3.6102343529781975, starRating, 1e-6)
        }

        calculator.calculate(beatmap, listOf(ModFlashlight())).apply {
            Assert.assertEquals(0.807450764182394, flashlightDifficulty, 1e-5)
        }
    }

    @Test
    fun `Test Relax does not change droid difficulty or performance`() {
        val beatmap =
            BeatmapParser(
                TestResourceManager.getBeatmapFile(
                    "YOASOBI - Love Letter (ohm002) [Please accept my overflowing emotions.]"
                )!!
            ).parse(true, GameMode.Droid)

        val baseAttributes = calculator.calculate(beatmap)
        val relaxAttributes = calculator.calculate(beatmap, listOf(ModRelax()))

        Assert.assertEquals(baseAttributes.starRating, relaxAttributes.starRating, 0.0)
        Assert.assertEquals(baseAttributes.aimDifficulty, relaxAttributes.aimDifficulty, 0.0)
        Assert.assertEquals(baseAttributes.tapDifficulty, relaxAttributes.tapDifficulty, 0.0)
        Assert.assertEquals(baseAttributes.rhythmDifficulty, relaxAttributes.rhythmDifficulty, 0.0)
        Assert.assertEquals(baseAttributes.readingDifficulty, relaxAttributes.readingDifficulty, 0.0)
        Assert.assertEquals(baseAttributes.flashlightDifficulty, relaxAttributes.flashlightDifficulty, 0.0)
        Assert.assertEquals(baseAttributes.speedNoteCount, relaxAttributes.speedNoteCount, 0.0)
        Assert.assertEquals(baseAttributes.maxCombo, relaxAttributes.maxCombo)

        fun createParameters() = DroidPerformanceCalculationParameters().apply {
            maxCombo = baseAttributes.maxCombo - 10
            countGreat = 100
            countOk = 20
            countMeh = 5
            countMiss = 3
            totalScore = 500_000L
        }

        val basePerformance = DroidPerformanceCalculator(baseAttributes).calculate(createParameters())
        val relaxPerformance = DroidPerformanceCalculator(relaxAttributes).calculate(createParameters())

        Assert.assertEquals(basePerformance.total, relaxPerformance.total, 0.0)
        Assert.assertEquals(basePerformance.aim, relaxPerformance.aim, 0.0)
        Assert.assertEquals(basePerformance.tap, relaxPerformance.tap, 0.0)
        Assert.assertEquals(basePerformance.accuracy, relaxPerformance.accuracy, 0.0)
        Assert.assertEquals(basePerformance.flashlight, relaxPerformance.flashlight, 0.0)
        Assert.assertEquals(basePerformance.reading, relaxPerformance.reading, 0.0)
        Assert.assertEquals(basePerformance.effectiveMissCount, relaxPerformance.effectiveMissCount, 0.0)
        Assert.assertEquals(basePerformance.deviation, relaxPerformance.deviation, 0.0)
        Assert.assertEquals(basePerformance.tapDeviation, relaxPerformance.tapDeviation, 0.0)
    }
}