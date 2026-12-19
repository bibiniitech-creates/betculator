package com.bibiniitech.betculator.data

import android.content.Context
import com.bibiniitech.betculator.engine.ModelAccuracyConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
  DARK("Dark"),
  LIGHT("Light"),
  SYSTEM("System"),
}

enum class AppAccentTheme(
  val label: String,
  val primaryHex: Long,
  val secondaryHex: Long,
) {
  EMERALD("Pitch Emerald", 0xFF10B981, 0xFF38BDF8),
  CYAN("Electric Cyan", 0xFF06B6D4, 0xFF818CF8),
  GOLD("Royal Gold", 0xFFF59E0B, 0xFF10B981),
  CRIMSON("Matchday Red", 0xFFF43F5E, 0xFFF59E0B),
  VIOLET("Ultraviolet", 0xFF8B5CF6, 0xFF22D3EE),
}

data class AppPreferences(
  val sharedFeedUrl: String = "",
  val footballDataApiKey: String = "",
  val apiFootballKey: String = "",
  val oddsApiKey: String = "",
  val xgBlendWeight: Double = 0.65,
  val marketCalibrationBlend: Double = 0.15,
  val eloAnchorStrength: Double = 0.22,
  val enableDixonColesCorrection: Boolean = true,
  val enableSmallSampleShrinkage: Boolean = true,
  val strictValueThresholdPct: Double = 3.0,
  val calibrationTemperature: Double = 1.0,
  val themeMode: ThemeMode = ThemeMode.DARK,
  val accentTheme: AppAccentTheme = AppAccentTheme.EMERALD,
  val lastSyncStatus: String = "45 leagues cached offline • Ready",
  val lastSyncEpochMs: Long = 0L,
  val autoSyncEnabled: Boolean = true,
  val disclaimerDismissed: Boolean = false,
  val pinnedLeagueIds: Set<String> = DEFAULT_PINNED_LEAGUES,
  val hideDemoFixturesWhenLive: Boolean = true,
  val virtualBankroll: Double = 1000.0,
  val notificationsEnabled: Boolean = false,
  val feedGeneratedAtUtc: String = "",
) {
  companion object {
    val DEFAULT_PINNED_LEAGUES = setOf("gpl", "epl", "ucl", "laliga", "seriea")
  }

  fun toAccuracyConfig(): ModelAccuracyConfig = ModelAccuracyConfig(
    xgBlendWeight = xgBlendWeight,
    marketCalibrationBlend = marketCalibrationBlend,
    eloAnchorStrength = eloAnchorStrength,
    enableDixonColesCorrection = enableDixonColesCorrection,
    enableSmallSampleShrinkage = enableSmallSampleShrinkage,
    strictValueThresholdPct = strictValueThresholdPct,
    calibrationTemperature = calibrationTemperature,
  )
}

class PreferencesStore(context: Context) {

  private val prefs = context.getSharedPreferences("betculator_prefs", Context.MODE_PRIVATE)

  private val _state = MutableStateFlow(load())
  val state: StateFlow<AppPreferences> = _state.asStateFlow()

