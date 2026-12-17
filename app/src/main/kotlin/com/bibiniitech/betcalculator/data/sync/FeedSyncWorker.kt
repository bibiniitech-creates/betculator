package com.bibiniitech.betcalculator.data.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.bibiniitech.betcalculator.data.BetculatorRepository
import com.bibiniitech.betcalculator.widget.BetculatorWidgetProvider
import java.util.concurrent.TimeUnit

/**
 * Periodic background worker that downloads the compact shared JSON cache feed
 * every 8 hours on connected networks and auto-settles completed logged predictions.
 */
class FeedSyncWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val repository = BetculatorRepository(applicationContext)
    repository.ensureSeeded()

    val prefs = repository.preferencesStore.state.value
    if (!prefs.autoSyncEnabled || prefs.sharedFeedUrl.isBlank()) {
      return Result.success()
    }

    val syncResult = repository.syncSharedCacheFeed(prefs.sharedFeedUrl)
    BetculatorWidgetProvider.requestUpdate(applicationContext)
    if (syncResult.success) {
      BetculatorNotificationHelper.evaluateAndNotify(applicationContext, repository)
    }
    return if (syncResult.success) Result.success() else Result.retry()
  }
}

object FeedSyncScheduler {

  private const val UNIQUE_WORK_NAME = "betculator_feed_periodic_sync"

  fun schedulePeriodicSync(context: Context) {
    val constraints = Constraints.Builder()
      .setRequiredNetworkType(NetworkType.CONNECTED)
      .build()

    val request = PeriodicWorkRequestBuilder<FeedSyncWorker>(8, TimeUnit.HOURS)
      .setConstraints(constraints)
      .build()

    WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
      UNIQUE_WORK_NAME,
      ExistingPeriodicWorkPolicy.KEEP,
      request,
    )
  }

  fun cancelPeriodicSync(context: Context) {
    WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
  }
}
