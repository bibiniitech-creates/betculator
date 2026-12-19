package com.bibiniitech.betculator.data.remote

import com.bibiniitech.betculator.data.local.PredictionLogEntity
import java.text.Normalizer
import java.util.Locale

object AutoSettleMatcher {

  private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
  private val CLUB_TOKENS_REGEX = Regex(
    "\\b(fc|cf|sc|ac|afc|sfc|fk|sk|if|bk|ud|cd|ca|sv|rc|rcd|as|us|ss|ssc|club|deportivo|atletico|sporting)\\b",
  )
  private val YEAR_TOKENS_REGEX = Regex("\\b(19\\d{2}|20\\d{2}|18\\d{2})\\b")
  private val WHITESPACE_REGEX = Regex("\\s+")

  fun findMatch(
    log: PredictionLogEntity,
    results: List<FinishedMatchResult>,
  ): FinishedMatchResult? {
    if (!log.fixtureId.isNullOrBlank()) {
      results.firstOrNull { it.fixtureId == log.fixtureId }?.let { return it }
    }
    val logHome = normalize(log.homeTeamName)
    val logAway = normalize(log.awayTeamName)
    if (logHome.isBlank() || logAway.isBlank()) return null
    return results.firstOrNull { r ->
      normalizedMatch(logHome, normalize(r.homeTeamName)) &&
        normalizedMatch(logAway, normalize(r.awayTeamName))
    }
  }

  fun fuzzyTeamMatch(localName: String, remoteName: String): Boolean {
    return normalizedMatch(normalize(localName), normalize(remoteName))
  }

  fun normalizedMatch(a: String, b: String): Boolean {
    return a.isNotBlank() && b.isNotBlank() && (a == b || a.contains(b) || b.contains(a))
  }

  fun normalize(name: String): String {
    if (name.isBlank()) return ""
    val ascii = Normalizer.normalize(name, Normalizer.Form.NFD)
      .replace(DIACRITICS_REGEX, "")
      .lowercase(Locale.US)
      .replace('-', ' ')
      .replace('.', ' ')
      .replace('&', ' ')
    val stripped = ascii
      .replace(CLUB_TOKENS_REGEX, " ")
      .replace(YEAR_TOKENS_REGEX, " ")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
    return stripped.ifBlank { ascii.replace(WHITESPACE_REGEX, " ").trim() }
  }
}
