package com.bibiniitech.betcalculator.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bibiniitech.betcalculator.R
import com.bibiniitech.betcalculator.data.SeedDataProvider
import com.bibiniitech.betcalculator.data.local.FixtureEntity
import com.bibiniitech.betcalculator.engine.LeagueParams
import com.bibiniitech.betcalculator.ui.BetculatorUiState
import com.bibiniitech.betcalculator.ui.FixtureForecastItem
import com.bibiniitech.betcalculator.ui.SmartMatchPreset
import com.bibiniitech.betcalculator.ui.components.TeamCrestBadge
import com.bibiniitech.betcalculator.ui.components.ThreeWayProbabilityBar
import com.bibiniitech.betcalculator.ui.components.ValueEdgePill
import com.bibiniitech.betcalculator.ui.components.VolatilityChip
import com.bibiniitech.betcalculator.ui.components.num2
import com.bibiniitech.betcalculator.ui.components.pct0
import com.bibiniitech.betcalculator.ui.theme.PitchAmber

private val MATCH_DAY_OPTIONS = listOf(
  "ALL" to "All",
  "FRI" to "Fri",
  "SAT" to "Sat",
  "SUN" to "Sun",
  "MON" to "Mon",
  "TUE" to "Tue",
  "WED" to "Wed",
  "THU" to "Thu",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FixturesScreen(
  state: BetculatorUiState,
  onSelectLeague: (String) -> Unit,
  onTogglePinLeague: (String) -> Unit,
  onSelectDay: (String) -> Unit,
  onSelectPreset: (SmartMatchPreset) -> Unit,
  onSearchChange: (String) -> Unit,
  onToggleWatchlist: (FixtureEntity) -> Unit,
  onQuickLog: (FixtureForecastItem) -> Unit,
  onToggleSlip: (FixtureForecastItem) -> Unit,
  onOpenInLab: (FixtureForecastItem) -> Unit,
  onRefreshMatches: () -> Unit,
  onDismissDisclaimer: () -> Unit,
) {
  var showLeagueBrowser by remember { mutableStateOf(false) }
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val slipIds = remember(state.slipSummary.legs) { state.slipSummary.legs.map { it.id }.toSet() }
  val pinnedLeagues = remember(state.leagues, state.preferences.pinnedLeagueIds) {
    state.leagues.filter { it.id in state.preferences.pinnedLeagueIds }
  }

  if (showLeagueBrowser) {
    LeagueBrowserDialog(
      title = "Leagues (${state.leagues.size})",
      leagues = state.leagues,
      selectedLeagueId = state.selectedLeagueFilter,
      includeAllOption = true,
      pinnedLeagueIds = state.preferences.pinnedLeagueIds,
      onTogglePin = onTogglePinLeague,
      onDismiss = { showLeagueBrowser = false },
      onSelect = { leagueId ->
        onSelectLeague(leagueId)
        showLeagueBrowser = false
      },
    )
  }

  PullToRefreshBox(
    isRefreshing = state.isSyncing,
    onRefresh = onRefreshMatches,
    modifier = Modifier.fillMaxSize(),
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
    // Clean minimal top header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            modifier = Modifier.size(38.dp),
          ) {
            Image(
              painter = painterResource(id = R.drawable.ic_betculator_logo_mark),
              contentDescription = "Betculator Logo",
              contentScale = ContentScale.Fit,
              modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Betculator",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
              )
              val badgeTint = if (state.hasLiveFixtures) primary else PitchAmber
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeTint.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, badgeTint.copy(alpha = 0.4f)),
              ) {
                Text(
                  text = state.feedFreshnessLabel,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = badgeTint,
                  maxLines = 1,
                )
              }
            }
            Text(
              text = "${state.filteredFixtures.size} matches • ${state.leagues.size} leagues",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Surface(
          onClick = { showLeagueBrowser = true },
          shape = RoundedCornerShape(999.dp),
          color = primary.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, primary.copy(alpha = 0.4f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Default.Public, contentDescription = null, tint = primary, modifier = Modifier.size(16.dp))
            Text(
              text = if (state.selectedLeagueFilter == "ALL") "Leagues" else {
                state.leagues.firstOrNull { it.id == state.selectedLeagueFilter }?.name?.take(14) ?: "Leagues"
              },
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = primary,
              maxLines = 1,
            )
          }
        }
      }
    }

    if (!state.preferences.disclaimerDismissed) {
      item { ComplianceNoticeCard(onDismiss = onDismissDisclaimer) }
    }

    // Compact search field
    item {
      OutlinedTextField(
        value = state.searchQuery,
        onValueChange = onSearchChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Search team, league or country…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", modifier = Modifier.size(20.dp)) },
        trailingIcon = {
          if (state.searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchChange("") }) {
              Icon(Icons.Default.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
      )
    }

    // Quick Pinned Favorite Leagues strip
    if (pinnedLeagues.isNotEmpty()) {
      item {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          item {
            val allSel = state.selectedLeagueFilter == "ALL"
            FilterChip(
              selected = allSel,
              onClick = { onSelectLeague("ALL") },
              label = {
                Text(
                  text = "All Leagues",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (allSel) FontWeight.Bold else FontWeight.Medium),
                )
              },
            )
          }
          items(pinnedLeagues, key = { "pin_${it.id}" }) { lg ->
            val selected = state.selectedLeagueFilter == lg.id
            FilterChip(
              selected = selected,
              onClick = { onSelectLeague(if (selected) "ALL" else lg.id) },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Default.Star,
                  contentDescription = null,
                  tint = if (selected) primary else PitchAmber,
                  modifier = Modifier.size(14.dp),
                )
              },
              label = {
                Text(
                  text = lg.name,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                  maxLines = 1,
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = primary.copy(alpha = 0.20f),
                selectedLabelColor = primary,
              ),
            )
          }
        }
      }
    }

    // One-Tap Smart Filter Presets
    item {
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        items(SmartMatchPreset.entries, key = { it.name }) { preset ->
          val selected = state.smartPreset == preset
          FilterChip(
            selected = selected,
            onClick = { onSelectPreset(preset) },
            label = {
              Text(
                text = preset.label,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
      }
    }

    // Clean Day Filter row
    item {
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        items(MATCH_DAY_OPTIONS, key = { it.first }) { (dayKey, dayLabel) ->
          val count = state.dayFixtureCounts[dayKey] ?: 0
          val selected = state.selectedDayFilter == dayKey
          FilterChip(
            selected = selected,
            onClick = { onSelectDay(dayKey) },
            label = {
              Text(
                text = if (dayKey == "ALL") "All Days" else "$dayLabel ($count)",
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

    if (state.filteredFixtures.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "No matches found",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Press Back or reset your Smart Preset, Day, or League filter—or open Lab to simulate any custom match.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    } else {
      items(state.filteredFixtures, key = { it.fixture.id }) { item ->
        val topPickId = "${item.fixture.id}_${item.forecast.topRecommendation.selection}"
        FixtureAnalyticsCard(
          item = item,
          isInSlip = topPickId in slipIds,
          onToggleWatchlist = { onToggleWatchlist(item.fixture) },
          onQuickLog = { onQuickLog(item) },
          onToggleSlip = { onToggleSlip(item) },
          onClick = { onOpenInLab(item) },
        )
      }
    }

    item { Spacer(modifier = Modifier.height(6.dp)) }
    }
  }
}

@Composable
fun LeagueBrowserDialog(
  title: String,
  leagues: List<LeagueParams>,
  selectedLeagueId: String,
  includeAllOption: Boolean,
  pinnedLeagueIds: Set<String> = emptySet(),
  onTogglePin: ((String) -> Unit)? = null,
  onDismiss: () -> Unit,
  onSelect: (String) -> Unit,
) {
  var query by remember { mutableStateOf("") }
  var regionFilter by remember { mutableStateOf("ALL") }
  val primary = MaterialTheme.colorScheme.primary
  val regions = listOf("ALL" to "All", "Africa" to "Africa", "Europe" to "Europe", "Americas" to "Americas", "Asia" to "Asia & Aus")

  val filtered = remember(leagues, query, regionFilter, pinnedLeagueIds) {
    val q = query.trim().lowercase()
    leagues.filter { lg ->
      val region = SeedDataProvider.leagueRegionById[lg.id] ?: "Europe"
      val regOk = regionFilter == "ALL" || region == regionFilter
      val qOk = q.isEmpty() || lg.name.lowercase().contains(q) || lg.country.lowercase().contains(q)
      regOk && qOk
    }.sortedByDescending { it.id in pinnedLeagueIds }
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
          placeholder = { Text("Search league or country…") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(regions, key = { it.first }) { (key, label) ->
            FilterChip(
              selected = regionFilter == key,
              onClick = { regionFilter = key },
              label = { Text(label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (includeAllOption && query.isBlank() && regionFilter == "ALL") {
            item {
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onSelect("ALL") },
                shape = RoundedCornerShape(10.dp),
                color = if (selectedLeagueId == "ALL") primary.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("All Competitions (${leagues.size})", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                  Text("All", style = MaterialTheme.typography.labelSmall, color = primary)
                }
              }
            }
          }
          items(filtered, key = { it.id }) { lg ->
            val isSelected = lg.id == selectedLeagueId
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelect(lg.id) },
              shape = RoundedCornerShape(10.dp),
              color = if (isSelected) primary.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = lg.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${lg.country} • Avg ${lg.avgHomeGoals.num2()} / ${lg.avgAwayGoals.num2()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                  )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "+${lg.eloHomeAdvantage.toInt()} Elo",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = primary,
                )
                if (onTogglePin != null) {
                  val pinned = lg.id in pinnedLeagueIds
                  IconButton(
                    onClick = { onTogglePin(lg.id) },
                    modifier = Modifier.size(30.dp),
                  ) {
                    Icon(
                      imageVector = if (pinned) Icons.Default.Star else Icons.Default.StarBorder,
                      contentDescription = if (pinned) "Unpin league" else "Pin league",
                      tint = if (pinned) PitchAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    },
  )
}

@Composable
fun ComplianceNoticeCard(onDismiss: () -> Unit) {
  val secondary = MaterialTheme.colorScheme.secondary
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    border = BorderStroke(1.dp, secondary.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(Icons.Default.Info, contentDescription = null, tint = secondary, modifier = Modifier.size(18.dp))
      Text(
        text = "Independent statistical companion only — no betting operator affiliation or guaranteed outcomes.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1f),
      )
      IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
        Icon(Icons.Default.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
      }
    }
  }
}

@Composable
fun FixtureAnalyticsCard(
  item: FixtureForecastItem,
  isInSlip: Boolean,
  onToggleWatchlist: () -> Unit,
  onQuickLog: () -> Unit,
  onToggleSlip: () -> Unit,
  onClick: () -> Unit,
) {
  val f = item.fixture
  val fc = item.forecast
  val rec = fc.topRecommendation
  val primary = MaterialTheme.colorScheme.primary

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Row 1: League + Kickoff | Volatility + Quick-Log + Bookmark
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = fc.league.name,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = f.kickoffLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          VolatilityChip(fc.volatility)
          IconButton(onClick = onQuickLog, modifier = Modifier.size(30.dp)) {
            Icon(
              imageVector = Icons.Default.BookmarkAdded,
              contentDescription = "Quick log to Stats",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(17.dp),
            )
          }
          IconButton(onClick = onToggleWatchlist, modifier = Modifier.size(30.dp)) {
            Icon(
              imageVector = if (f.isWatchlisted) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
              contentDescription = "Save match",
              tint = if (f.isWatchlisted) PitchAmber else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      // Row 2: Strictly symmetrical Home | Centered xG (λ) | Away
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TeamCrestBadge(fc.homeTeam.shortName, fc.homeTeam.badgeColorHex, size = 34.dp)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = fc.homeTeam.name,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Elo ${fc.homeTeam.eloRating.toInt()}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        }

        Surface(
          modifier = Modifier.padding(horizontal = 8.dp),
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = "${fc.lambdaHome.num2()} – ${fc.lambdaAway.num2()}",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
            Text(
              text = "Proj xG",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
          }
        }

        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.End,
        ) {
          Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.End,
          ) {
            Text(
              text = fc.awayTeam.name,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              textAlign = TextAlign.End,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Elo ${fc.awayTeam.eloRating.toInt()}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.End,
              maxLines = 1,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          TeamCrestBadge(fc.awayTeam.shortName, fc.awayTeam.badgeColorHex, size = 34.dp)
        }
      }

      // Row 3: Clean 1X2 bar
      ThreeWayProbabilityBar(
        homeLabel = fc.homeTeam.shortName,
        awayLabel = fc.awayTeam.shortName,
        probHome = fc.probHomeWin,
        probDraw = fc.probDraw,
        probAway = fc.probAwayWin,
      )

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Row 4: Top Pick + Value Edge + Add-to-Slip Pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "${rec.selection} (${rec.modelProbability.pct0()})",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (rec.edgePct != null) {
            ValueEdgePill(rec.edgePct)
          }
          Surface(
            onClick = onToggleSlip,
            shape = RoundedCornerShape(999.dp),
            color = if (isInSlip) primary else primary.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.5f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Icon(
                imageVector = if (isInSlip) Icons.Default.Check else Icons.Default.Add,
                contentDescription = "Add to Slip",
                tint = if (isInSlip) MaterialTheme.colorScheme.onPrimary else primary,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = if (isInSlip) "In Slip" else "Slip",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isInSlip) MaterialTheme.colorScheme.onPrimary else primary,
              )
            }
          }
        }
      }
    }
  }
}
