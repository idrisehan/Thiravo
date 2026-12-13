package com.thiravo.player.data.repository

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class PlayerOrientationMode(val label: String) {
    AUTO_VIDEO("Auto"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait"),
    SYSTEM("System");

    companion object {
        fun fromName(raw: String?): PlayerOrientationMode {
            return entries.firstOrNull { it.name == raw } ?: AUTO_VIDEO
        }
    }
}

data class ThiravoPreferences(
    val isGridView: Boolean = false,
    val mergeDuplicateFolders: Boolean = true,
    val hideShortClips: Boolean = true,
    val showContinueWatching: Boolean = true,
    val excludedFolders: Set<String> = emptySet(),
    val orientationMode: PlayerOrientationMode = PlayerOrientationMode.AUTO_VIDEO,
    val autoplayNext: Boolean = true,
    val preferSoftwareDecoder: Boolean = false,
    val autoPipEnabled: Boolean = true,
    val enableSwipeGestures: Boolean = true,
    val enableHorizontalScrub: Boolean = true,
    val doubleTapSeekSeconds: Int = 10,
    val longPressBoostSpeed: Float = 2.0f,
    val subtitleScale: Float = 1.0f,
    val subtitleBottomPaddingDp: Int = 28,
    val subtitleBgOpacity: Float = 0.45f,
    val subtitleBold: Boolean = false,
    val backgroundAudioEnabled: Boolean = false,
    val savedPlayerBrightness: Float = -1f
)

class PlayerPreferencesStore(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        "thiravo_user_preferences",
        Context.MODE_PRIVATE
    )

    private val _preferences = MutableStateFlow(readFromPrefs())
    val preferences: StateFlow<ThiravoPreferences> = _preferences.asStateFlow()

    private fun readFromPrefs(): ThiravoPreferences {
        val excluded = prefs.getStringSet(KEY_EXCLUDED_FOLDERS, emptySet())?.toSet() ?: emptySet()

        return ThiravoPreferences(
            isGridView = prefs.getBoolean(KEY_GRID_VIEW, false),
            mergeDuplicateFolders = prefs.getBoolean(KEY_MERGE_FOLDERS, true),
            hideShortClips = prefs.getBoolean(KEY_HIDE_SHORT_CLIPS, true),
            showContinueWatching = prefs.getBoolean(KEY_SHOW_CONTINUE, true),
            excludedFolders = excluded,
            orientationMode = PlayerOrientationMode.fromName(prefs.getString(KEY_ORIENTATION_MODE, null)),
            autoplayNext = prefs.getBoolean(KEY_AUTOPLAY_NEXT, true),
            preferSoftwareDecoder = prefs.getBoolean(KEY_PREFER_SW_DECODER, false),
            autoPipEnabled = prefs.getBoolean(KEY_AUTO_PIP, true),
            enableSwipeGestures = prefs.getBoolean(KEY_SWIPE_GESTURES, true),
            enableHorizontalScrub = prefs.getBoolean(KEY_HORIZONTAL_SCRUB, true),
            doubleTapSeekSeconds = prefs.getInt(KEY_DOUBLE_TAP_SEC, 10).coerceIn(5, 60),
            longPressBoostSpeed = prefs.getFloat(KEY_LONG_PRESS_SPEED, 2.0f).coerceIn(1.25f, 3.0f),
            subtitleScale = prefs.getFloat(KEY_SUB_SCALE, 1.0f).coerceIn(0.75f, 2.0f),
            subtitleBottomPaddingDp = prefs.getInt(KEY_SUB_PADDING, 28).coerceIn(8, 120),
            subtitleBgOpacity = prefs.getFloat(KEY_SUB_BG_OPACITY, 0.45f).coerceIn(0f, 0.9f),
            subtitleBold = prefs.getBoolean(KEY_SUB_BOLD, false),
            backgroundAudioEnabled = prefs.getBoolean(KEY_BG_AUDIO, false),
            savedPlayerBrightness = prefs.getFloat(KEY_PLAYER_BRIGHTNESS, -1f)
        )
    }

    fun setGridView(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GRID_VIEW, enabled).apply()
        _preferences.update { it.copy(isGridView = enabled) }
    }

    fun setMergeDuplicateFolders(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MERGE_FOLDERS, enabled).apply()
        _preferences.update { it.copy(mergeDuplicateFolders = enabled) }
    }

    fun setHideShortClips(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_SHORT_CLIPS, enabled).apply()
        _preferences.update { it.copy(hideShortClips = enabled) }
    }

    fun setShowContinueWatching(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_CONTINUE, enabled).apply()
        _preferences.update { it.copy(showContinueWatching = enabled) }
    }

    fun toggleFolderVisibility(folderKey: String) {
        val current = _preferences.value.excludedFolders
        val updated = if (folderKey in current) current - folderKey else current + folderKey
        prefs.edit().putStringSet(KEY_EXCLUDED_FOLDERS, updated).apply()
        _preferences.update { it.copy(excludedFolders = updated) }
    }

    fun setExcludedFolders(excluded: Set<String>) {
        prefs.edit().putStringSet(KEY_EXCLUDED_FOLDERS, excluded).apply()
        _preferences.update { it.copy(excludedFolders = excluded) }
    }

    fun setOrientationMode(mode: PlayerOrientationMode) {
        prefs.edit().putString(KEY_ORIENTATION_MODE, mode.name).apply()
        _preferences.update { it.copy(orientationMode = mode) }
    }

    fun setAutoplayNext(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTOPLAY_NEXT, enabled).apply()
        _preferences.update { it.copy(autoplayNext = enabled) }
    }

    fun setPreferSoftwareDecoder(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PREFER_SW_DECODER, enabled).apply()
        _preferences.update { it.copy(preferSoftwareDecoder = enabled) }
    }

    fun setAutoPipEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_PIP, enabled).apply()
        _preferences.update { it.copy(autoPipEnabled = enabled) }
    }

    fun setEnableSwipeGestures(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SWIPE_GESTURES, enabled).apply()
        _preferences.update { it.copy(enableSwipeGestures = enabled) }
    }

    fun setEnableHorizontalScrub(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HORIZONTAL_SCRUB, enabled).apply()
        _preferences.update { it.copy(enableHorizontalScrub = enabled) }
    }

    fun setDoubleTapSeekSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(5, 60)
        prefs.edit().putInt(KEY_DOUBLE_TAP_SEC, clamped).apply()
        _preferences.update { it.copy(doubleTapSeekSeconds = clamped) }
    }

    fun setLongPressBoostSpeed(speed: Float) {
        val clamped = speed.coerceIn(1.25f, 3.0f)
        prefs.edit().putFloat(KEY_LONG_PRESS_SPEED, clamped).apply()
        _preferences.update { it.copy(longPressBoostSpeed = clamped) }
    }

    fun setSubtitleScale(scale: Float) {
        val clamped = scale.coerceIn(0.75f, 2.0f)
        prefs.edit().putFloat(KEY_SUB_SCALE, clamped).apply()
        _preferences.update { it.copy(subtitleScale = clamped) }
    }

    fun setSubtitleBottomPaddingDp(paddingDp: Int) {
        val clamped = paddingDp.coerceIn(8, 120)
        prefs.edit().putInt(KEY_SUB_PADDING, clamped).apply()
        _preferences.update { it.copy(subtitleBottomPaddingDp = clamped) }
    }

    fun setSubtitleBgOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0f, 0.9f)
        prefs.edit().putFloat(KEY_SUB_BG_OPACITY, clamped).apply()
        _preferences.update { it.copy(subtitleBgOpacity = clamped) }
    }

    fun setSubtitleBold(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SUB_BOLD, enabled).apply()
        _preferences.update { it.copy(subtitleBold = enabled) }
    }

    fun setBackgroundAudioEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BG_AUDIO, enabled).apply()
        _preferences.update { it.copy(backgroundAudioEnabled = enabled) }
    }

    fun setSavedPlayerBrightness(brightness: Float) {
        val clamped = if (brightness < 0f) -1f else brightness.coerceIn(0.01f, 1.0f)
        prefs.edit().putFloat(KEY_PLAYER_BRIGHTNESS, clamped).apply()
        _preferences.update { it.copy(savedPlayerBrightness = clamped) }
    }

    companion object {
        private const val KEY_GRID_VIEW = "pref_grid_view"
        private const val KEY_MERGE_FOLDERS = "pref_merge_folders"
        private const val KEY_HIDE_SHORT_CLIPS = "pref_hide_short_clips"
        private const val KEY_SHOW_CONTINUE = "pref_show_continue"
        private const val KEY_EXCLUDED_FOLDERS = "pref_excluded_folders"
        private const val KEY_ORIENTATION_MODE = "pref_orientation_mode"
        private const val KEY_AUTOPLAY_NEXT = "pref_autoplay_next"
        private const val KEY_PREFER_SW_DECODER = "pref_prefer_sw_decoder"
        private const val KEY_AUTO_PIP = "pref_auto_pip"
        private const val KEY_SWIPE_GESTURES = "pref_swipe_gestures"
        private const val KEY_HORIZONTAL_SCRUB = "pref_horizontal_scrub"
        private const val KEY_DOUBLE_TAP_SEC = "pref_double_tap_sec"
        private const val KEY_LONG_PRESS_SPEED = "pref_long_press_speed"
        private const val KEY_SUB_SCALE = "pref_sub_scale"
        private const val KEY_SUB_PADDING = "pref_sub_padding"
        private const val KEY_SUB_BG_OPACITY = "pref_sub_bg_opacity"
        private const val KEY_SUB_BOLD = "pref_sub_bold"
        private const val KEY_BG_AUDIO = "pref_bg_audio"
        private const val KEY_PLAYER_BRIGHTNESS = "pref_player_brightness"
    }
}