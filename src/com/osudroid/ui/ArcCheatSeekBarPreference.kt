package com.osudroid.ui

import android.content.Context
import android.util.AttributeSet
import android.widget.SeekBar
import android.widget.TextView
import androidx.preference.PreferenceViewHolder
import androidx.preference.SeekBarPreference
import java.util.Locale
import kotlin.math.roundToInt
import ru.nsu.ccfit.zuev.osuplus.R

/**
 * A seek bar preference for Arc cheats that shows human-readable values such as `1.25x`, `9.50`
 * or `45%` while persisting the integer value used by [ru.nsu.ccfit.zuev.osu.Config].
 */
class ArcCheatSeekBarPreference(context: Context, attrs: AttributeSet?) : SeekBarPreference(context, attrs) {

    override fun onSetInitialValue(defaultValue: Any?) {
        val fallback = when (defaultValue) {
            is Number -> defaultValue.toInt()
            is String -> parsePersistedValue(defaultValue, 0)
            else -> 0
        }

        val raw = preferenceManager?.sharedPreferences?.all?.get(key)
        val resolved = when (raw) {
            null -> fallback
            is Number -> raw.toInt()
            is String -> parsePersistedValue(raw, fallback)
            is Boolean -> if (raw) 1 else 0
            else -> fallback
        }.coerceIn(min, max)

        val shouldPersist = when (raw) {
            null -> false
            is Int -> raw != resolved
            else -> true
        }
        if (shouldPersist) {
            persistInt(resolved)
        }

        value = resolved
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)

        val valueView = holder.findViewById(R.id.seekbar_value) as? TextView ?: return
        val seekBar = holder.findViewById(R.id.seekbar) as? SeekBar ?: return

        valueView.visibility = android.view.View.VISIBLE
        valueView.text = formatValue(key, value)

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val current = min + progress
                valueView.text = formatValue(key, current)
                if (fromUser) {
                    value = current
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
    }

    private fun parsePersistedValue(raw: String, fallback: Int): Int {
        val value = raw.trim().removeSuffix("%").trim()
        if (value.isEmpty() || value.equals("off", ignoreCase = true)) {
            return 0
        }
        return value.toIntOrNull()
            ?: value.toFloatOrNull()?.roundToInt()
            ?: fallback
    }

    companion object {
        @JvmStatic
        fun formatValue(key: CharSequence?, value: Int): String = when (key?.toString()) {
            "cheatTimewarpValue" -> String.format(Locale.US, "%.2fx", value / 100f)
            "cheatArChangerValue", "cheatCsChangerValue" -> String.format(Locale.US, "%.2f", value / 100f)
            "cheatAimCorrectionStrength" -> "$value%"
            else -> value.toString()
        }
    }
}
