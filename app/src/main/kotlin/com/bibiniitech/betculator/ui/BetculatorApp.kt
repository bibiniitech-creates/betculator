package com.bibiniitech.betculator.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bibiniitech.betculator.R
import com.bibiniitech.betculator.ui.components.SlipLabDialog
import com.bibiniitech.betculator.ui.components.num2
import com.bibiniitech.betculator.ui.components.pct1
import com.bibiniitech.betculator.ui.components.sharePlainText
import com.bibiniitech.betculator.ui.screens.CalibrationScreen
import com.bibiniitech.betculator.ui.screens.FixturesScreen
import com.bibiniitech.betculator.ui.screens.MatchLabScreen
import com.bibiniitech.betculator.ui.screens.SyncSettingsScreen
import com.bibiniitech.betculator.ui.screens.WatchlistScreen
import com.bibiniitech.betculator.ui.theme.PitchAmber

private data class NavTab(
  val label: String,
  val icon: ImageVector,
)

@Composable
fun BetculatorApp(
  viewModel: BetculatorViewModel = viewModel(),
) {
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
  val backStack by viewModel.tabBackStack.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val primary = MaterialTheme.colorScheme.primary
  var showSlipDialog by remember { mutableStateOf(false) }

  // Proper Android system Back navigation:
  // 1) Closes Slip Lab dialog if open
  // 2) Pops tab back-stack (e.g., Lab -> Matches or Saved)
  // 3) Clears active match filters on root Matches tab before exiting
  val hasActiveMatchesFilters = uiState.searchQuery.isNotBlank() ||
    uiState.selectedLeagueFilter != "ALL" ||
    uiState.selectedDayFilter != "ALL" ||
    uiState.smartPreset != SmartMatchPreset.ALL

  BackHandler(enabled = showSlipDialog || backStack.size > 1 || selectedTab != 0 || hasActiveMatchesFilters) {
    if (showSlipDialog) {
      showSlipDialog = false
    } else {
      viewModel.handleBackPress()
    }
  }

  LaunchedEffect(Unit) {
    viewModel.snackbarEvents.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  if (showSlipDialog) {
    SlipLabDialog(
      summary = uiState.slipSummary,
      onRemoveLeg = viewModel::removeSlipLeg,
      onLogSlip = {
        viewModel.logCurrentSlip()
        showSlipDialog = false
      },
      onShareSlip = {
        viewModel.buildSlipShareText()?.let { text ->
          sharePlainText(context, "Share Slip Lab", text)
        }
      },
      onClearAll = viewModel::clearSlip,
      onDismiss = { showSlipDialog = false },
    )
  }

  val tabs = listOf(
    NavTab("Matches", Icons.Default.SportsSoccer),
    NavTab("Lab", Icons.Default.Calculate),
    NavTab("Saved", Icons.Default.Bookmark),
    NavTab("Stats", Icons.Default.Analytics),
    NavTab("Settings", Icons.Default.Tune),
  )

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { SnackbarHost(snackbarHostState) },
    bottomBar = {
      Column {
        // Floating Probabilistic Slip Summary Bar when legs are added
        if (uiState.slipSummary.legs.isNotEmpty()) {
          Surface(
            onClick = { showSlipDialog = true },
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 6.dp),
            shape = RoundedCornerShape(14.dp),
            color = primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)),
            shadowElevation = 4.dp,
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                  text = "Slip Lab • ${uiState.slipSummary.legs.size} Leg(s)",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                )
              }
              Text(
                text = "${uiState.slipSummary.combinedModelProb.pct1()} • Fair @${uiState.slipSummary.combinedFairOdds.num2()}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              )
            }
          }
        }

        NavigationBar(
          containerColor = MaterialTheme.colorScheme.surface,
          tonalElevation = 0.dp,
        ) {
          tabs.forEachIndexed { index, tab ->
            val selected = selectedTab == index
            NavigationBarItem(
              selected = selected,
              onClick = { viewModel.selectTab(index) },
              icon = {
                when {
                  index == 2 && uiState.watchlistedFixtures.isNotEmpty() -> {
                    BadgedBox(
                      badge = {
                        Badge(containerColor = primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                          Text("${uiState.watchlistedFixtures.size}")
                        }
                      },
                    ) {
                      Icon(tab.icon, contentDescription = tab.label)
                    }
                  }
                  index == 3 && uiState.pendingLogsCount > 0 -> {
                    BadgedBox(
                      badge = {
                        Badge(containerColor = PitchAmber, contentColor = MaterialTheme.colorScheme.onTertiary) {
                          Text("${uiState.pendingLogsCount}")
                        }
                      },
                    ) {
                      Icon(tab.icon, contentDescription = tab.label)
                    }
                  }
                  else -> Icon(tab.icon, contentDescription = tab.label)
                }
              },
              label = {
                Text(
                  text = tab.label,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  ),
                  maxLines = 1,
                )
              },
              colors = NavigationBarItemDefaults.colors(
                selectedIconColor = primary,
                selectedTextColor = primary,
                indicatorColor = primary.copy(alpha = 0.16f),
              ),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      // Static background watermark visible in open areas & margins on all pages
      Image(
        painter = painterResource(id = R.drawable.ic_betculator_logo_mark),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .align(Alignment.Center)
          .size(260.dp)
          .alpha(0.08f),
      )

      when (selectedTab) {
        0 -> FixturesScreen(
          state = uiState,
          onSelectLeague = viewModel::setLeagueFilter,
          onTogglePinLeague = viewModel::togglePinnedLeague,
          onSelectDay = viewModel::setDayFilter,
          onSelectPreset = viewModel::setSmartPreset,
          onSearchChange = viewModel::setSearchQuery,
          onToggleWatchlist = viewModel::toggleWatchlist,
          onQuickLog = viewModel::quickLogFixture,
          onToggleSlip = viewModel::toggleFixtureTopPickInSlip,
          onOpenInLab = viewModel::openFixtureInLab,
          onRefreshMatches = viewModel::refreshMatches,
          onDismissDisclaimer = viewModel::dismissDisclaimer,
        )
        1 -> MatchLabScreen(
          state = uiState,
          canGoBack = backStack.size > 1,
          onBackClick = { viewModel.handleBackPress() },
          onSelectLeague = viewModel::selectLabLeague,
          onSelectHomeTeam = viewModel::selectLabHomeTeam,
          onSelectAwayTeam = viewModel::selectLabAwayTeam,
          onAddCustomTeam = viewModel::addCustomTeam,
          onUpdateLab = viewModel::updateLabState,
          onUpdateHomeMods = viewModel::updateLabHomeModifiers,
          onUpdateAwayMods = viewModel::updateLabAwayModifiers,
          onSwapTeams = viewModel::swapLabTeams,
          onClearOdds = viewModel::clearLabOdds,
          onAutoFillFairOdds = viewModel::autoFillFairOdds,
          onQuickPasteOdds = viewModel::quickPasteOddsLine,
          onResetModifiers = viewModel::resetLabModifiers,
          onLogPrediction = viewModel::logCurrentLabPrediction,
          onShareForecast = {
            viewModel.buildLabShareText()?.let { text ->
              sharePlainText(context, "Share Match Forecast", text)
            }
          },
          onToggleLabPickInSlip = viewModel::toggleLabPickInSlip,
        )
        2 -> WatchlistScreen(
          state = uiState,
          onToggleWatchlist = viewModel::toggleWatchlist,
          onQuickLog = viewModel::quickLogFixture,
          onToggleSlip = viewModel::toggleFixtureTopPickInSlip,
          onOpenInLab = viewModel::openFixtureInLab,
          onBrowseFixtures = { viewModel.selectTab(0) },
        )
        3 -> CalibrationScreen(
          state = uiState,
          onSettlePrediction = viewModel::settlePrediction,
          onDeleteLog = viewModel::deletePredictionLog,
          onApplyAutoTune = viewModel::applyAutoTune,
          onRefreshStats = viewModel::refreshMatches,
          onExportCsv = { sharePlainText(context, "Export Betculator CSV", viewModel.exportLogsCsv()) },
          onExportJson = { sharePlainText(context, "Export Betculator JSON", viewModel.exportLogsJson()) },
        )
        4 -> SyncSettingsScreen(
          state = uiState,
          onSelectThemeMode = viewModel::setThemeMode,
          onSelectAccentTheme = viewModel::setAccentTheme,
          onSetXgWeight = viewModel::setXgBlendWeight,
          onSetMarketBlend = viewModel::setMarketCalibrationBlend,
          onSetEloAnchor = viewModel::setEloAnchorStrength,
          onSetEnableDixonColes = viewModel::setEnableDixonColes,
          onSetEnableShrinkage = viewModel::setEnableSmallSampleShrinkage,
          onSetEdgeThreshold = viewModel::setStrictValueThreshold,
          onSetCalibrationTemperature = viewModel::setCalibrationTemperature,
          onSaveSharedFeedUrl = viewModel::saveSharedFeedUrl,
          onSyncSharedFeed = viewModel::syncSharedCacheFeed,
          onSetAutoSyncEnabled = viewModel::setAutoSyncEnabled,
          onSetHideDemoWhenLive = viewModel::setHideDemoFixturesWhenLive,
          onSetVirtualBankroll = viewModel::setVirtualBankroll,
          onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
          onSaveApiKeys = viewModel::saveApiKeys,
          onSyncFootballData = viewModel::syncFootballData,
          onSyncApiFootball = viewModel::syncApiFootball,
          onSyncTheOddsApi = viewModel::syncTheOddsApi,
        )
      }

      // Ultra-subtle static watermark overlay across cards (non-interactive; all taps/scrolls pass through)
      Image(
        painter = painterResource(id = R.drawable.ic_betculator_logo_mark),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .align(Alignment.Center)
          .size(260.dp)
          .alpha(0.045f),
      )
    }
  }
}
