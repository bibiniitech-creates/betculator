package com.bibiniitech.betcalculator.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bibiniitech.betcalculator.engine.FactorSide
import com.bibiniitech.betcalculator.engine.H2HTrend
import com.bibiniitech.betcalculator.engine.LeagueParams
import com.bibiniitech.betcalculator.engine.LineDirection
import com.bibiniitech.betcalculator.engine.MatchForecast
import com.bibiniitech.betcalculator.engine.MatchStakes
import com.bibiniitech.betcalculator.engine.TacticalStyle
import com.bibiniitech.betcalculator.engine.TeamContextModifiers
import com.bibiniitech.betcalculator.engine.TeamProfile
import com.bibiniitech.betcalculator.ui.BetculatorUiState
import com.bibiniitech.betcalculator.ui.MatchLabState
import com.bibiniitech.betcalculator.ui.components.CleanSegmentedControl
import com.bibiniitech.betcalculator.ui.components.MetricInfoButton
import com.bibiniitech.betcalculator.ui.components.ScorelineMatrixHeatmap
import com.bibiniitech.betcalculator.ui.components.SectionHeader
import com.bibiniitech.betcalculator.ui.components.TeamCrestBadge
import com.bibiniitech.betcalculator.ui.components.ThreeWayProbabilityBar
import com.bibiniitech.betcalculator.ui.components.ValueEdgePill
import com.bibiniitech.betcalculator.ui.components.VolatilityChip
import com.bibiniitech.betcalculator.ui.components.num2
import com.bibiniitech.betcalculator.ui.components.pct1
import com.bibiniitech.betcalculator.ui.components.signedPct1
import com.bibiniitech.betcalculator.ui.theme.PitchAmber
import com.bibiniitech.betcalculator.ui.theme.PitchCoral
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchLabScreen(
  state: BetculatorUiState,
  canGoBack: Boolean,
  onBackClick: () -> Unit,
  onSelectLeague: (String) -> Unit,
  onSelectHomeTeam: (TeamProfile) -> Unit,
  onSelectAwayTeam: (TeamProfile) -> Unit,
  onAddCustomTeam: (String, String, String, Double, Double, Double, Double, Double, TacticalStyle, Boolean) -> Unit,
  onUpdateLab: ((MatchLabState) -> MatchLabState) -> Unit,
  onUpdateHomeMods: ((TeamContextModifiers) -> TeamContextModifiers) -> Unit,
  onUpdateAwayMods: ((TeamContextModifiers) -> TeamContextModifiers) -> Unit,
  onSwapTeams: () -> Unit,
  onClearOdds: () -> Unit,
  onAutoFillFairOdds: () -> Unit,
  onQuickPasteOdds: (String) -> Unit,
  onResetModifiers: () -> Unit,
  onLogPrediction: () -> Unit,
  onShareForecast: () -> Unit,
  onToggleLabPickInSlip: (String, Double, Double?) -> Unit,
) {
  val lab = state.labState
  val forecast = state.labForecast
  var selectedSection by rememberSaveable { mutableIntStateOf(0) }
  var selectedMarketSubTab by rememberSaveable { mutableIntStateOf(0) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Header with explicit Back button when navigated from Matches/Saved
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (canGoBack) {
          IconButton(
            onClick = onBackClick,
            modifier = Modifier.size(36.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
            )
          }
        }
        SectionHeader(
          title = "Match Lab",
          subtitle = "Simulate any matchup — teams, odds & Elo update live",
        )
      }
    }

    // 1. Symmetrical Matchup Selector (with Custom Team creation)
    item {
      MatchupSelectorCard(
        leagues = state.leagues,
        teams = state.teams,
        lab = lab,
        onSelectLeague = onSelectLeague,
        onSelectHome = onSelectHomeTeam,
        onSelectAway = onSelectAwayTeam,
        onAddCustomTeam = onAddCustomTeam,
        onSwap = onSwapTeams,
      )
    }

    if (forecast != null) {
      // 2. Clean Hero Forecast Card + Team Form & Splits Strip
      item {
        ForecastHeroCard(
          forecast = forecast,
          onLogPrediction = onLogPrediction,
          onShareForecast = onShareForecast,
          onAddTopPickToSlip = {
            val rec = forecast.topRecommendation
            onToggleLabPickInSlip(rec.selection, rec.modelProbability, rec.decimalOdds)
          },
        )
      }
      item {
        TeamFormComparisonCard(forecast = forecast)
      }

      // 3. Clean 4-Tab Segmented View Selector
      item {
        CleanSegmentedControl(
          options = listOf("Markets", "Matrix", "Odds", "Factors"),
          selectedIndex = selectedSection,
          onSelect = { selectedSection = it },
        )
      }

      // 4. Active Section Content
      when (selectedSection) {
        0 -> {
          item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              val subTabs = listOf("Goals & 1X2", "Combos & AH", "Halves", "Corners", "Bookings")
              items(subTabs.indices.toList(), key = { it }) { idx ->
                FilterChip(
                  selected = selectedMarketSubTab == idx,
                  onClick = { selectedMarketSubTab = idx },
                  label = {
                    Text(
                      text = subTabs[idx],
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selectedMarketSubTab == idx) FontWeight.Bold else FontWeight.Medium,
                      ),
                    )
                  },
                )
              }
            }
          }
          when (selectedMarketSubTab) {
            0 -> {
              item { DerivedMarketsCard(forecast = forecast, onAddToSlip = onToggleLabPickInSlip) }
              item { TopScorelinesCard(forecast = forecast) }
            }
            1 -> {
              item { ExtendedMarketsCard(forecast = forecast, onAddToSlip = onToggleLabPickInSlip) }
            }
            2 -> {
              item { HalvesMarketsCard(forecast = forecast, onAddToSlip = onToggleLabPickInSlip) }
            }
            3 -> {
              item { CornersMarketsCard(forecast = forecast, onAddToSlip = onToggleLabPickInSlip) }
            }
            4 -> {
              item { BookingsMarketsCard(forecast = forecast, onAddToSlip = onToggleLabPickInSlip) }
            }
          }
        }
        1 -> {
          item { ScoreMatrixCard(forecast = forecast) }
        }
        2 -> {
          item {
            MarketOddsWorkbenchCard(
              lab = lab,
              forecast = forecast,
              onUpdateLab = onUpdateLab,
              onClearOdds = onClearOdds,
              onAutoFillFairOdds = onAutoFillFairOdds,
              onQuickPasteOdds = onQuickPasteOdds,
            )
          }
        }
        3 -> {
          item {
            ContextAndTacticsCard(
              lab = lab,
              forecast = forecast,
              onUpdateLab = onUpdateLab,
              onUpdateHomeMods = onUpdateHomeMods,
              onUpdateAwayMods = onUpdateAwayMods,
              onReset = onResetModifiers,
            )
          }
          item { ExplainableFactorsCard(forecast = forecast) }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(8.dp)) }
  }
}

