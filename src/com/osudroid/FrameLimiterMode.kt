package com.osudroid

import androidx.annotation.StringRes
import com.osudroid.resources.R

/**
 * GL redraw cap. Gameplay logic updates are configured separately, and VSync is controlled independently.
 */
enum class FrameLimiterMode(
    /**
     * The value stored in preferences.
     */
    @JvmField
    val value: Int,

    /**
     * The name shown in settings.
     */
    @JvmField
    @field:StringRes
    val nameResId: Int
) {
    /**
     * Cap updates to the display refresh rate.
     */
    MatchRefreshRate(-10, R.string.opt_frame_limiter_match_refresh_rate),

    /**
     * Fixed update caps.
     */
    Fps60(60, R.string.opt_frame_limiter_60fps),
    Fps90(90, R.string.opt_frame_limiter_90fps),
    Fps120(120, R.string.opt_frame_limiter_120fps),
    Fps144(144, R.string.opt_frame_limiter_144fps),
    Fps185(185, R.string.opt_frame_limiter_185fps),
    Fps240(240, R.string.opt_frame_limiter_240fps),
    Fps360(360, R.string.opt_frame_limiter_360fps),
    Fps500(500, R.string.opt_frame_limiter_500fps),
    Fps1000(1000, R.string.opt_frame_limiter_1000fps);

    /**
     * Target update rate in Hz, or 0 to match the display refresh rate.
     */
    val targetFps get() = if (this == MatchRefreshRate) 0 else value

    companion object {
        /**
         * Parses a stored value, falling back to [MatchRefreshRate] for anything unknown.
         * Legacy values from the old limiter are mapped conservatively.
         */
        @JvmStatic
        fun parse(value: String?): FrameLimiterMode {
            return when (value) {
                // Legacy VSync / low-latency / refresh-multiple modes.
                "1", "-1", "2", "4", "8" -> MatchRefreshRate
                // Legacy "basically unlimited" mode.
                "0" -> Fps1000
                else -> entries.find { it.value.toString() == value } ?: MatchRefreshRate
            }
        }
    }
}
