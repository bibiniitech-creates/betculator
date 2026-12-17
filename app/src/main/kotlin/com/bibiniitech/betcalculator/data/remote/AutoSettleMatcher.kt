package com.bibiniitech.betcalculator.data.remote

import com.bibiniitech.betcalculator.data.local.PredictionLogEntity
import java.util.Locale

object AutoSettleMatcher {

  fun findMatch(
    log: PredictionLogEntity,
    results: List<FinishedMatchResult>,
  ): FinishedMatchResult? {
    if (!log.fixtureId.isNullOrBlank()) {
      results.firstOrNull { it.fixtureId == log.fixtureId }?.let { return it }
    }
    return results.firstOrNull { r ->
      fuzzyTeamMatch(log.homeTeamName, r.homeTeamName) && fuzzyTeamMatch(log.awayTeamName, r.awayTeamName)
    }
  }

  fun fuzzyTeamMatch(localName: String, remoteName: String): Boolean {
    val a = normalize(localName)
    val b = normalize(remoteName)
    return a.isNotBlank() && b.isNotBlank() && (a.contains(b) || b.contains(a))
  }

  private fun normalize(name: String): String = name
    .lowercase(Locale.US)
    .replace(" fc", "")
    .replace(" cf", "")
    .replace(" sc", "")
    .trim()
}
