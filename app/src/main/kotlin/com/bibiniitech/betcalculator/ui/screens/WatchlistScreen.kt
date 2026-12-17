package com.bibiniitech.betcalculator.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bibiniitech.betcalculator.data.local.FixtureEntity
import com.bibiniitech.betcalculator.ui.BetculatorUiState
import com.bibiniitech.betcalculator.ui.FixtureForecastItem
import com.bibiniitech.betcalculator.ui.components.SectionHeader

@Composable
fun WatchlistScreen(
  state: BetculatorUiState,
  onToggleWatchlist: (FixtureEntity) -> Unit,
  onQuickLog: (FixtureForecastItem) -> Unit,
  onToggleSlip: (FixtureForecastItem) -> Unit,
  onOpenInLab: (FixtureForecastItem) -> Unit,
  onBrowseFixtures: () -> Unit,
) {
  val slipIds = remember(state.slipSummary.legs) { state.slipSummary.legs.map { it.id }.toSet() }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      SectionHeader(
        title = "Saved Matches",
        subtitle = "${state.watchlistedFixtures.size} tracked fixtures cached offline",
      )
    }

    if (state.watchlistedFixtures.isEmpty()) {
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
              .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "No saved matches yet",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              textAlign = TextAlign.Center,
            )
            Text(
              text = "Bookmark any upcoming fixture to keep its odds, Elo gap, and model forecast handy before kickoff.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Button(
              onClick = onBrowseFixtures,
              shape = RoundedCornerShape(12.dp),
            ) {
              Text("Browse Matches", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    } else {
      items(state.watchlistedFixtures, key = { it.fixture.id }) { item ->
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
