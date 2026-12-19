package com.bibiniitech.betculator.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bibiniitech.betculator.data.local.PredictionLogEntity
import com.bibiniitech.betculator.engine.CalibrationCalculator
import com.bibiniitech.betculator.engine.SettledPredictionRecord
import com.bibiniitech.betculator.ui.BetculatorUiState
import com.bibiniitech.betculator.ui.components.CalibrationCurveChart
import com.bibiniitech.betculator.ui.components.CleanSegmentedControl
import com.bibiniitech.betculator.ui.components.MetricInfoButton
import com.bibiniitech.betculator.ui.components.SectionHeader
import com.bibiniitech.betculator.ui.components.UnitProfitLossSparkline
import com.bibiniitech.betculator.ui.components.num2
import com.bibiniitech.betculator.ui.components.pct0
import com.bibiniitech.betculator.ui.components.pct1
import com.bibiniitech.betculator.ui.components.signedNum2
import com.bibiniitech.betculator.ui.components.signedPct1
import com.bibiniitech.betculator.ui.theme.PitchAmber
import com.bibiniitech.betculator.ui.theme.PitchCoral
import java.util.Locale

const val STATS_ALL_WINDOW_DAYS = 10L

fun filterPredictionLogsForStats(
  logs: List<PredictionLogEntity>,
  logTab: Int,
  selectedLeagueName: String,
  nowMillis: Long = System.currentTimeMillis(),
): List<PredictionLogEntity> {
  val leagueScoped = if (selectedLeagueName == "ALL") {
    logs
  } else {
    logs.filter { it.leagueName == selectedLeagueName }
  }
  val tenDaysAgoMs = nowMillis - STATS_ALL_WINDOW_DAYS * 86_400_000L
  return when (logTab) {
    1 -> leagueScoped.filter { !it.isSettled }
    2 -> leagueScoped.filter { it.isSettled }
    else -> leagueScoped.filter { it.createdAtMillis >= tenDaysAgoMs }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
  state: BetculatorUiState,
  onSettlePrediction: (PredictionLogEntity, Int, Int) -> Unit,
  onDeleteLog: (Long) -> Unit,
  onApplyAutoTune: () -> Unit,
  onRefreshStats: () -> Unit,
  onExportCsv: () -> Unit,
  onExportJson: () -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  var settleTarget by remember { mutableStateOf<PredictionLogEntity?>(null) }
  var showAutoTuneDialog by remember { mutableStateOf(false) }
  var showExportDialog by remember { mutableStateOf(false) }
  var breakdownTab by rememberSaveable { mutableIntStateOf(0) }
  var logTab by rememberSaveable { mutableIntStateOf(0) }
  var selectedLeagueName by rememberSaveable { mutableStateOf("ALL") }

  val nowMillis = remember(state.predictionLogs.size, state.isSyncing) { System.currentTimeMillis() }

  val tabScopedForLeagues = remember(state.predictionLogs, logTab, nowMillis) {
    filterPredictionLogsForStats(state.predictionLogs, logTab, "ALL", nowMillis)
  }

  // Distinct leagues available in the active tab, sorted by match volume descending
  val leagueCounts = remember(tabScopedForLeagues) {
    tabScopedForLeagues
      .groupingBy { it.leagueName }
      .eachCount()
      .entries
      .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
  }

  // Reset selected league if it disappears after deletion/sync
  val effectiveLeague = if (selectedLeagueName == "ALL" || leagueCounts.any { it.key == selectedLeagueName }) {
    selectedLeagueName
  } else {
    "ALL"
  }

  // Recompute KPI summary for the active league filter (or use overall summary when ALL)
  val summary = remember(state.calibrationSummary, state.predictionLogs, effectiveLeague) {
    if (effectiveLeague == "ALL") {
      state.calibrationSummary
    } else {
      val scopedSettled = state.predictionLogs
        .filter { it.leagueName == effectiveLeague && it.isSettled && it.actualHomeGoals != null && it.actualAwayGoals != null }
        .sortedBy { it.createdAtMillis }
        .map { log ->
          SettledPredictionRecord(
            probHome = log.probHome,
            probDraw = log.probDraw,
            probAway = log.probAway,
            actualHomeGoals = log.actualHomeGoals!!,
            actualAwayGoals = log.actualAwayGoals!!,
            recommendedSelection = log.recommendedSelection,
            recommendedProb = log.recommendedProb,
            recommendedWon = log.recommendedWon ?: false,
            leagueName = log.leagueName,
            marketGroup = log.recommendedMarket,
            loggedOdds = log.recommendedOdds,
            closingOdds = log.closingOdds,
          )
        }
      CalibrationCalculator.computeSummary(scopedSettled)
    }
  }

  val all10dLogs = remember(state.predictionLogs, effectiveLeague, nowMillis) {
    filterPredictionLogsForStats(state.predictionLogs, 0, effectiveLeague, nowMillis)
  }
  val pendingLogs = remember(state.predictionLogs, effectiveLeague, nowMillis) {
    filterPredictionLogsForStats(state.predictionLogs, 1, effectiveLeague, nowMillis)
  }
  val settledLogs = remember(state.predictionLogs, effectiveLeague, nowMillis) {
    filterPredictionLogsForStats(state.predictionLogs, 2, effectiveLeague, nowMillis)
  }
  val displayedLogs = when (logTab) {
    1 -> pendingLogs
    2 -> settledLogs
    else -> all10dLogs
  }

  settleTarget?.let { log ->
    SettleScoreDialog(
      log = log,
      onDismiss = { settleTarget = null },
      onConfirm = { h, a ->
        onSettlePrediction(log, h, a)
        settleTarget = null
      },
    )
  }

  if (showExportDialog) {
    AlertDialog(
      onDismissRequest = { showExportDialog = false },
      title = { Text("Export Prediction History", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = "Share or save all ${state.predictionLogs.size} logged predictions (probabilities, odds, CLV, and settled scores) as CSV or JSON.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showExportDialog = false
            onExportCsv()
          },
        ) {
          Text("Export CSV")
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = {
            showExportDialog = false
            onExportJson()
          },
        ) {
          Text("Export JSON")
        }
      },
    )
  }

  if (showAutoTuneDialog) {
    state.autoTuneRecommendation?.let { rec ->
      AlertDialog(
        onDismissRequest = { showAutoTuneDialog = false },
        title = { Text("Auto-Tune Calibration", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Evaluated ${rec.sampleSize} settled forecasts:",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
              text = "Brier: ${String.format(Locale.US, "%.3f", rec.currentBrier)} → ${String.format(Locale.US, "%.3f", rec.tunedBrier)}  •  RPS: ${String.format(Locale.US, "%.3f", rec.currentRps)} → ${String.format(Locale.US, "%.3f", rec.tunedRps)}",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = primary,
            )
            Text(
              text = "Temperature τ: ${String.format(Locale.US, "%.2f", rec.recommendedTemperature)}  •  Market Blend: ${(rec.recommendedMarketBlend * 100).toInt()}%  •  Elo: ${(rec.recommendedEloAnchor * 100).toInt()}%",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = rec.summary,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        confirmButton = {
          Button(
            enabled = rec.sampleSize >= 5,
            onClick = {
              onApplyAutoTune()
              showAutoTuneDialog = false
            },
          ) {
            Text("Apply Weights")
          }
        },
        dismissButton = {
          TextButton(onClick = { showAutoTuneDialog = false }) { Text("Close") }
        },
      )
    }
  }

  PullToRefreshBox(
    isRefreshing = state.isSyncing,
    onRefresh = onRefreshStats,
    modifier = Modifier.fillMaxSize(),
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Calibration & Stats",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = "${if (effectiveLeague == "ALL") "All Leagues" else effectiveLeague} • ${summary.settledCount} settled • ${pendingLogs.size} pending",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedButton(
            onClick = onRefreshStats,
            enabled = !state.isSyncing,
            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = "Sync & Settle Results", modifier = Modifier.size(16.dp))
          }
          OutlinedButton(
            onClick = { showExportDialog = true },
            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.Download, contentDescription = "Export History", modifier = Modifier.size(16.dp))
          }
          OutlinedButton(
            onClick = { showAutoTuneDialog = true },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text("Auto-Tune", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
          }
        }
      }
    }

    // Equal-height 2x2 KPI Stat Cards
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MetricKpiCard(
            title = "Brier Score",
            infoTitle = "Brier Score (1X2)",
            infoBody = "Measures how accurate your predicted probabilities are on 3-way outcomes. Lower is better: 0.667 is random 33/33/33 guessing, while below 0.58 is strong.",
            value = String.format(Locale.US, "%.3f", summary.brierScore),
            hint = "<0.58 strong",
            accent = if (summary.brierScore in 0.01..0.58) primary else secondary,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight(),
          )
          MetricKpiCard(
            title = "Ranked Prob. (RPS)",
            infoTitle = "Ranked Probability Score",
            infoBody = "The football analytics gold standard. Like Brier Score, lower is better (<0.20 is strong), and it penalizes predicting a Home Win when Away wins more harshly than predicting a Draw.",
            value = String.format(Locale.US, "%.3f", summary.rankedProbabilityScore),
            hint = "<0.20 strong",
            accent = if (summary.rankedProbabilityScore in 0.01..0.20) primary else secondary,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight(),
          )
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MetricKpiCard(
            title = "Top 1X2 Hit Rate",
            infoTitle = "Top 1X2 Hit Rate & Log Loss",
            infoBody = "Share of settled matches where the highest-probability 1X2 outcome won. Log Loss measures probability sharpness and penalizes overconfident misses.",
            value = summary.top1X2HitRate.pct1(),
            hint = "Log Loss ${String.format(Locale.US, "%.2f", summary.logLoss)}",
            accent = secondary,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight(),
          )
          MetricKpiCard(
            title = "Highlight Hit Rate",
            infoTitle = "Highlight Pick Hit Rate",
            infoBody = "Percentage of your logged Top Highlight selections (1X2, Over/Under, or BTTS) that won once settled.",
            value = summary.recommendedPickHitRate.pct1(),
            hint = "${summary.settledCount} settled",
            accent = primary,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight(),
          )
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val roiColor = if (summary.flatStakeRoiPct >= 0.0) primary else PitchCoral
          MetricKpiCard(
            title = "Flat-Stake ROI",
            infoTitle = "Simulated Flat-Stake ROI & P&L",
            infoBody = "Simulates 1 unit per settled prediction with recorded odds. Shows whether your logged edges are beating the bookmaker over time.",
            value = summary.flatStakeRoiPct.signedPct1(),
            hint = "${summary.totalUnitsPl.signedNum2()}u net P&L",
            accent = roiColor,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight(),
          )
          val clvVal = summary.avgClvPct
          MetricKpiCard(
            title = "Avg Closing Value",
            infoTitle = "Closing Line Value (CLV)",
            infoBody = "Compares the odds when you logged a pick against the closing odds synced before kickoff. Positive CLV is the strongest long-term indicator of analytical edge.",
            value = clvVal?.signedPct1() ?: "—",
            hint = if (clvVal != null) "vs closing line" else "sync pre-kickoff",
            accent = if ((clvVal ?: 0.0) >= 0.0) primary else PitchCoral,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight(),
          )
        }
      }
    }

    // Cumulative P&L Sparkline Card
    if (summary.cumulativePlSeries.size >= 2) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            SectionHeader(
              title = "Simulated Unit P&L Trend",
              subtitle = "Cumulative 1u flat-stake trajectory across settled odds-tracked logs",
            )
            UnitProfitLossSparkline(series = summary.cumulativePlSeries)
          }
        }
      }
    }

    // Per-League & Per-Market Performance Breakdown Card
    if (summary.byLeague.isNotEmpty() || summary.byMarket.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            SectionHeader(
              title = "Performance Breakdown",
              subtitle = "See where your model delivers the highest hit rate and ROI",
            )
            CleanSegmentedControl(
              options = listOf("By League (${summary.byLeague.size})", "By Market (${summary.byMarket.size})"),
              selectedIndex = breakdownTab,
              onSelect = { breakdownTab = it },
            )
            val rows = if (breakdownTab == 0) summary.byLeague else summary.byMarket
            rows.take(8).forEach { seg ->
              val segTint = if (seg.unitsProfitLoss >= 0.0) primary else PitchCoral
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${seg.name} (n=${seg.count})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Hit ${seg.hitRate.pct0()} • Brier ${String.format(Locale.US, "%.2f", seg.brierScore)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = "${seg.flatStakeRoiPct.signedPct1()} ROI",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = segTint,
                  )
                  Text(
                    text = "${seg.unitsProfitLoss.signedNum2()}u",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Calibration Curve Card
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          SectionHeader(
            title = "Calibration Curve",
            subtitle = "Predicted probability vs actual observed outcome rate",
          )
          CalibrationCurveChart(buckets = summary.buckets)
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          summary.buckets.forEach { b ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "${b.label} (n=${b.count})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = if (b.count > 0) "${b.avgPredictedProb.pct1()} → ${b.observedHitRate.pct1()}" else "—",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              )
            }
          }
        }
      }
    }

    // Clean Filter Tabs for Logs (All limited to past 10 days)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CleanSegmentedControl(
          options = listOf(
            "All 10d (${all10dLogs.size})",
            "Pending (${pendingLogs.size})",
            "Settled (${settledLogs.size})",
          ),
          selectedIndex = logTab,
          onSelect = { logTab = it },
        )

        // League Selection Filter Chips directly under All / Pending / Settled
        if (leagueCounts.isNotEmpty()) {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            item {
              val isAll = effectiveLeague == "ALL"
              FilterChip(
                selected = isAll,
                onClick = { selectedLeagueName = "ALL" },
                label = {
                  Text(
                    text = "All Leagues (${tabScopedForLeagues.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = if (isAll) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = primary.copy(alpha = 0.20f),
                  selectedLabelColor = primary,
                ),
              )
            }
            items(leagueCounts, key = { it.key }) { (lgName, count) ->
              val selected = effectiveLeague == lgName
              FilterChip(
                selected = selected,
                onClick = { selectedLeagueName = if (selected) "ALL" else lgName },
                label = {
                  Text(
                    text = "$lgName ($count)",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = secondary.copy(alpha = 0.20f),
                  selectedLabelColor = secondary,
                ),
              )
            }
          }
        }
      }
    }

    if (displayedLogs.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
        ) {
          Text(
            text = "No prediction logs in this category yet.",
            modifier = Modifier
              .fillMaxWidth()
              .padding(20.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(displayedLogs, key = { it.id }) { log ->
        PredictionLogCard(
          log = log,
          onSettleClick = { settleTarget = log },
          onDeleteClick = { onDeleteLog(log.id) },
        )
      }
    }

    item { Spacer(modifier = Modifier.height(6.dp)) }
    }
  }
}