@Composable
private fun MatchupSelectorCard(
  leagues: List<LeagueParams>,
  teams: List<TeamProfile>,
  lab: MatchLabState,
  onSelectLeague: (String) -> Unit,
  onSelectHome: (TeamProfile) -> Unit,
  onSelectAway: (TeamProfile) -> Unit,
  onAddCustomTeam: (String, String, String, Double, Double, Double, Double, Double, TacticalStyle, Boolean) -> Unit,
  onSwap: () -> Unit,
) {
  val selectedLeague = leagues.firstOrNull { it.id == lab.selectedLeagueId } ?: leagues.firstOrNull()
  val homeTeam = teams.firstOrNull { it.id == lab.homeTeamId }
  val awayTeam = teams.firstOrNull { it.id == lab.awayTeamId }
  val primary = MaterialTheme.colorScheme.primary

  var pickingLeague by remember { mutableStateOf(false) }
  var pickingHome by remember { mutableStateOf(false) }
  var pickingAway by remember { mutableStateOf(false) }
  var creatingTeamForHome by remember { mutableStateOf<Boolean?>(null) }

  if (pickingLeague) {
    LeagueBrowserDialog(
      title = "League Calibration (${leagues.size})",
      leagues = leagues,
      selectedLeagueId = lab.selectedLeagueId,
      includeAllOption = false,
      onDismiss = { pickingLeague = false },
      onSelect = { leagueId ->
        onSelectLeague(leagueId)
        pickingLeague = false
      },
    )
  }

  if (pickingHome || pickingAway) {
    val isHome = pickingHome
    TeamPickerDialog(
      title = if (isHome) "Select Home Team" else "Select Away Team",
      leagues = leagues,
      teams = teams,
      initialLeagueId = lab.selectedLeagueId,
      onDismiss = {
        pickingHome = false
        pickingAway = false
      },
      onSelect = { team ->
        if (isHome) onSelectHome(team) else onSelectAway(team)
        pickingHome = false
        pickingAway = false
      },
      onRequestAddCustomTeam = {
        pickingHome = false
        pickingAway = false
        creatingTeamForHome = isHome
      },
    )
  }

  creatingTeamForHome?.let { assignHome ->
    CustomTeamDialog(
      defaultLeagueId = lab.selectedLeagueId,
      leagueName = selectedLeague?.name ?: "Selected League",
      onDismiss = { creatingTeamForHome = null },
      onCreate = { name, short, elo, hgf, hga, agf, aga, style ->
        onAddCustomTeam(name, short, lab.selectedLeagueId, elo, hgf, hga, agf, aga, style, assignHome)
        creatingTeamForHome = null
      },
    )
  }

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
      PickerTriggerField(
        label = "League Profile",
        selectedText = selectedLeague?.let { "${it.name} • +${it.eloHomeAdvantage.toInt()} Elo Home" } ?: "Select League",
        onClick = { pickingLeague = true },
        modifier = Modifier.fillMaxWidth(),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        PickerTriggerField(
          label = "Home Team",
          selectedText = homeTeam?.name ?: "Select Home",
          onClick = { pickingHome = true },
          modifier = Modifier.weight(1f),
        )
        Surface(
          onClick = onSwap,
          shape = RoundedCornerShape(10.dp),
          color = primary.copy(alpha = 0.14f),
          modifier = Modifier.size(40.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(Icons.Default.SwapHoriz, contentDescription = "Swap Home and Away", tint = primary, modifier = Modifier.size(20.dp))
          }
        }
        PickerTriggerField(
          label = "Away Team",
          selectedText = awayTeam?.name ?: "Select Away",
          onClick = { pickingAway = true },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun PickerTriggerField(
  label: String,
  selectedText: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Surface(
      onClick = onClick,
      shape = RoundedCornerShape(10.dp),
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(40.dp)
          .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = selectedText,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
      }
    }
  }
}

@Composable
private fun TeamPickerDialog(
  title: String,
  leagues: List<LeagueParams>,
  teams: List<TeamProfile>,
  initialLeagueId: String,
  onDismiss: () -> Unit,
  onSelect: (TeamProfile) -> Unit,
  onRequestAddCustomTeam: () -> Unit,
) {
  var query by remember { mutableStateOf("") }
  var leagueFilter by remember { mutableStateOf(initialLeagueId) }
  val leagueNames = remember(leagues) { leagues.associate { it.id to it.name } }
  val primary = MaterialTheme.colorScheme.primary

  val filteredTeams = remember(teams, query, leagueFilter) {
    val q = query.trim().lowercase()
    teams.filter { team ->
      val leagueMatch = leagueFilter == "ALL" || team.leagueId == leagueFilter
      val queryMatch = q.isEmpty() ||
        team.name.lowercase().contains(q) ||
        team.shortName.lowercase().contains(q) ||
        (leagueNames[team.leagueId]?.lowercase()?.contains(q) == true)
      leagueMatch && queryMatch
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Search ${teams.size} clubs…") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          item {
            FilterChip(
              selected = leagueFilter == "ALL",
              onClick = { leagueFilter = "ALL" },
              label = { Text("All", style = MaterialTheme.typography.labelSmall) },
            )
          }
          items(leagues, key = { it.id }) { lg ->
            FilterChip(
              selected = leagueFilter == lg.id,
              onClick = { leagueFilter = lg.id },
              label = { Text(lg.name, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
            )
          }
        }
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          items(filteredTeams, key = { it.id }) { team ->
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelect(team) },
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                TeamCrestBadge(team.shortName, team.badgeColorHex, size = 30.dp)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = team.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${leagueNames[team.leagueId] ?: team.leagueId} • ${team.tacticalStyle.shortTag}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = "Elo ${team.eloRating.toInt()}",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = primary,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
    dismissButton = {
      TextButton(onClick = onRequestAddCustomTeam) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("Add Custom Team")
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomTeamDialog(
  defaultLeagueId: String,
  leagueName: String,
  onDismiss: () -> Unit,
  onCreate: (String, String, Double, Double, Double, Double, Double, TacticalStyle) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var shortCode by remember { mutableStateOf("") }
  var eloText by remember { mutableStateOf("1600") }
  var homeGfText by remember { mutableStateOf("1.60") }
  var homeGaText by remember { mutableStateOf("0.90") }
  var awayGfText by remember { mutableStateOf("1.10") }
  var awayGaText by remember { mutableStateOf("1.30") }
  var style by remember { mutableStateOf(TacticalStyle.COUNTER_ATTACK) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add Custom Club", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Saves offline under $leagueName ($defaultLeagueId)",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Club Name") },
            singleLine = true,
            modifier = Modifier.weight(2f),
          )
          OutlinedTextField(
            value = shortCode,
            onValueChange = { if (it.length <= 4) shortCode = it.uppercase(Locale.US) },
            label = { Text("Code") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = eloText,
          onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) eloText = it },
          label = { Text("Estimated Elo (1500 avg • 1900 elite)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OddsField("Home GF", homeGfText, Modifier.weight(1f)) { homeGfText = it }
          OddsField("Home GA", homeGaText, Modifier.weight(1f)) { homeGaText = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OddsField("Away GF", awayGfText, Modifier.weight(1f)) { awayGfText = it }
          OddsField("Away GA", awayGaText, Modifier.weight(1f)) { awayGaText = it }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          TacticalStyle.entries.forEach { st ->
            FilterChip(
              selected = style == st,
              onClick = { style = st },
              label = { Text(st.shortTag, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled = name.isNotBlank(),
        onClick = {
          onCreate(
            name,
            shortCode,
            eloText.toDoubleOrNull() ?: 1600.0,
            homeGfText.toDoubleOrNull() ?: 1.5,
            homeGaText.toDoubleOrNull() ?: 1.0,
            awayGfText.toDoubleOrNull() ?: 1.0,
            awayGaText.toDoubleOrNull() ?: 1.3,
            style,
          )
        },
      ) {
        Text("Save & Load")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun ForecastHeroCard(
  forecast: MatchForecast,
  onLogPrediction: () -> Unit,
  onShareForecast: () -> Unit,
  onAddTopPickToSlip: () -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.2.dp, primary.copy(alpha = 0.45f)),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          VolatilityChip(forecast.volatility)
          MetricInfoButton(
            title = "Confidence & Volatility",
            explanation = "The % score measures setup stability (sample size, derby/stakes variance, and model-vs-market alignment). Low Vol means a cleaner statistical setup; High Vol means higher upset noise.",
          )
        }
        forecast.topRecommendation.edgePct?.let { ValueEdgePill(it) }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          TeamCrestBadge(forecast.homeTeam.shortName, forecast.homeTeam.badgeColorHex, size = 42.dp)
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = forecast.homeTeam.name,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Elo ${forecast.homeTeam.eloRating.toInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 8.dp)) {
          Text(
            text = "${forecast.lambdaHome.num2()} – ${forecast.lambdaAway.num2()}",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = primary,
            maxLines = 1,
          )
          Text(
            text = "Expected Goals (λ)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
          TeamCrestBadge(forecast.awayTeam.shortName, forecast.awayTeam.badgeColorHex, size = 42.dp)
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = forecast.awayTeam.name,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Elo ${forecast.awayTeam.eloRating.toInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      ThreeWayProbabilityBar(
        homeLabel = forecast.homeTeam.shortName,
        awayLabel = forecast.awayTeam.shortName,
        probHome = forecast.probHomeWin,
        probDraw = forecast.probDraw,
        probAway = forecast.probAwayWin,
      )

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = "Top Highlight: ${forecast.topRecommendation.selection} (${forecast.topRecommendation.modelProbability.pct1()})",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = forecast.volatility.flags.firstOrNull() ?: "Clean statistical setup",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onLogPrediction,
          modifier = Modifier
            .weight(1f)
            .height(42.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Default.BookmarkAdded, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Log Forecast", fontWeight = FontWeight.Bold, maxLines = 1)
        }
        OutlinedButton(
          onClick = onAddTopPickToSlip,
          modifier = Modifier.height(42.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Slip", fontWeight = FontWeight.Bold, maxLines = 1)
        }
        OutlinedButton(
          onClick = onShareForecast,
          modifier = Modifier.height(42.dp),
          contentPadding = PaddingValues(horizontal = 12.dp),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(Icons.Default.Share, contentDescription = "Share Forecast", modifier = Modifier.size(17.dp))
        }
      }
    }
  }
}

@Composable
private fun TeamFormComparisonCard(forecast: MatchForecast) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val h = forecast.homeTeam
  val a = forecast.awayTeam
  val eloDiff = (h.eloRating - a.eloRating).roundToInt()

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Form & Venue Splits",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
        Text(
          text = "Elo Gap: ${if (eloDiff >= 0) "+$eloDiff" else "$eloDiff"} (${h.shortName})",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = if (eloDiff >= 0) primary else secondary,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          FormBadgeRow(form = h.formLast5)
          Text(
            text = "Home: ${h.homeGoalsScoredPerGame.num2()} GF / ${h.homeGoalsConcededPerGame.num2()} GA",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Column(
          modifier = Modifier.weight(1f),
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FormBadgeRow(form = a.formLast5)
          Text(
            text = "Away: ${a.awayGoalsScoredPerGame.num2()} GF / ${a.awayGoalsConcededPerGame.num2()} GA",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
          )
        }
      }
    }
  }
}

@Composable
private fun FormBadgeRow(form: String) {
  val primary = MaterialTheme.colorScheme.primary
  Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
    form.uppercase(Locale.US).takeLast(5).forEach { ch ->
      val tint = when (ch) {
        'W' -> primary
        'D' -> PitchAmber
        else -> PitchCoral
      }
      Surface(
        shape = RoundedCornerShape(4.dp),
        color = tint.copy(alpha = 0.18f),
      ) {
        Text(
          text = ch.toString(),
          modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
          color = tint,
        )
      }
    }
  }
}

@Composable
private fun ExtendedMarketsCard(
  forecast: MatchForecast,
  onAddToSlip: (String, Double, Double?) -> Unit,
) {
  val ext = forecast.extendedMarkets
  val hs = forecast.homeTeam.shortName
  val ashort = forecast.awayTeam.shortName

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SectionHeader(
        title = "Asian Handicaps, Team Totals & Combos",
        subtitle = "Derived directly from the Dixon-Coles matrix — tap any cell to add to Slip Lab",
      )

      Text("Asian Handicaps", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
      MarketPairRow(
        "$hs AH -0.5", ext.homeAhMinus05,
        "$ashort AH +0.5", ext.awayAhPlus05,
        onLeftTap = { onAddToSlip("$hs AH -0.5", ext.homeAhMinus05, null) },
        onRightTap = { onAddToSlip("$ashort AH +0.5", ext.awayAhPlus05, null) },
      )
      MarketPairRow(
        "$hs AH -1.0 (no-push)", ext.homeAhMinus10,
        "$ashort AH +1.0 (no-push)", ext.awayAhPlus10,
        onLeftTap = { onAddToSlip("$hs AH -1.0", ext.homeAhMinus10, null) },
        onRightTap = { onAddToSlip("$ashort AH +1.0", ext.awayAhPlus10, null) },
      )
      MarketPairRow(
        "$hs AH -1.5", ext.homeAhMinus15,
        "$ashort AH +1.5", ext.awayAhPlus15,
        onLeftTap = { onAddToSlip("$hs AH -1.5", ext.homeAhMinus15, null) },
        onRightTap = { onAddToSlip("$ashort AH +1.5", ext.awayAhPlus15, null) },
      )
      MarketPairRow(
        "$hs AH +1.5", ext.homeAhPlus15,
        "$ashort AH -1.5", ext.awayAhMinus15,
        onLeftTap = { onAddToSlip("$hs AH +1.5", ext.homeAhPlus15, null) },
        onRightTap = { onAddToSlip("$ashort AH -1.5", ext.awayAhMinus15, null) },
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Text("Team Totals & Clean Sheets", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
      MarketPairRow(
        "$hs Over 0.5 Goals", ext.homeOver05,
        "$ashort Over 0.5 Goals", ext.awayOver05,
        onLeftTap = { onAddToSlip("$hs Team Over 0.5", ext.homeOver05, null) },
        onRightTap = { onAddToSlip("$ashort Team Over 0.5", ext.awayOver05, null) },
      )
      MarketPairRow(
        "$hs Over 1.5 Goals", ext.homeOver15,
        "$ashort Over 1.5 Goals", ext.awayOver15,
        onLeftTap = { onAddToSlip("$hs Team Over 1.5", ext.homeOver15, null) },
        onRightTap = { onAddToSlip("$ashort Team Over 1.5", ext.awayOver15, null) },
      )
      MarketPairRow(
        "$hs Clean Sheet", ext.homeCleanSheet,
        "$ashort Clean Sheet", ext.awayCleanSheet,
        onLeftTap = { onAddToSlip("$hs Clean Sheet", ext.homeCleanSheet, null) },
        onRightTap = { onAddToSlip("$ashort Clean Sheet", ext.awayCleanSheet, null) },
      )
      MarketPairRow(
        "$hs Win to Nil", ext.homeWinToNil,
        "$ashort Win to Nil", ext.awayWinToNil,
        onLeftTap = { onAddToSlip("$hs Win to Nil", ext.homeWinToNil, null) },
        onRightTap = { onAddToSlip("$ashort Win to Nil", ext.awayWinToNil, null) },
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Text("Combo Markets", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
      MarketPairRow(
        "1X & Under 3.5", ext.prob1XAndUnder35,
        "X2 & Under 3.5", ext.probX2AndUnder35,
        onLeftTap = { onAddToSlip("1X & Under 3.5", ext.prob1XAndUnder35, null) },
        onRightTap = { onAddToSlip("X2 & Under 3.5", ext.probX2AndUnder35, null) },
      )
      MarketPairRow(
        "1X & Over 1.5", ext.prob1XAndOver15,
        "X2 & Over 1.5", ext.probX2AndOver15,
        onLeftTap = { onAddToSlip("1X & Over 1.5", ext.prob1XAndOver15, null) },
        onRightTap = { onAddToSlip("X2 & Over 1.5", ext.probX2AndOver15, null) },
      )
      MarketPairRow(
        "$hs Win & Over 1.5", ext.probHomeWinAndOver15,
        "$ashort Win & Over 1.5", ext.probAwayWinAndOver15,
        onLeftTap = { onAddToSlip("$hs Win & Over 1.5", ext.probHomeWinAndOver15, null) },
        onRightTap = { onAddToSlip("$ashort Win & Over 1.5", ext.probAwayWinAndOver15, null) },
      )
      MarketPairRow(
        "BTTS & Over 2.5", ext.probBttsAndOver25,
        "12 (No Draw)", forecast.probDoubleChance12,
        onLeftTap = { onAddToSlip("BTTS & Over 2.5", ext.probBttsAndOver25, null) },
        onRightTap = { onAddToSlip("12 (No Draw)", forecast.probDoubleChance12, null) },
      )
    }
  }
}

@Composable
private fun DerivedMarketsCard(
  forecast: MatchForecast,
  onAddToSlip: (String, Double, Double?) -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SectionHeader(
        title = "Market Probabilities",
        subtitle = "Tap any market cell to add or remove it in Slip Lab",
      )
      MarketPairRow(
        "Double Chance 1X", forecast.probDoubleChance1X,
        "Double Chance X2", forecast.probDoubleChanceX2,
        onLeftTap = { onAddToSlip("1X (${forecast.homeTeam.shortName} or Draw)", forecast.probDoubleChance1X, null) },
        onRightTap = { onAddToSlip("X2 (Draw or ${forecast.awayTeam.shortName})", forecast.probDoubleChanceX2, null) },
      )
      MarketPairRow(
        "Double Chance 12", forecast.probDoubleChance12,
        "BTTS — Yes", forecast.probBttsYes,
        onLeftTap = { onAddToSlip("12 (No Draw)", forecast.probDoubleChance12, null) },
        onRightTap = { onAddToSlip("BTTS — Yes", forecast.probBttsYes, forecast.marketEvaluations.firstOrNull { it.selection == "BTTS — Yes" }?.decimalOdds) },
      )
      MarketPairRow(
        "Over 1.5 Goals", forecast.probOver15,
        "Under 1.5 Goals", forecast.probUnder15,
        onLeftTap = { onAddToSlip("Over 1.5 Goals", forecast.probOver15, null) },
        onRightTap = { onAddToSlip("Under 1.5 Goals", forecast.probUnder15, null) },
      )
      MarketPairRow(
        "Over 2.5 Goals", forecast.probOver25,
        "Under 2.5 Goals", forecast.probUnder25,
        onLeftTap = { onAddToSlip("Over 2.5 Goals", forecast.probOver25, forecast.marketEvaluations.firstOrNull { it.selection == "Over 2.5 Goals" }?.decimalOdds) },
        onRightTap = { onAddToSlip("Under 2.5 Goals", forecast.probUnder25, forecast.marketEvaluations.firstOrNull { it.selection == "Under 2.5 Goals" }?.decimalOdds) },
      )
      MarketPairRow(
        "Over 3.5 Goals", forecast.probOver35,
        "Under 3.5 Goals", forecast.probUnder35,
        onLeftTap = { onAddToSlip("Over 3.5 Goals", forecast.probOver35, null) },
        onRightTap = { onAddToSlip("Under 3.5 Goals", forecast.probUnder35, null) },
      )
      MarketPairRow(
        "${forecast.homeTeam.shortName} DNB", forecast.probHomeDnb,
        "${forecast.awayTeam.shortName} DNB", forecast.probAwayDnb,
        onLeftTap = { onAddToSlip("${forecast.homeTeam.shortName} DNB", forecast.probHomeDnb, null) },
        onRightTap = { onAddToSlip("${forecast.awayTeam.shortName} DNB", forecast.probAwayDnb, null) },
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopScorelinesCard(forecast: MatchForecast) {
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
      SectionHeader(title = "Most Likely Correct Scores")
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        forecast.topScorelines.forEach { cell ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
          ) {
            Text(
              text = "${cell.homeGoals}–${cell.awayGoals}  (${cell.probability.pct1()})",
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HalvesMarketsCard(
  forecast: MatchForecast,
  onAddToSlip: (String, Double, Double?) -> Unit,
) {
  val h = forecast.halves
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
        title = "Halves & HT/FT Probabilities",
        subtitle = "1st Half λ ${h.firstHalfLambdaHome.num2()}–${h.firstHalfLambdaAway.num2()} • 2nd Half λ ${h.secondHalfLambdaHome.num2()}–${h.secondHalfLambdaAway.num2()}",
      )

      Text("1st Half 1X2", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
      ThreeWayProbabilityBar(
        homeLabel = "1H ${forecast.homeTeam.shortName}",
        awayLabel = "1H ${forecast.awayTeam.shortName}",
        probHome = h.prob1HHomeWin,
        probDraw = h.prob1HDraw,
        probAway = h.prob1HAwayWin,
      )

      MarketPairRow(
        "1st Half Over 0.5", h.prob1HOver05,
        "1st Half Under 0.5", h.prob1HUnder05,
        onLeftTap = { onAddToSlip("1H Over 0.5 Goals", h.prob1HOver05, null) },
        onRightTap = { onAddToSlip("1H Under 0.5 Goals", h.prob1HUnder05, null) },
      )
      MarketPairRow(
        "1st Half Over 1.5", h.prob1HOver15,
        "1st Half Under 1.5", h.prob1HUnder15,
        onLeftTap = { onAddToSlip("1H Over 1.5 Goals", h.prob1HOver15, null) },
        onRightTap = { onAddToSlip("1H Under 1.5 Goals", h.prob1HUnder15, null) },
      )
      MarketPairRow(
        "2nd Half Over 0.5", h.prob2HOver05,
        "2nd Half Over 1.5", h.prob2HOver15,
        onLeftTap = { onAddToSlip("2H Over 0.5 Goals", h.prob2HOver05, null) },
        onRightTap = { onAddToSlip("2H Over 1.5 Goals", h.prob2HOver15, null) },
      )
      MarketPairRow(
        "Most Goals: 2nd Half", h.probHighestScoring2H,
        "Most Goals: 1st Half", h.probHighestScoring1H,
        onLeftTap = { onAddToSlip("Highest Scoring Half: 2H", h.probHighestScoring2H, null) },
        onRightTap = { onAddToSlip("Highest Scoring Half: 1H", h.probHighestScoring1H, null) },
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Text("Top Half-Time / Full-Time (HT/FT)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        h.topHtFtOutcomes.forEach { item ->
          Surface(
            modifier = Modifier.clickable {
              onAddToSlip("HT/FT ${item.code} (${item.label})", item.probability, null)
            },
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
          ) {
            Text(
              text = "${item.code}  ${item.probability.pct1()}",
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CornersMarketsCard(
  forecast: MatchForecast,
  onAddToSlip: (String, Double, Double?) -> Unit,
) {
  val c = forecast.corners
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
        title = "Corners Probabilities",
        subtitle = "Projected ${c.expectedHomeCorners.num2()} – ${c.expectedAwayCorners.num2()} (Total ${c.expectedTotalCorners.num2()} corners)",
      )

      Text("Most Corners", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
      ThreeWayProbabilityBar(
        homeLabel = forecast.homeTeam.shortName,
        awayLabel = forecast.awayTeam.shortName,
        probHome = c.probHomeMostCorners,
        probDraw = c.probTieCorners,
        probAway = c.probAwayMostCorners,
      )

      MarketPairRow(
        "Over 8.5 Corners", c.probOver85,
        "Under 8.5 Corners", c.probUnder85,
        onLeftTap = { onAddToSlip("Over 8.5 Corners", c.probOver85, null) },
        onRightTap = { onAddToSlip("Under 8.5 Corners", c.probUnder85, null) },
      )
      MarketPairRow(
        "Over 9.5 Corners", c.probOver95,
        "Under 9.5 Corners", c.probUnder95,
        onLeftTap = { onAddToSlip("Over 9.5 Corners", c.probOver95, null) },
        onRightTap = { onAddToSlip("Under 9.5 Corners", c.probUnder95, null) },
      )
      MarketPairRow(
        "Over 10.5 Corners", c.probOver105,
        "Under 10.5 Corners", c.probUnder105,
        onLeftTap = { onAddToSlip("Over 10.5 Corners", c.probOver105, null) },
        onRightTap = { onAddToSlip("Under 10.5 Corners", c.probUnder105, null) },
      )
      MarketPairRow(
        "${forecast.homeTeam.shortName} Most Corners", c.probHomeMostCorners,
        "${forecast.awayTeam.shortName} Most Corners", c.probAwayMostCorners,
        onLeftTap = { onAddToSlip("${forecast.homeTeam.shortName} Most Corners", c.probHomeMostCorners, null) },
        onRightTap = { onAddToSlip("${forecast.awayTeam.shortName} Most Corners", c.probAwayMostCorners, null) },
      )
    }
  }
}

@Composable
private fun BookingsMarketsCard(
  forecast: MatchForecast,
  onAddToSlip: (String, Double, Double?) -> Unit,
) {
  val b = forecast.bookings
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
        title = "Bookings & Cards Probabilities",
        subtitle = "Projected ${b.expectedHomeCards.num2()} – ${b.expectedAwayCards.num2()} (Total ${b.expectedTotalCards.num2()} cards • ${forecast.league.name})",
      )

      MarketPairRow(
        "Over 3.5 Cards", b.probOver35,
        "Under 3.5 Cards", b.probUnder35,
        onLeftTap = { onAddToSlip("Over 3.5 Cards", b.probOver35, null) },
        onRightTap = { onAddToSlip("Under 3.5 Cards", b.probUnder35, null) },
      )
      MarketPairRow(
        "Over 4.5 Cards", b.probOver45,
        "Under 4.5 Cards", b.probUnder45,
        onLeftTap = { onAddToSlip("Over 4.5 Cards", b.probOver45, null) },
        onRightTap = { onAddToSlip("Under 4.5 Cards", b.probUnder45, null) },
      )
      MarketPairRow(
        "Over 5.5 Cards", b.probOver55,
        "Under 5.5 Cards", b.probUnder55,
        onLeftTap = { onAddToSlip("Over 5.5 Cards", b.probOver55, null) },
        onRightTap = { onAddToSlip("Under 5.5 Cards", b.probUnder55, null) },
      )
      MarketPairRow(
        "${forecast.homeTeam.shortName} 2+ Cards", b.probHome2PlusCards,
        "${forecast.awayTeam.shortName} 2+ Cards", b.probAway2PlusCards,
        onLeftTap = { onAddToSlip("${forecast.homeTeam.shortName} 2+ Cards", b.probHome2PlusCards, null) },
        onRightTap = { onAddToSlip("${forecast.awayTeam.shortName} 2+ Cards", b.probAway2PlusCards, null) },
      )
      MarketPairRow(
        "Both Teams 2+ Cards", b.probBothTeams2PlusCards,
        "Under 2+ Both", 1.0 - b.probBothTeams2PlusCards,
        onLeftTap = { onAddToSlip("Both Teams 2+ Cards", b.probBothTeams2PlusCards, null) },
        onRightTap = { onAddToSlip("Not Both 2+ Cards", 1.0 - b.probBothTeams2PlusCards, null) },
      )
    }
  }
}

@Composable
private fun ScoreMatrixCard(forecast: MatchForecast) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SectionHeader(
        title = "Dixon-Coles Scoreline Matrix",
        subtitle = "ρ = ${forecast.league.dixonColesRho.num2()} • Pure Elo: ${forecast.eloHomeWinProb.pct1()} / ${forecast.eloDrawProb.pct1()} / ${forecast.eloAwayWinProb.pct1()}",
      )
      ScorelineMatrixHeatmap(
        homeShort = forecast.homeTeam.shortName,
        awayShort = forecast.awayTeam.shortName,
        matrix = forecast.scoreMatrix,
      )
    }
  }
}

@Composable
private fun MarketPairRow(
  leftLabel: String,
  leftProb: Double,
  rightLabel: String,
  rightProb: Double,
  onLeftTap: () -> Unit,
  onRightTap: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    MarketPillCell(leftLabel, leftProb, onLeftTap, Modifier.weight(1f))
    MarketPillCell(rightLabel, rightProb, onRightTap, Modifier.weight(1f))
  }
}

@Composable
private fun MarketPillCell(
  label: String,
  prob: Double,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fairOdds = if (prob > 0.01) 1.0 / prob else 99.0
  Surface(
    modifier = modifier.clickable(onClick = onClick),
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Spacer(modifier = Modifier.width(6.dp))
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = prob.pct1(),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = if (prob >= 0.62) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "@${fairOdds.num2()}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun MarketOddsWorkbenchCard(
  lab: MatchLabState,
  forecast: MatchForecast,
  onUpdateLab: ((MatchLabState) -> MatchLabState) -> Unit,
  onClearOdds: () -> Unit,
  onAutoFillFairOdds: () -> Unit,
  onQuickPasteOdds: (String) -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  var quickLine by remember { mutableStateOf("") }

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
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Odds & Value Edge", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
          MetricInfoButton(
            title = "Devigged Fair Odds & Edge",
            explanation = "Bookmakers build a profit margin (vig/overround) into decimal odds. Betculator strips that margin first to find true market probabilities, then compares your model against them.",
          )
        }
        Row {
          TextButton(onClick = onAutoFillFairOdds, contentPadding = PaddingValues(horizontal = 6.dp)) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("Fair", style = MaterialTheme.typography.labelSmall)
          }
          TextButton(onClick = onClearOdds, contentPadding = PaddingValues(horizontal = 6.dp)) {
            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("Clear", style = MaterialTheme.typography.labelSmall)
          }
        }
      }

      // Single-line Quick Odds Paste helper
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = quickLine,
          onValueChange = { quickLine = it },
          placeholder = { Text("Quick paste: 1.92 3.10 4.30", style = MaterialTheme.typography.bodySmall) },
          singleLine = true,
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(10.dp),
        )
        OutlinedButton(
          onClick = {
            onQuickPasteOdds(quickLine)
            quickLine = ""
          },
          enabled = quickLine.isNotBlank(),
          modifier = Modifier.height(48.dp),
          shape = RoundedCornerShape(10.dp),
        ) {
          Text("Fill", style = MaterialTheme.typography.labelMedium)
        }
      }

      Text("1X2 Decimal Odds", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OddsField("1", lab.homeOddsText, Modifier.weight(1f)) { v -> onUpdateLab { it.copy(homeOddsText = v) } }
        OddsField("X", lab.drawOddsText, Modifier.weight(1f)) { v -> onUpdateLab { it.copy(drawOddsText = v) } }
        OddsField("2", lab.awayOddsText, Modifier.weight(1f)) { v -> onUpdateLab { it.copy(awayOddsText = v) } }
      }

      Text("Goals & BTTS Odds", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OddsField("O 2.5", lab.over25OddsText, Modifier.weight(1f)) { v -> onUpdateLab { it.copy(over25OddsText = v) } }
        OddsField("U 2.5", lab.under25OddsText, Modifier.weight(1f)) { v -> onUpdateLab { it.copy(under25OddsText = v) } }
        OddsField("BTTS Y", lab.bttsYesOddsText, Modifier.weight(1f)) { v -> onUpdateLab { it.copy(bttsYesOddsText = v) } }
        OddsField("BTTS N", lab.bttsNoOddsText, Modifier.weight(1f)) { v -> onUpdateLab { it.copy(bttsNoOddsText = v) } }
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Opening 1X2 (Optional CLV)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
        MetricInfoButton(
          title = "Closing Line Value (CLV)",
          explanation = "Comparing opening odds against current pre-kickoff odds detects sharp market movement (Steam = shortening odds backed by informed money; Drift = lengthening odds).",
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OddsField("Open 1", lab.openHomeOddsText, Modifier.weight(1f)) { v -> onUpdateLab { it.copy(openHomeOddsText = v) } }
        OddsField("Open X", lab.openDrawOddsText, Modifier.weight(1f)) { v -> onUpdateLab { it.copy(openDrawOddsText = v) } }
        OddsField("Open 2", lab.openAwayOddsText, Modifier.weight(1f)) { v -> onUpdateLab { it.copy(openAwayOddsText = v) } }
      }

      forecast.bookmakerMarginPct?.let { margin ->
        Text(
          text = "Bookmaker Margin: ${String.format(Locale.US, "%.2f%%", margin)} • Devigged fair comparison",
          style = MaterialTheme.typography.labelSmall,
          color = secondary,
        )
      }

      val pricedEvals = forecast.marketEvaluations.filter { it.decimalOdds != null }
      if (pricedEvals.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        pricedEvals.forEach { eval ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${eval.selection}  @${eval.decimalOdds?.num2()}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Model ${eval.modelProbability.pct1()} • Fair ${eval.deviggedImpliedProb?.pct1() ?: "-"} • EV ${eval.expectedValuePct?.signedPct1() ?: "-"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            eval.edgePct?.let { ValueEdgePill(it) }
          }
        }
      } else {
        Text(
          text = "Paste or enter decimal odds above to calculate devigged implied probabilities and model value edge.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (forecast.lineMovements.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text("CLV Line Movement", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        forecast.lineMovements.forEach { mv ->
          val (icon, tint) = when (mv.direction) {
            LineDirection.STEAM -> Icons.AutoMirrored.Filled.TrendingUp to primary
            LineDirection.DRIFT -> Icons.AutoMirrored.Filled.TrendingDown to PitchCoral
            LineDirection.STABLE -> Icons.AutoMirrored.Filled.TrendingFlat to MaterialTheme.colorScheme.onSurfaceVariant
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(
              text = "${mv.outcomeLabel}: ${mv.summary}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun OddsField(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  onValueChange: (String) -> Unit,
) {
  OutlinedTextField(
    value = value,
    onValueChange = { input ->
      if (input.length <= 6 && input.all { it.isDigit() || it == '.' }) onValueChange(input)
    },
    modifier = modifier,
    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    textStyle = MaterialTheme.typography.bodySmall.copy(
      fontWeight = FontWeight.SemiBold,
      textAlign = TextAlign.Center,
    ),
    shape = RoundedCornerShape(10.dp),
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContextAndTacticsCard(
  lab: MatchLabState,
  forecast: MatchForecast,
  onUpdateLab: ((MatchLabState) -> MatchLabState) -> Unit,
  onUpdateHomeMods: ((TeamContextModifiers) -> TeamContextModifiers) -> Unit,
  onUpdateAwayMods: ((TeamContextModifiers) -> TeamContextModifiers) -> Unit,
  onReset: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Context & Tactics", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
          Text(
            text = lab.autoContextSource,
            style = MaterialTheme.typography.labelSmall,
            color = if (lab.isAutoContextActive) MaterialTheme.colorScheme.primary else PitchAmber,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        OutlinedButton(onClick = onReset, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
          Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Re-Auto", style = MaterialTheme.typography.labelSmall)
        }
      }

      if (lab.autoContextTags.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          lab.autoContextTags.forEach { tag ->
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            ) {
              Text(
                text = "Auto: $tag",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      Text("Head-to-Head (H2H) Recent Trend", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
      CleanSegmentedControl(
        options = listOf("Home H2H", "Balanced", "Away H2H"),
        selectedIndex = H2HTrend.entries.indexOf(lab.context.h2hTrend).coerceAtLeast(1),
        onSelect = { idx ->
          onUpdateLab { it.copy(context = it.context.copy(h2hTrend = H2HTrend.entries[idx])) }
        },
      )

      Text("Match Stakes", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MatchStakes.entries.forEach { stake ->
          FilterChip(
            selected = lab.context.stakes == stake,
            onClick = { onUpdateLab { it.copy(context = it.context.copy(stakes = stake)) } },
            label = { Text(stake.displayName, style = MaterialTheme.typography.labelSmall) },
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Neutral Venue", style = MaterialTheme.typography.bodySmall)
        Switch(
          checked = lab.context.isNeutralVenue,
          onCheckedChange = { checked -> onUpdateLab { it.copy(context = it.context.copy(isNeutralVenue = checked)) } },
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Strict Referee (Cards / Penalties)", style = MaterialTheme.typography.bodySmall)
        Switch(
          checked = lab.context.strictRefereeCardsPenalties,
          onCheckedChange = { checked ->
            onUpdateLab { it.copy(context = it.context.copy(strictRefereeCardsPenalties = checked)) }
          },
        )
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      TeamModifierSection(
        title = "${forecast.homeTeam.name} (Home)",
        activeStyle = lab.homeStyleOverride ?: forecast.homeTeam.tacticalStyle,
        mods = lab.context.home,
        onSelectStyle = { style -> onUpdateLab { it.copy(homeStyleOverride = style) } },
        onUpdateMods = onUpdateHomeMods,
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      TeamModifierSection(
        title = "${forecast.awayTeam.name} (Away)",
        activeStyle = lab.awayStyleOverride ?: forecast.awayTeam.tacticalStyle,
        mods = lab.context.away,
        onSelectStyle = { style -> onUpdateLab { it.copy(awayStyleOverride = style) } },
        onUpdateMods = onUpdateAwayMods,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamModifierSection(
  title: String,
  activeStyle: TacticalStyle,
  mods: TeamContextModifiers,
  onSelectStyle: (TacticalStyle) -> Unit,
  onUpdateMods: ((TeamContextModifiers) -> TeamContextModifiers) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.primary,
    )

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      TacticalStyle.entries.forEach { style ->
        FilterChip(
          selected = activeStyle == style,
          onClick = { onSelectStyle(style) },
          label = { Text(style.shortTag, style = MaterialTheme.typography.labelSmall) },
        )
      }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      FilterChip(
        selected = mods.keyStrikerOut,
        onClick = { onUpdateMods { it.copy(keyStrikerOut = !it.keyStrikerOut) } },
        label = { Text("Striker Out", style = MaterialTheme.typography.labelSmall) },
      )
      FilterChip(
        selected = mods.keyPlaymakerOut,
        onClick = { onUpdateMods { it.copy(keyPlaymakerOut = !it.keyPlaymakerOut) } },
        label = { Text("Playmaker Out", style = MaterialTheme.typography.labelSmall) },
      )
      FilterChip(
        selected = mods.keyDefenderOrGkOut,
        onClick = { onUpdateMods { it.copy(keyDefenderOrGkOut = !it.keyDefenderOrGkOut) } },
        label = { Text("GK/CB Out", style = MaterialTheme.typography.labelSmall) },
      )
      FilterChip(
        selected = mods.returnFromInjuryRust,
        onClick = { onUpdateMods { it.copy(returnFromInjuryRust = !it.returnFromInjuryRust) } },
        label = { Text("Return Rust", style = MaterialTheme.typography.labelSmall) },
      )
      FilterChip(
        selected = mods.longTravelOrContinental,
        onClick = { onUpdateMods { it.copy(longTravelOrContinental = !it.longTravelOrContinental) } },
        label = { Text("Heavy Travel", style = MaterialTheme.typography.labelSmall) },
      )
      FilterChip(
        selected = mods.fixtureSandwich,
        onClick = { onUpdateMods { it.copy(fixtureSandwich = !it.fixtureSandwich) } },
        label = { Text("Sandwich Tie", style = MaterialTheme.typography.labelSmall) },
      )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = "Rest: ${mods.restDays}d",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = if (mods.restDays <= 3) PitchAmber else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.width(64.dp),
      )
      Slider(
        value = mods.restDays.toFloat(),
        onValueChange = { v -> onUpdateMods { it.copy(restDays = v.roundToInt()) } },
        valueRange = 2f..7f,
        steps = 4,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun ExplainableFactorsCard(forecast: MatchForecast) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SectionHeader(
        title = "Active Model Adjustments",
        subtitle = "Every modifier currently shifting λ or probabilities",
      )

      if (forecast.explanationFactors.isEmpty()) {
        Text(
          text = "Running clean Dixon-Coles + Dynamic Elo baseline with no manual adjustments.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        forecast.explanationFactors.forEach { factor ->
          val sideColor = when (factor.side) {
            FactorSide.HOME -> primary
            FactorSide.AWAY -> secondary
            FactorSide.BOTH -> PitchAmber
          }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = factor.title,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = sideColor,
                  modifier = Modifier.weight(1f),
                )
                val deltaSummary = buildString {
                  if (factor.attackDeltaPct != 0.0) append("Atk ${factor.attackDeltaPct.signedPct1()}")
                  if (factor.defenseDeltaPct != 0.0) {
                    if (isNotEmpty()) append(" • ")
                    append("GA ${factor.defenseDeltaPct.signedPct1()}")
                  }
                }
                if (deltaSummary.isNotEmpty()) {
                  Text(
                    text = deltaSummary,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  )
                }
              }
              Text(
                text = factor.rationale,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
