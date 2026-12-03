package io.github.louaynasr.globex.features.settings.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.louaynasr.globex.DataStore.PreferencesRepository
import io.github.louaynasr.globex.core.domain.NetworkResult
import io.github.louaynasr.globex.core.util.NotificationHelper
import io.github.louaynasr.globex.features.rates.domain.usecases.GetRatesWithCurrencyUseCase
import kotlinx.coroutines.flow.first
import java.time.LocalDate

@HiltWorker
class NotificationWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val prefsRepository: PreferencesRepository,
    private val ratesWithCurrencyUseCase: GetRatesWithCurrencyUseCase,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val enabled = prefsRepository.notificationsEnabledFlow.first()
        if (!enabled) {
            return Result.success()
        }

        val baseCurrency = prefsRepository.baseCurrencyFlow.first()
        val selectedCurrencies = prefsRepository.notificationCurrenciesFlow.first()
        val visibleCurrencies = prefsRepository.visibleCurrenciesFlow.first()

        // If user explicitly selected notification currencies, use them (filtered by visible currencies).
        // Otherwise, fall back to visible currencies or default currencies so notifications aren't silently skipped.
        val currenciesToNotify = if (selectedCurrencies.isNotEmpty()) {
            val filtered = selectedCurrencies.filter {
                visibleCurrencies.isEmpty() || visibleCurrencies.contains(it)
            }
            filtered.ifEmpty { visibleCurrencies.take(3).toList() }
        } else if (visibleCurrencies.isNotEmpty()) {
            visibleCurrencies.take(3).toList()
        } else {
            listOf("EUR", "GBP", "JPY")
        }

        val quotes = currenciesToNotify.joinToString(",")

        val lastDate = LocalDate.now().minusDays(1).toString()

        return when (val result = ratesWithCurrencyUseCase(lastDate, baseCurrency, quotes)) {
            is NetworkResult.Success -> {
                val rates = result.data.rates
                if (rates.isNotEmpty()) {
                    val message = rates.joinToString("\n") { rate ->
                        val trendIcon = when (rate.trend) {
                            io.github.louaynasr.globex.features.rates.domain.model.Trend.UP -> "↑"
                            io.github.louaynasr.globex.features.rates.domain.model.Trend.DOWN -> "↓"
                            io.github.louaynasr.globex.features.rates.domain.model.Trend.SAME -> "→"
                        }
                        "${rate.code} ${rate.name}: ${rate.rate} ($trendIcon ${rate.changePercentage})"
                    }
                    notificationHelper.showNotification(
                        title = "Daily Currency Rates ($baseCurrency)",
                        message = message
                    )
                }
                Result.success()
            }

            is NetworkResult.Error -> {
                Result.retry()
            }
        }
    }
}
