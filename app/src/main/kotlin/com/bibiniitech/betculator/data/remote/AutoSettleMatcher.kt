package com.bibiniitech.betculator.data.remote

import com.bibiniitech.betculator.data.local.PredictionLogEntity
import java.text.Normalizer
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
    return a.isNotBlank() && b.isNotBlank() && (a == b || a.contains(b) || b.contains(a))
  }

  fun normalize(name: String): String {
    val ascii = Normalizer.normalize(name, Normalizer.Form.NFD)
      .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
      .lowercase(Locale.US)
      .replace("-", " ")
      .replace(".", " ")
      .replace("&", " ")
    val stripped = ascii
      .replace(Regex("\\b(fc|cf|sc|ac|afc|sfc|fk|sk|if|bk|ud|cd|ca|sv|rc|rcd|as|us|ss|ssc|club|deportivo|atletico|sporting)\\b"), " ")
      .replace(Regex("\\b(19\\d{2}|20\\d{2}|18\\d{2})\\b"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
    return stripped.ifBlank { ascii.replace(Regex("\\s+"), " ").trim() }
  }
}
