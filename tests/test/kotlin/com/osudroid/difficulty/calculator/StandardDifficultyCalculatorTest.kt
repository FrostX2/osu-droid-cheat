package com.osudroid.difficulty.calculator

import com.osudroid.GameMode
import com.osudroid.beatmaps.parser.BeatmapParser
import com.osudroid.mods.ModDoubleTime
import com.osudroid.mods.ModFlashlight
import com.osudroid.mods.ModNoFail
import com.osudroid.mods.ModRelax
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StandardDifficultyCalculatorTest {
    private val calculator = StandardDifficultyCalculator()

    @Test
    fun `Test difficulty adjustment mod retention`() {
        val retainedMods = calculator.retainDifficultyAdjustmentMods(
            listOf(ModDoubleTime(), ModFlashlight(), ModNoFail())
        )

        Assert.assertEquals(retainedMods.size, 2)
        Assert.assertTrue(ModDoubleTime() in retainedMods)
        Assert.assertTrue(ModFlashlight() in retainedMods)
    }

    @Test
    fun `Test difficulty calculation sample beatmap`() {
        val beatmap =
            BeatmapParser(
                TestResourceManager.getBeatmapFile(
                    "YOASOBI - Love Letter (ohm002) [Please accept my overflowing emotions.]"
                )!!
            ).parse(true, GameMode.Standard)

        calculator.calculate(beatmap).apply {
            // These results are off by a margin from server-side results due to floating point differences.
            Assert.assertEquals(2.568987389160326, aimDifficulty, 1e-5)
            Assert.assertEquals(1.6068820368372714, speedDifficulty, 1e-5)
            Assert.assertEquals(0.6702351583919557, readingDifficulty, 1e-5)
            Assert.assertEquals(4.503017656805915, starRating, 1e-6)
        }

        calculator.calculate(beatmap, listOf(ModFlashlight())).apply {
            Assert.assertEquals(1.600869468825618, flashlightDifficulty, 1e-5)
        }
    }

    @Test
    fun `Test Relax does not change standard difficulty or performance`() {
        val beatmap =
            BeatmapParser(
                TestResourceManager.getBeatmapFile(
                    "YOASOBI - Love Letter (ohm002) [Please accept my overflowing emotions.]"
                )!!
            ).parse(true, GameMode.Standard)

        val baseAttributes = calculator.calculate(beatmap)
        val relaxAttributes = calculator.calculate(beatmap, listOf(ModRelax()))

        Assert.assertEquals(baseAttributes.starRating, relaxAttributes.starRating, 0.0)
        Assert.assertEquals(baseAttributes.aimDifficulty, relaxAttributes.aimDifficulty, 0.0)
        Assert.assertEquals(baseAttributes.speedDifficulty, relaxAttributes.speedDifficulty, 0.0)
        Assert.assertEquals(baseAttributes.readingDifficulty, relaxAttributes.readingDifficulty, 0.0)
        Assert.assertEquals(baseAttributes.flashlightDifficulty, relaxAttributes.flashlightDifficulty, 0.0)
        Assert.assertEquals(baseAttributes.speedNoteCount, relaxAttributes.speedNoteCount, 0.0)
        Assert.assertEquals(baseAttributes.maxCombo, relaxAttributes.maxCombo)

        fun createParameters() = StandardPerformanceCalculationParameters().apply {
            maxCombo = baseAttributes.maxCombo - 10
            countGreat = 100
            countOk = 20
            countMeh = 5
            countMiss = 3
        }

        val basePerformance = StandardPerformanceCalculator(baseAttributes).calculate(createParameters())
        val relaxPerformance = StandardPerformanceCalculator(relaxAttributes).calculate(createParameters())

        Assert.assertEquals(basePerformance.total, relaxPerformance.total, 0.0)
        Assert.assertEquals(basePerformance.aim, relaxPerformance.aim, 0.0)
        Assert.assertEquals(basePerformance.speed, relaxPerformance.speed, 0.0)
        Assert.assertEquals(basePerformance.accuracy, relaxPerformance.accuracy, 0.0)
        Assert.assertEquals(basePerformance.flashlight, relaxPerformance.flashlight, 0.0)
        Assert.assertEquals(basePerformance.reading, relaxPerformance.reading, 0.0)
        Assert.assertEquals(basePerformance.effectiveMissCount, relaxPerformance.effectiveMissCount, 0.0)
    }
}