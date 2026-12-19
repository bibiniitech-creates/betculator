package com.bibiniitech.betculator.data.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bibiniitech.betculator.MainActivity
import com.bibiniitech.betculator.R
import com.bibiniitech.betculator.data.BetculatorRepository
import com.bibiniitech.betculator.engine.DixonColesEngine
import com.bibiniitech.betculator.engine.VolatilityLevel
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BetculatorNotificationHelper {

  private const val CHANNEL_ID = "betculator_alerts"
  private const val PREFS_NOTIFIED = "betculator_notified_alerts"

  fun ensureChannel(context: Context) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    val channel = NotificationChannel(
      CHANNEL_ID,
      "Match & Value Alerts",
      NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
      description = "Saved match kickoff reminders, injury flags, and high-value statistical edges."
    }
    manager.createNotificationChannel(channel)
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  suspend fun evaluateAndNotify(context: Context, repository: BetculatorRepository) = withContext(Dispatchers.Default) {
    val prefs = repository.preferencesStore.state.value
    if (!prefs.notificationsEnabled || !hasNotificationPermission(context)) return@withContext

    ensureChannel(context)
    val leagues = repository.getLeaguesSnapshot().associateBy { it.id }
    val teams = repository.getTeamsSnapshot().associateBy { it.id }
    val fixtures = repository.getFixturesSnapshot()
    if (fixtures.isEmpty()) return@withContext

    val accuracyConfig = prefs.toAccuracyConfig()
    val nowMs = System.currentTimeMillis()
    val alertStore = context.getSharedPreferences(PREFS_NOTIFIED, Context.MODE_PRIVATE)

    // 1. Saved match kickoff reminder (within next 90 minutes)
    val upcomingSaved = fixtures.firstOrNull { f ->
      f.isWatchlisted && f.kickoffEpochMs in (nowMs + 5 * 60_000L)..(nowMs + 90 * 60_000L) &&
        !alertStore.getBoolean("kickoff_${f.id}", false)
    }
    if (upcomingSaved != null) {
      val h = teams[upcomingSaved.homeTeamId]?.name ?: "Home"
      val a = teams[upcomingSaved.awayTeamId]?.name ?: "Away"
      val mins = ((upcomingSaved.kickoffEpochMs - nowMs) / 60_000L).coerceAtLeast(5L)
      postNotification(
        context = context,
        id = 1001,
        title = "Kickoff in ${mins}m: $h vs $a",
        body = "Your saved match starts soon (${upcomingSaved.kickoffLabel}). Tap to inspect latest odds & xG.",
      )
      alertStore.edit().putBoolean("kickoff_${upcomingSaved.id}", true).apply()
    }

    // 2. Saved match key injury alert
    val injuredSaved = fixtures.firstOrNull { f ->
      f.isWatchlisted &&
        (f.homeStrikerOut || f.awayStrikerOut || f.homeDefenderOrGkOut || f.awayDefenderOrGkOut) &&
        !alertStore.getBoolean("injury_${f.id}", false)
    }
    if (injuredSaved != null) {
      val h = teams[injuredSaved.homeTeamId]?.shortName ?: "HOME"
      val a = teams[injuredSaved.awayTeamId]?.shortName ?: "AWAY"
      val notes = buildList {
        if (injuredSaved.homeStrikerOut) add("$h Striker Out")
        if (injuredSaved.homeDefenderOrGkOut) add("$h GK/CB Out")
        if (injuredSaved.awayStrikerOut) add("$a Striker Out")
        if (injuredSaved.awayDefenderOrGkOut) add("$a GK/CB Out")
      }.joinToString(" • ")
      postNotification(
        context = context,
        id = 1002,
        title = "Injury Alert: $h vs $a",
        body = "Updated squad news on your saved match: $notes.",
      )
      alertStore.edit().putBoolean("injury_${injuredSaved.id}", true).apply()
    }

    // 3. Best high-value edge fixture across synced matches
    val bestValue = fixtures
      .filter { !it.isSeeded }
      .mapNotNull { f ->
        val h = teams[f.homeTeamId] ?: return@mapNotNull null
        val a = teams[f.awayTeamId] ?: return@mapNotNull null
        val lg = leagues[f.leagueId] ?: return@mapNotNull null
        val fc = DixonColesEngine.forecastMatch(
          homeTeam = h.toDomain(),
          awayTeam = a.toDomain(),
          league = lg.toDomain(),
          context = f.toDefaultContext(),
          odds = f.toOddsInput(),
          config = accuracyConfig,
        )
        if (fc.topRecommendation.isValueEdge && fc.volatility.level != VolatilityLevel.HIGH) {
          Pair(f, fc)
        } else {
          null
        }
      }
      .maxByOrNull { it.second.topRecommendation.edgePct ?: 0.0 }

    if (bestValue != null && !alertStore.getBoolean("edge_${bestValue.first.id}", false)) {
      val (fx, fc) = bestValue
      val rec = fc.topRecommendation
      val edgeStr = String.format(Locale.US, "%+.1f%%", rec.edgePct ?: 0.0)
      val probStr = String.format(Locale.US, "%.0f%%", rec.modelProbability * 100.0)
      postNotification(
        context = context,
        id = 1003,
        title = "Value Edge ($edgeStr): ${fc.homeTeam.shortName} vs ${fc.awayTeam.shortName}",
        body = "${rec.selection} ($probStr model • ${fc.league.name})",
      )
      alertStore.edit().putBoolean("edge_${fx.id}", true).apply()
    }
  }

  private fun postNotification(
    context: Context,
    id: Int,
    title: String,
    body: String,
  ) {
    if (!hasNotificationPermission(context)) return
    val openIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
      context,
      id,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setContentIntent(pendingIntent)
      .setAutoCancel(true)
      .build()
    try {
      NotificationManagerCompat.from(context).notify(id, notification)
    } catch (_: SecurityException) {
      // Guarded against runtime permission revocation
    }
  }
}