  private fun load(): AppPreferences = AppPreferences(
    sharedFeedUrl = prefs.getString(KEY_SHARED_FEED_URL, DEFAULT_SHARED_FEED_URL)
      ?.ifBlank { DEFAULT_SHARED_FEED_URL } ?: DEFAULT_SHARED_FEED_URL,
    footballDataApiKey = SecureCredentialCipher.decrypt(prefs.getString(KEY_FOOTBALL_DATA, "") ?: ""),
    apiFootballKey = SecureCredentialCipher.decrypt(prefs.getString(KEY_API_FOOTBALL, "") ?: ""),
    oddsApiKey = SecureCredentialCipher.decrypt(prefs.getString(KEY_ODDS_API, "") ?: ""),
    xgBlendWeight = prefs.getFloat(KEY_XG_WEIGHT, 0.65f).toDouble(),
    marketCalibrationBlend = prefs.getFloat(KEY_MARKET_BLEND, 0.15f).toDouble(),
    eloAnchorStrength = prefs.getFloat(KEY_ELO_ANCHOR, 0.22f).toDouble(),
    enableDixonColesCorrection = prefs.getBoolean(KEY_ENABLE_DC, true),
    enableSmallSampleShrinkage = prefs.getBoolean(KEY_ENABLE_SHRINKAGE, true),
    strictValueThresholdPct = prefs.getFloat(KEY_EDGE_THRESHOLD, 3.0f).toDouble(),
    calibrationTemperature = prefs.getFloat(KEY_CALIBRATION_TEMP, 1.0f).toDouble().coerceIn(0.60, 1.30),
    themeMode = runCatching {
      ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name) ?: ThemeMode.DARK.name)
    }.getOrDefault(ThemeMode.DARK),
    accentTheme = runCatching {
      AppAccentTheme.valueOf(prefs.getString(KEY_ACCENT_THEME, AppAccentTheme.EMERALD.name) ?: AppAccentTheme.EMERALD.name)
    }.getOrDefault(AppAccentTheme.EMERALD),
    lastSyncStatus = prefs.getString(KEY_LAST_SYNC, "45 leagues cached offline • Ready")
      ?: "45 leagues cached offline • Ready",
    lastSyncEpochMs = prefs.getLong(KEY_LAST_SYNC_EPOCH, 0L),
    autoSyncEnabled = prefs.getBoolean(KEY_AUTO_SYNC_ENABLED, true),
    disclaimerDismissed = prefs.getBoolean(KEY_DISCLAIMER, false),
    pinnedLeagueIds = prefs.getStringSet(KEY_PINNED_LEAGUES, null)?.toSet()
      ?: AppPreferences.DEFAULT_PINNED_LEAGUES,
    hideDemoFixturesWhenLive = prefs.getBoolean(KEY_HIDE_DEMO_WHEN_LIVE, true),
    virtualBankroll = prefs.getFloat(KEY_VIRTUAL_BANKROLL, 1000f).toDouble(),
    notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, false),
    feedGeneratedAtUtc = prefs.getString(KEY_FEED_GENERATED_UTC, "") ?: "",
  )

  fun setSharedFeedUrl(url: String) {
    prefs.edit().putString(KEY_SHARED_FEED_URL, url.trim()).apply()
    _state.value = load()
  }

  fun saveApiKeys(
    footballDataKey: String,
    apiFootballKey: String,
    oddsApiKey: String,
  ) {
    prefs.edit()
      .putString(KEY_FOOTBALL_DATA, SecureCredentialCipher.encrypt(footballDataKey))
      .putString(KEY_API_FOOTBALL, SecureCredentialCipher.encrypt(apiFootballKey))
      .putString(KEY_ODDS_API, SecureCredentialCipher.encrypt(oddsApiKey))
      .apply()
    _state.value = load()
  }

  fun setXgBlendWeight(weight: Double) {
    prefs.edit().putFloat(KEY_XG_WEIGHT, weight.coerceIn(0.0, 1.0).toFloat()).apply()
    _state.value = load()
  }

  fun setMarketCalibrationBlend(weight: Double) {
    prefs.edit().putFloat(KEY_MARKET_BLEND, weight.coerceIn(0.0, 0.40).toFloat()).apply()
    _state.value = load()
  }

  fun setEloAnchorStrength(strength: Double) {
    prefs.edit().putFloat(KEY_ELO_ANCHOR, strength.coerceIn(0.0, 0.40).toFloat()).apply()
    _state.value = load()
  }

  fun setEnableDixonColes(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_ENABLE_DC, enabled).apply()
    _state.value = load()
  }

  fun setEnableSmallSampleShrinkage(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_ENABLE_SHRINKAGE, enabled).apply()
    _state.value = load()
  }

  fun setStrictValueThreshold(thresholdPct: Double) {
    prefs.edit().putFloat(KEY_EDGE_THRESHOLD, thresholdPct.coerceIn(1.0, 10.0).toFloat()).apply()
    _state.value = load()
  }

  fun setCalibrationTemperature(temperature: Double) {
    prefs.edit().putFloat(KEY_CALIBRATION_TEMP, temperature.coerceIn(0.60, 1.30).toFloat()).apply()
    _state.value = load()
  }

  fun setThemeMode(mode: ThemeMode) {
    prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    _state.value = load()
  }

  fun setAccentTheme(accent: AppAccentTheme) {
    prefs.edit().putString(KEY_ACCENT_THEME, accent.name).apply()
    _state.value = load()
  }

  fun setLastSyncStatus(status: String, recordTimestamp: Boolean = true) {
    prefs.edit().apply {
      putString(KEY_LAST_SYNC, status)
      if (recordTimestamp) putLong(KEY_LAST_SYNC_EPOCH, System.currentTimeMillis())
    }.apply()
    _state.value = load()
  }

  fun setAutoSyncEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_AUTO_SYNC_ENABLED, enabled).apply()
    _state.value = load()
  }

  fun dismissDisclaimer() {
    prefs.edit().putBoolean(KEY_DISCLAIMER, true).apply()
    _state.value = load()
  }

  fun togglePinnedLeague(leagueId: String) {
    val current = _state.value.pinnedLeagueIds.toMutableSet()
    if (!current.add(leagueId)) {
      current.remove(leagueId)
    }
    prefs.edit().putStringSet(KEY_PINNED_LEAGUES, current).apply()
    _state.value = load()
  }

  fun setHideDemoFixturesWhenLive(hide: Boolean) {
    prefs.edit().putBoolean(KEY_HIDE_DEMO_WHEN_LIVE, hide).apply()
    _state.value = load()
  }

  fun setVirtualBankroll(bankroll: Double) {
    prefs.edit().putFloat(KEY_VIRTUAL_BANKROLL, bankroll.coerceIn(10.0, 1_000_000.0).toFloat()).apply()
    _state.value = load()
  }

  fun setNotificationsEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
    _state.value = load()
  }

  fun setFeedGeneratedAtUtc(isoUtc: String) {
    if (isoUtc.isBlank()) return
    prefs.edit().putString(KEY_FEED_GENERATED_UTC, isoUtc.trim()).apply()
    _state.value = load()
  }

  fun getSeedVersion(): Int = prefs.getInt(KEY_SEED_VERSION, 0)

  fun setSeedVersion(version: Int) {
    prefs.edit().putInt(KEY_SEED_VERSION, version).apply()
  }

  companion object {
    /**
     * Optional built-in GitHub raw feed URL for zero-setup multi-user production builds.
     * Example: "https://raw.githubusercontent.com/<YOUR_USERNAME>/<YOUR_REPO>/main/feed/betculator_feed.json"
     */
    const val DEFAULT_SHARED_FEED_URL =
      "https://raw.githubusercontent.com/bibiniitech-creates/betculator/main/feed/betculator_feed.json"

    private const val KEY_SHARED_FEED_URL = "shared_cache_feed_url"
    private const val KEY_FOOTBALL_DATA = "api_football_data_org"
    private const val KEY_API_FOOTBALL = "api_football_sports"
    private const val KEY_ODDS_API = "api_the_odds"
    private const val KEY_XG_WEIGHT = "xg_blend_weight"
    private const val KEY_MARKET_BLEND = "market_calibration_blend"
    private const val KEY_ELO_ANCHOR = "elo_anchor_strength"
    private const val KEY_ENABLE_DC = "enable_dixon_coles"
    private const val KEY_ENABLE_SHRINKAGE = "enable_small_sample_shrinkage"
    private const val KEY_EDGE_THRESHOLD = "strict_value_threshold_pct"
    private const val KEY_CALIBRATION_TEMP = "calibration_temperature"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_ACCENT_THEME = "accent_theme"
    private const val KEY_LAST_SYNC = "last_sync_status"
    private const val KEY_LAST_SYNC_EPOCH = "last_sync_epoch_ms"
    private const val KEY_AUTO_SYNC_ENABLED = "auto_sync_enabled"
    private const val KEY_DISCLAIMER = "disclaimer_dismissed"
    private const val KEY_SEED_VERSION = "seed_data_version"
    private const val KEY_PINNED_LEAGUES = "pinned_league_ids"
    private const val KEY_HIDE_DEMO_WHEN_LIVE = "hide_demo_when_live"
    private const val KEY_VIRTUAL_BANKROLL = "virtual_bankroll"
    private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
    private const val KEY_FEED_GENERATED_UTC = "feed_generated_at_utc"
  }
}