@Composable
private fun MetricKpiCard(
  title: String,
  infoTitle: String,
  infoBody: String,
  value: String,
  hint: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        MetricInfoButton(title = infoTitle, explanation = infoBody)
      }
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        color = accent,
        maxLines = 1,
      )
      Text(
        text = hint,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun PredictionLogCard(
  log: PredictionLogEntity,
  onSettleClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(
      width = 1.dp,
      color = if (!log.isSettled) PitchAmber.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.75f),
    ),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = log.leagueName,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = secondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (log.isSettled) {
            val won = log.recommendedWon == true
            val tint = if (won) primary else PitchCoral
            Surface(shape = RoundedCornerShape(999.dp), color = tint.copy(alpha = 0.16f)) {
              Text(
                text = "FT ${log.actualHomeGoals}–${log.actualAwayGoals} • ${if (won) "HIT" else "MISS"}",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = tint,
              )
            }
          } else {
            Surface(shape = RoundedCornerShape(999.dp), color = PitchAmber.copy(alpha = 0.16f)) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Default.PendingActions, contentDescription = null, tint = PitchAmber, modifier = Modifier.size(12.dp))
                Text("PENDING", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = PitchAmber)
              }
            }
          }
          IconButton(onClick = onDeleteClick, modifier = Modifier.size(28.dp)) {
            Icon(
              Icons.Default.DeleteOutline,
              contentDescription = "Delete",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }

      Text(
        text = "${log.homeTeamName} vs ${log.awayTeamName}",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "1X2: ${log.probHome.pct1()} / ${log.probDraw.pct1()} / ${log.probAway.pct1()} • λ ${log.lambdaHome.num2()}–${log.lambdaAway.num2()}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "Pick: ${log.recommendedSelection} (${log.recommendedProb.pct1()})${log.recommendedOdds?.let { " @${it.num2()}" } ?: ""}",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = primary,
      )

      if (!log.isSettled) {
        Spacer(modifier = Modifier.height(2.dp))
        OutlinedButton(
          onClick = onSettleClick,
          modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
          shape = RoundedCornerShape(10.dp),
        ) {
          Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Enter Final Score & Update Elo", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

@Composable
private fun SettleScoreDialog(
  log: PredictionLogEntity,
  onDismiss: () -> Unit,
  onConfirm: (Int, Int) -> Unit,
) {
  var homeGoalsText by remember { mutableStateOf("1") }
  var awayGoalsText by remember { mutableStateOf("0") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Enter Final Score", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "${log.homeTeamName} vs ${log.awayTeamName}",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
        Text(
          text = "Settling updates Brier/RPS calibration, team Elo ratings, and venue-split goal averages.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = homeGoalsText,
            onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) homeGoalsText = it },
            label = { Text(log.homeTeamName.take(12), maxLines = 1) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = awayGoalsText,
            onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) awayGoalsText = it },
            label = { Text(log.awayTeamName.take(12), maxLines = 1) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val h = homeGoalsText.toIntOrNull() ?: 0
          val a = awayGoalsText.toIntOrNull() ?: 0
          onConfirm(h, a)
        },
      ) {
        Text("Save Result")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
