package io.github.louaynasr.globex.features.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.louaynasr.globex.DataStore.PreferencesRepository
import io.github.louaynasr.globex.features.settings.domain.NotificationScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val notificationScheduler: NotificationScheduler
) : ViewModel() {

    val isDarkMode = preferencesRepository.isDarkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val notificationsEnabled = preferencesRepository.notificationsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val notificationTime = preferencesRepository.notificationTimeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "09:00")

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.saveDarkMode(enabled)
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.saveNotificationsEnabled(enabled)
            if (enabled) {
                val time = preferencesRepository.notificationTimeFlow.first()
                notificationScheduler.scheduleDailyNotification(time)
            } else {
                notificationScheduler.cancelNotification()
            }
        }
    }

    fun updateNotificationTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            val timeString = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
            preferencesRepository.saveNotificationTime(timeString)
            if (preferencesRepository.notificationsEnabledFlow.first()) {
                notificationScheduler.scheduleDailyNotification(timeString)
            }
        }
    }
}
