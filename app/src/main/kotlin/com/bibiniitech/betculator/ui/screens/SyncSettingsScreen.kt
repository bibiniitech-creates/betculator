package com.bibiniitech.betculator.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bibiniitech.betculator.data.AppAccentTheme
import com.bibiniitech.betculator.data.SeedDataProvider
import com.bibiniitech.betculator.data.ThemeMode
import com.bibiniitech.betculator.data.sync.BetculatorNotificationHelper
import com.bibiniitech.betculator.ui.BetculatorUiState
import com.bibiniitech.betculator.ui.components.CleanSegmentedControl
import com.bibiniitech.betculator.ui.components.MetricInfoButton
import com.bibiniitech.betculator.ui.components.SectionHeader
import com.bibiniitech.betculator.ui.components.num2
import com.bibiniitech.betculator.ui.theme.PitchAmber
import kotlin.math.roundToInt

@Composable
fun SyncSettingsScreen(
  state: BetculatorUiState,
  onSelectThemeMode: (ThemeMode) -> Unit,
  onSelectAccentTheme: (AppAccentTheme) -> Unit,
  onSetXgWeight: (Double) -> Unit,
  onSetMarketBlend: (Double) -> Unit,
  onSetEloAnchor: (Double) -> Unit,
  onSetEnableDixonColes: (Boolean) -> Unit,
  onSetEnableShrinkage: (Boolean) -> Unit,
  onSetEdgeThreshold: (Double) -> Unit,
  onSetCalibrationTemperature: (Double) -> Unit,
  onSaveSharedFeedUrl: (String) -> Unit,
  onSyncSharedFeed: (String) -> Unit,
  onSetAutoSyncEnabled: (Boolean) -> Unit,
  onSetHideDemoWhenLive: (Boolean) -> Unit,
  onSetVirtualBankroll: (Double) -> Unit,
  onSetNotificationsEnabled: (Boolean) -> Unit,
  onSaveApiKeys: (String, String, String) -> Unit,
  onSyncFootballData: (String, String) -> Unit,
  onSyncApiFootball: (Int, String, String) -> Unit,
  onSyncTheOddsApi: (String) -> Unit,
) {
  val context = LocalContext.current
  val prefs = state.preferences
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  var sharedFeedUrl by remember(prefs.sharedFeedUrl) { mutableStateOf(prefs.sharedFeedUrl) }
  var bankrollText by remember(prefs.virtualBankroll) { mutableStateOf(prefs.virtualBankroll.toInt().toString()) }
  var fdKey by remember(prefs.footballDataApiKey) { mutableStateOf(prefs.footballDataApiKey) }
  var apiFootballKey by remember(prefs.apiFootballKey) { mutableStateOf(prefs.apiFootballKey) }
  var oddsKey by remember(prefs.oddsApiKey) { mutableStateOf(prefs.oddsApiKey) }

  val notifPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    onSetNotificationsEnabled(granted)
  }

  var selectedCompetition by remember { mutableStateOf(SeedDataProvider.syncCompetitions.first()) }
  var showCompetitionPicker by remember { mutableStateOf(false) }
  var expandApiKeys by remember { mutableStateOf(false) }
  var expandLeagueParams by remember { mutableStateOf(false) }

  if (showCompetitionPicker) {
    LeagueBrowserDialog(
      title = "Select Competition (${state.leagues.size})",
      leagues = state.leagues,
      selectedLeagueId = selectedCompetition.leagueId,
      includeAllOption = false,
      onDismiss = { showCompetitionPicker = false },
      onSelect = { leagueId ->
        SeedDataProvider.syncCompetitions.firstOrNull { it.leagueId == leagueId }?.let {
          selectedCompetition = it
        }
        showCompetitionPicker = false
      },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      SectionHeader(
        title = "Settings & Accuracy",
        subtitle = "Customize theme, boost model calibration, and sync live feeds",
      )
    }

    // 1. Appearance & Color Theme Card
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Palette, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
            Text("Appearance & Color Theme", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
          }

          val modes = ThemeMode.entries
          CleanSegmentedControl(
            options = modes.map { it.label },
            selectedIndex = modes.indexOf(prefs.themeMode).coerceAtLeast(0),
            onSelect = { idx -> onSelectThemeMode(modes[idx]) },
          )

          Text(
            text = "Accent Palette: ${prefs.accentTheme.label}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AppAccentTheme.entries.forEach { accent ->
              val selected = prefs.accentTheme == accent
              val swatchColor = Color(accent.primaryHex)
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { onSelectAccentTheme(accent) }
                  .padding(horizontal = 4.dp, vertical = 4.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(
                      width = if (selected) 2.5.dp else 1.dp,
                      color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                      shape = CircleShape,
                    ),
                  contentAlignment = Alignment.Center,
                ) {
                  if (selected) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = "Selected",
                      tint = Color.White,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = accent.label.substringBefore(" "),
                  style = MaterialTheme.typography.labelSmall,
                  color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }

    // 2. Accuracy Boosters Card
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.AutoGraph, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
            Column {
              Text("Model Accuracy Boosters", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
              Text(
                text = "Live-recalculates every fixture & Match Lab probability",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          // Market Calibration Blend
          val mktPct = (prefs.marketCalibrationBlend * 100.0).roundToInt()
          Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Market Anchor Blend (Sharp Odds)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                MetricInfoButton(
                  title = "Market Anchor Blend",
                  explanation = "Blends Betculator's Poisson/Elo probabilities with devigged bookmaker consensus. A 15%–25% blend usually improves calibration by capturing late squad news not yet in season stats.",
                )
              }
              Text("$mktPct%", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = primary)
            }
            Text(
              text = "Blends statistical 1X2 with devigged market odds to catch late news & reduce Brier error.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
              value = prefs.marketCalibrationBlend.toFloat(),
              onValueChange = { onSetMarketBlend(it.toDouble()) },
              valueRange = 0f..0.40f,
              steps = 7,
            )
          }

          // xG Weight
          val xgPct = (prefs.xgBlendWeight * 100.0).roundToInt()
          Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("Expected Goals (xG) Weight", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
              Text("$xgPct%", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = primary)
            }
            Text(
              text = "Prioritizes shot quality over raw goals where xG is tracked.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
              value = prefs.xgBlendWeight.toFloat(),
              onValueChange = { onSetXgWeight(it.toDouble()) },
              valueRange = 0f..1f,
              steps = 9,
            )
          }

          // Elo Anchor Strength presets
          Text("Dynamic Elo Anchor Strength", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.0 to "Off", 0.22 to "Balanced", 0.35 to "Strong").forEach { (valNum, lbl) ->
              FilterChip(
                selected = kotlin.math.abs(prefs.eloAnchorStrength - valNum) < 0.04,
                onClick = { onSetEloAnchor(valNum) },
                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.weight(1f),
              )
            }
          }

          // Strict Value Edge Filter Threshold
          Text("Value Edge Threshold", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(3.0 to "Standard (+3%)", 5.0 to "Strict (+5%)", 7.0 to "Sniper (+7%)").forEach { (thr, lbl) ->
              FilterChip(
                selected = kotlin.math.abs(prefs.strictValueThresholdPct - thr) < 0.5,
                onClick = { onSetEdgeThreshold(thr) },
                label = { Text(lbl, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                modifier = Modifier.weight(1f),
              )
            }
          }

          // Calibration Temperature (Auto-Tune τ)
          val tau = prefs.calibrationTemperature
          val tauTag = when {
            tau < 0.96 -> "Softened"
            tau > 1.04 -> "Sharpened"
            else -> "Neutral"
          }
          Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Calibration Temperature (τ)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                MetricInfoButton(
                  title = "Probability Temperature (τ)",
                  explanation = "Set automatically by Auto-Tune or manually adjusted. Values below 1.00 soften overconfident favorites; values above 1.00 sharpen conservative forecasts; 1.00 is raw neutral output.",
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = "${String.format(java.util.Locale.US, "%.2f", tau)} ($tauTag)",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = primary,
                )
                if (kotlin.math.abs(tau - 1.0) > 0.01) {
                  OutlinedButton(
                    onClick = { onSetCalibrationTemperature(1.0) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(26.dp),
                    shape = RoundedCornerShape(8.dp),
                  ) {
                    Text("Reset", style = MaterialTheme.typography.labelSmall)
                  }
                }
              }
            }
            Slider(
              value = tau.toFloat().coerceIn(0.65f, 1.25f),
              onValueChange = { onSetCalibrationTemperature((it * 20f).roundToInt() / 20.0) },
              valueRange = 0.65f..1.25f,
              steps = 11,
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          SettingSwitchRow(
            title = "Dixon-Coles Low-Score Correction",
            subtitle = "Adjusts 0–0, 1–0, 0–1, 1–1 correlation (higher draw accuracy)",
            checked = prefs.enableDixonColesCorrection,
            onCheckedChange = onSetEnableDixonColes,
          )
          SettingSwitchRow(
            title = "Small-Sample Shrinkage Guard",
            subtitle = "Prevents early-season 3-match flukes from skewing ratings",
            checked = prefs.enableSmallSampleShrinkage,
            onCheckedChange = onSetEnableShrinkage,
          )
        }
      }
    }

    // 3. Live Data Sync Card (Clean + Collapsible API Keys)
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.CloudSync, contentDescription = null, tint = secondary, modifier = Modifier.size(20.dp))
            Column {
              Text("Live Data Sync", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
              Text(
                text = prefs.lastSyncStatus,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          // Multi-User Shared Cache Feed (Free-Tier Scale!)
          OutlinedTextField(
            value = sharedFeedUrl,
            onValueChange = { sharedFeedUrl = it },
            label = { Text("Shared Cache Feed URL (GitHub Pages / Supabase JSON)") },
            placeholder = { Text("https://…/feed/betculator_feed.json") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { onSyncSharedFeed(sharedFeedUrl) },
              enabled = !state.isSyncing && sharedFeedUrl.isNotBlank(),
              modifier = Modifier
                .weight(1f)
                .height(40.dp),
              shape = RoundedCornerShape(10.dp),
            ) {
              Text("Sync Shared Feed", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
            }
            OutlinedButton(
              onClick = { onSaveSharedFeedUrl(sharedFeedUrl) },
              enabled = sharedFeedUrl.isNotBlank(),
              modifier = Modifier.height(40.dp),
              shape = RoundedCornerShape(10.dp),
            ) {
              Text("Save URL", style = MaterialTheme.typography.labelSmall)
            }
          }

          SettingSwitchRow(
            title = "Auto-Sync & Auto-Settle (Every 8h)",
            subtitle = "Silently fetches shared feed on Wi-Fi/data & settles finished logs",
            checked = prefs.autoSyncEnabled,
            onCheckedChange = onSetAutoSyncEnabled,
          )
          SettingSwitchRow(
            title = "Hide Offline Demo Fixtures When Live",
            subtitle = "Shows only real synced matches once the shared feed has loaded",
            checked = prefs.hideDemoFixturesWhenLive,
            onCheckedChange = onSetHideDemoWhenLive,
          )
          SettingSwitchRow(
            title = "Match Kickoff, Injury & Value Alerts",
            subtitle = "Local notifications for saved match kickoffs, key injuries & edges",
            checked = prefs.notificationsEnabled,
            onCheckedChange = { wantEnabled ->
              if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !BetculatorNotificationHelper.hasNotificationPermission(context)
              ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              } else {
                onSetNotificationsEnabled(wantEnabled)
              }
            },
          )

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
            OutlinedTextField(
              value = bankrollText,
              onValueChange = { s -> if (s.length <= 7 && s.all(Char::isDigit)) bankrollText = s },
              label = { Text("Virtual Bankroll (for ¼-Kelly Sizing)") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(10.dp),
            )
            OutlinedButton(
              onClick = { bankrollText.toDoubleOrNull()?.let(onSetVirtualBankroll) },
              modifier = Modifier.height(48.dp),
              shape = RoundedCornerShape(10.dp),
            ) {
              Text("Save", style = MaterialTheme.typography.labelSmall)
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          Surface(
            onClick = { showCompetitionPicker = true },
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Target Competition", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                  text = "${selectedCompetition.displayName} (${selectedCompetition.region})",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
            }
          }

          if (state.isSyncing) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = primary)
              Text("Syncing ${selectedCompetition.displayName}…", style = MaterialTheme.typography.bodySmall)
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = {
                selectedCompetition.footballDataCode?.let { code ->
                  onSyncFootballData(code, selectedCompetition.leagueId)
                }
              },
              enabled = !state.isSyncing && selectedCompetition.footballDataCode != null,
              modifier = Modifier
                .weight(1f)
                .height(40.dp),
              shape = RoundedCornerShape(10.dp),
            ) {
              Text(
                text = selectedCompetition.footballDataCode?.let { "FD ($it)" } ?: "FD N/A",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
              )
            }
            OutlinedButton(
              onClick = {
                selectedCompetition.apiFootballId?.let { apiId ->
                  onSyncApiFootball(apiId, selectedCompetition.leagueId, selectedCompetition.displayName)
                }
              },
              enabled = !state.isSyncing && selectedCompetition.apiFootballId != null,
              modifier = Modifier
                .weight(1f)
                .height(40.dp),
              shape = RoundedCornerShape(10.dp),
            ) {
              Text(
                text = selectedCompetition.apiFootballId?.let { "API-F (#$it)" } ?: "API-F N/A",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
              )
            }
            OutlinedButton(
              onClick = { selectedCompetition.oddsApiSportKey?.let(onSyncTheOddsApi) },
              enabled = !state.isSyncing && selectedCompetition.oddsApiSportKey != null,
              modifier = Modifier
                .weight(1f)
                .height(40.dp),
              shape = RoundedCornerShape(10.dp),
            ) {
              Text(
                text = if (selectedCompetition.oddsApiSportKey != null) "Odds API" else "Odds N/A",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          // Collapsible Free API Keys section
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { expandApiKeys = !expandApiKeys }
              .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Key, contentDescription = null, tint = secondary, modifier = Modifier.size(18.dp))
              Text("Configure Personal Free API Keys", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            }
            Icon(if (expandApiKeys) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
          }

          if (expandApiKeys) {
            OutlinedTextField(
              value = fdKey,
              onValueChange = { fdKey = it },
              label = { Text("football-data.org Token") },
              visualTransformation = PasswordVisualTransformation(),
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
            )
            OutlinedTextField(
              value = apiFootballKey,
              onValueChange = { apiFootballKey = it },
              label = { Text("API-Football Key (Ghana PL & Global)") },
              visualTransformation = PasswordVisualTransformation(),
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
            )
            OutlinedTextField(
              value = oddsKey,
              onValueChange = { oddsKey = it },
              label = { Text("The Odds API Key (1X2 CLV)") },
              visualTransformation = PasswordVisualTransformation(),
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(10.dp),
            )
            Button(
              onClick = { onSaveApiKeys(fdKey, apiFootballKey, oddsKey) },
              modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
              shape = RoundedCornerShape(10.dp),
            ) {
              Text("Save Keys Locally", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    // 4. Collapsible Per-League Calibration Table
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { expandLeagueParams = !expandLeagueParams },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("League Calibration Constants", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
              Text(
                text = "Tap to inspect all ${state.leagues.size} league goal rates, ρ & Elo home boosts",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Icon(if (expandLeagueParams) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
          }

          if (expandLeagueParams) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            state.leagues.forEach { lg ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = lg.name,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "${lg.avgHomeGoals.num2()}/${lg.avgAwayGoals.num2()} • ρ ${lg.dixonColesRho.num2()} • +${lg.eloHomeAdvantage.toInt()}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    // 5. Concise Compliance Card
    item {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, PitchAmber.copy(alpha = 0.42f)),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Shield, contentDescription = null, tint = PitchAmber, modifier = Modifier.size(18.dp))
            Text("Responsible Analytics Notice", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
          }
          Text(
            text = "Betculator is an independent match-research companion—not a gambling operator and not affiliated with any bookmaker or sportsbook. Statistical models cannot guarantee outcomes (18+).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item { Spacer(modifier = Modifier.height(8.dp)) }
  }
}

@Composable
private fun SettingSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
      Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
