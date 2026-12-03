package io.github.louaynasr.globex.DataStore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

object PreferencesKeys {
    val BASE_CURRENCY_KEY = stringPreferencesKey("base_currency")
    val CONVERTER_FIRST_CURRENCY_KEY = stringPreferencesKey("converter_first_currency")
    val CONVERTER_SECOND_CURRENCY_KEY = stringPreferencesKey("converter_second_currency")
    val DARK_MODE_KEY = booleanPreferencesKey("dark_mode")
    val VISIBLE_CURRENCIES_KEY = stringSetPreferencesKey("visible_currencies")
    val NOTIFICATIONS_ENABLED_KEY = booleanPreferencesKey("notifications_enabled")
    val NOTIFICATION_TIME_KEY = stringPreferencesKey("notification_time")
    val NOTIFICATION_CURRENCIES_KEY = stringSetPreferencesKey("notification_currencies")
}


class PreferencesRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : PreferencesRepository {

    override val baseCurrencyFlow: Flow<String> =
        dataStore.data.map { it[PreferencesKeys.BASE_CURRENCY_KEY] ?: "USD" }

    override val converterFirstCurrencyFlow: Flow<String> =
        dataStore.data.map { it[PreferencesKeys.CONVERTER_FIRST_CURRENCY_KEY] ?: "USD" }

    override val converterSecondCurrencyFlow: Flow<String> =
        dataStore.data.map { it[PreferencesKeys.CONVERTER_SECOND_CURRENCY_KEY] ?: "EUR" }

    override val isDarkModeFlow: Flow<Boolean> =
        dataStore.data.map { it[PreferencesKeys.DARK_MODE_KEY] ?: false }

    override val visibleCurrenciesFlow: Flow<Set<String>> =
        dataStore.data.map { it[PreferencesKeys.VISIBLE_CURRENCIES_KEY] ?: emptySet() }

    override val notificationsEnabledFlow: Flow<Boolean> =
        dataStore.data.map { it[PreferencesKeys.NOTIFICATIONS_ENABLED_KEY] ?: false }

    override val notificationTimeFlow: Flow<String> =
        dataStore.data.map { it[PreferencesKeys.NOTIFICATION_TIME_KEY] ?: "09:00" }

    override val notificationCurrenciesFlow: Flow<Set<String>> =
        dataStore.data.map {
            val result = it[PreferencesKeys.NOTIFICATION_CURRENCIES_KEY] ?: emptySet()
            println("notificationCurrenciesFlow: $result")
            result
        }

    override suspend fun saveBaseCurrency(currency: String) {
        dataStore.edit { it[PreferencesKeys.BASE_CURRENCY_KEY] = currency }
    }

    override suspend fun saveConverterFirstCurrency(currency: String) {
        dataStore.edit { it[PreferencesKeys.CONVERTER_FIRST_CURRENCY_KEY] = currency }
    }

    override suspend fun saveConverterSecondCurrency(currency: String) {
        dataStore.edit { it[PreferencesKeys.CONVERTER_SECOND_CURRENCY_KEY] = currency }
    }

    override suspend fun saveDarkMode(isDarkMode: Boolean) {
        dataStore.edit { it[PreferencesKeys.DARK_MODE_KEY] = isDarkMode }
    }

    override suspend fun saveVisibleCurrencies(currencies: Set<String>) {
        dataStore.edit { it[PreferencesKeys.VISIBLE_CURRENCIES_KEY] = currencies }
    }

    override suspend fun saveNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[PreferencesKeys.NOTIFICATIONS_ENABLED_KEY] = enabled }
    }

    override suspend fun saveNotificationTime(time: String) {
        dataStore.edit { it[PreferencesKeys.NOTIFICATION_TIME_KEY] = time }
    }

    override suspend fun saveNotificationCurrencies(currencies: Set<String>) {
        dataStore.edit { it[PreferencesKeys.NOTIFICATION_CURRENCIES_KEY] = currencies }
    }
}