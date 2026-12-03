package io.github.louaynasr.globex.features.settings.domain

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.louaynasr.globex.features.settings.data.NotificationWorker
import java.time.Duration
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val WORK_NAME = "daily_currency_notification"
    }

    fun scheduleDailyNotification(timeString: String) {
        val workManager = WorkManager.getInstance(context)

        val time = LocalTime.parse(timeString)
        val now = LocalTime.now()

        var delay = Duration.between(now, time)
        if (delay.isNegative || delay.isZero) {
            delay = delay.plusDays(1)
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<NotificationWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            workRequest
        )
    }

    fun cancelNotification() {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}
