package com.bibiniitech.betcalculator.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.bibiniitech.betcalculator.MainActivity
import com.bibiniitech.betcalculator.R
import com.bibiniitech.betcalculator.data.BetculatorRepository
import com.bibiniitech.betcalculator.engine.DixonColesEngine
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Lightweight Android Home Screen Widget displaying today's top 3 value edges / saved fixtures
 * computed directly from the offline Room cache + Dixon-Coles engine.
 */
class BetculatorWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        updateWidgets(context, appWidgetManager, appWidgetIds)
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    fun requestUpdate(context: Context) {
      val appContext = context.applicationContext
      val mgr = AppWidgetManager.getInstance(appContext)
      val ids = mgr.getAppWidgetIds(ComponentName(appContext, BetculatorWidgetProvider::class.java))
      if (ids.isEmpty()) return
      CoroutineScope(Dispatchers.IO).launch {
        updateWidgets(appContext, mgr, ids)
      }
    }

    private suspend fun updateWidgets(
      context: Context,
      manager: AppWidgetManager,
      appWidgetIds: IntArray,
    ) {
      val repository = BetculatorRepository(context)
      repository.ensureSeeded()
      val prefs = repository.preferencesStore.state.value
      val leagues = repository.getLeaguesSnapshot().associateBy { it.id }
      val teams = repository.getTeamsSnapshot().associateBy { it.id }
      val allFixtures = repository.getFixturesSnapshot()
      val hasLive = allFixtures.any { !it.isSeeded }
      val candidates = if (hasLive && prefs.hideDemoFixturesWhenLive) {
        allFixtures.filter { !it.isSeeded }
      } else {
        allFixtures
      }

      val accuracyConfig = prefs.toAccuracyConfig()
      val topThree = candidates.mapNotNull { fx ->
        val h = teams[fx.homeTeamId] ?: return@mapNotNull null
        val a = teams[fx.awayTeamId] ?: return@mapNotNull null
        val lg = leagues[fx.leagueId] ?: return@mapNotNull null
        val fc = DixonColesEngine.forecastMatch(
          homeTeam = h.toDomain(),
          awayTeam = a.toDomain(),
          league = lg.toDomain(),
          context = fx.toDefaultContext(),
          odds = fx.toOddsInput(),
          config = accuracyConfig,
        )
        Pair(fx, fc)
      }
        .sortedWith(
          compareByDescending<Pair<com.bibiniitech.betcalculator.data.local.FixtureEntity, com.bibiniitech.betcalculator.engine.MatchForecast>> {
            it.second.topRecommendation.isValueEdge
          }
            .thenByDescending { it.first.isWatchlisted }
            .thenByDescending { it.second.topRecommendation.edgePct ?: Double.NEGATIVE_INFINITY }
            .thenByDescending { it.second.topRecommendation.modelProbability },
        )
        .take(3)

      val openIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val pendingIntent = PendingIntent.getActivity(
        context,
        0,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val rowIds = listOf(
        Triple(R.id.widget_row_1, R.id.widget_match_1, R.id.widget_pick_1),
        Triple(R.id.widget_row_2, R.id.widget_match_2, R.id.widget_pick_2),
        Triple(R.id.widget_row_3, R.id.widget_match_3, R.id.widget_pick_3),
      )

      for (widgetId in appWidgetIds) {
        val views = RemoteViews(context.packageName, R.layout.widget_betculator)
        views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
        views.setTextViewText(
          R.id.widget_subtitle,
          if (hasLive) "Live Feed • Top Picks" else "Offline Mode • Top Picks",
        )

        rowIds.forEachIndexed { idx, (rowId, matchId, pickId) ->
          val item = topThree.getOrNull(idx)
          if (item != null) {
            val (fx, fc) = item
            val rec = fc.topRecommendation
            val probStr = String.format(Locale.US, "%.0f%%", rec.modelProbability * 100.0)
            val edgeStr = rec.edgePct?.let { String.format(Locale.US, " (%+.1f%%)", it) } ?: ""
            views.setViewVisibility(rowId, View.VISIBLE)
            views.setTextViewText(
              matchId,
              "${fc.homeTeam.shortName} vs ${fc.awayTeam.shortName} • ${fx.kickoffLabel}",
            )
            views.setTextViewText(pickId, "${rec.selection} $probStr$edgeStr")
          } else {
            views.setViewVisibility(rowId, View.GONE)
          }
        }
        manager.updateAppWidget(widgetId, views)
      }
    }
  }
}
