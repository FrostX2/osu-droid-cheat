package ru.nsu.ccfit.zuev.osu

import android.content.Context
import androidx.preference.PreferenceManager
import com.osudroid.ui.ArcCheatSeekBarPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ru.nsu.ccfit.zuev.osuplus.R

@RunWith(RobolectricTestRunner::class)
class CheatAimCorrectionMigrationTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun `integer strength is preserved`() {
        val prefs = context.getSharedPreferences("int_strength", Context.MODE_PRIVATE)
        prefs.edit().putInt("cheatAimCorrectionStrength", 50).commit()

        assertEquals(0.5f, Config.parseCheatAimCorrectionStrength(prefs), 0f)
        assertEquals(50, prefs.getInt("cheatAimCorrectionStrength", -1))
    }

    @Test
    fun `integer strength is clamped`() {
        val prefs = context.getSharedPreferences("clamped_strength", Context.MODE_PRIVATE)
        prefs.edit().putInt("cheatAimCorrectionStrength", 150).commit()

        assertEquals(1f, Config.parseCheatAimCorrectionStrength(prefs), 0f)
        assertEquals(100, prefs.getInt("cheatAimCorrectionStrength", -1))
    }

    @Test
    fun `string strength is migrated to integer and preserved`() {
        val prefs = context.getSharedPreferences("string_strength", Context.MODE_PRIVATE)
        prefs.edit().putString("cheatAimCorrectionStrength", "75").commit()

        assertEquals(0.75f, Config.parseCheatAimCorrectionStrength(prefs), 0f)
        assertEquals(75, prefs.getInt("cheatAimCorrectionStrength", -1))
    }

    @Test
    fun `off string strength is migrated to zero`() {
        val prefs = context.getSharedPreferences("off_strength", Context.MODE_PRIVATE)
        prefs.edit().putString("cheatAimCorrectionStrength", "off").commit()

        assertEquals(0f, Config.parseCheatAimCorrectionStrength(prefs), 0f)
        assertEquals(0, prefs.getInt("cheatAimCorrectionStrength", -1))
    }

    @Test
    fun `invalid string strength is migrated to zero`() {
        val prefs = context.getSharedPreferences("invalid_strength", Context.MODE_PRIVATE)
        prefs.edit().putString("cheatAimCorrectionStrength", "not-a-number").commit()

        assertEquals(0f, Config.parseCheatAimCorrectionStrength(prefs), 0f)
        assertEquals(0, prefs.getInt("cheatAimCorrectionStrength", -1))
    }

    @Test
    fun `settings general inflates with legacy integer preference without crashing`() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit().putInt("cheatAimCorrectionStrength", 50).commit()

        val screen = PreferenceManager(context).inflateFromResource(context, R.xml.settings_general, null)
        val preference = screen.findPreference<ArcCheatSeekBarPreference>("cheatAimCorrectionStrength")

        assertNotNull(preference)
        assertEquals(50, preference?.value)
    }
}
