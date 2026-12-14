package io.github.louaynasr.globex.features.rates.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.louaynasr.globex.DataStore.PreferencesRepository
import io.github.louaynasr.globex.core.domain.NetworkResult
import io.github.louaynasr.globex.core.presentation.toUiText
import io.github.louaynasr.globex.features.rates.domain.model.Currency
import io.github.louaynasr.globex.features.rates.domain.model.Rate
import io.github.louaynasr.globex.features.rates.domain.repository.CurrencyRepository
import io.github.louaynasr.globex.features.rates.domain.usecases.GetRatesWithCurrencyUseCase
import io.github.louaynasr.globex.features.rates.presentation.components.CurrenciesDialogState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val prefsRepository: PreferencesRepository,
    private val ratesWithCurrencyUseCase: GetRatesWithCurrencyUseCase,
    private val currencyRepository: CurrencyRepository
) : ViewModel() {

    private val _homeScreenState = MutableStateFlow(HomeScreenState())
    val homeScreenState: StateFlow<HomeScreenState> = _homeScreenState.asStateFlow()

    private val _currenciesDialogState = MutableStateFlow(CurrenciesDialogState())
    val currenciesDialogState: StateFlow<CurrenciesDialogState> =
        _currenciesDialogState.asStateFlow()

    private val _notificationCurrencies = MutableStateFlow<Set<String>>(emptySet())
    val notificationCurrencies: StateFlow<Set<String>> = _notificationCurrencies.asStateFlow()

    private val _allCurrencies = MutableStateFlow<List<Currency>>(emptyList())

    private var fullRatesList: List<Rate> = emptyList()
    private var lastBaseCurrency: String? = null
    private var lastVisibleCurrencies: Set<String>? = null

    init {
        observeCurrencyPreference()
        observeDialogCurrencies()
        observeNotificationCurrencies()
    }

    private fun observeNotificationCurrencies() {
        viewModelScope.launch {
            prefsRepository.notificationCurrenciesFlow.collect {
                _notificationCurrencies.value = it
            }
        }
    }

    private fun observeDialogCurrencies() {
        viewModelScope.launch {
            combine(
                _allCurrencies,
                prefsRepository.visibleCurrenciesFlow
            ) { all, visible ->
                if (visible.isEmpty()) all else all.filter { visible.contains(it.code) }
            }.collect { filtered ->
                _currenciesDialogState.update {
                    it.copy(currencyList = filtered)
                }
            }
        }
    }

    private fun observeCurrencyPreference() {
        viewModelScope.launch {
            combine(
                prefsRepository.baseCurrencyFlow,
                prefsRepository.visibleCurrenciesFlow
            ) { base, visible ->
                base to visible
            }.collectLatest { (base, visible) ->
                val baseChanged = base != lastBaseCurrency
                val isAddition =
                    visible.isNotEmpty() && visible.any { code -> fullRatesList.none { it.code == code } }
                val wasAllAndNowSpecific =
                    lastVisibleCurrencies?.isEmpty() == true && visible.isNotEmpty()
                val wasSpecificAndNowAll =
                    lastVisibleCurrencies?.isNotEmpty() == true && visible.isEmpty()

                _currenciesDialogState.update {
                    it.copy(
                        selectedBaseCurrency = base
                    )
                }

                if (baseChanged || isAddition || wasSpecificAndNowAll || wasAllAndNowSpecific || fullRatesList.isEmpty()) {
                    fetchRatesInternal(base, visible)
                } else {
                    _homeScreenState.update {
                        it.copy(
                            base = base,
                            ratesList = if (visible.isEmpty()) {
                                fullRatesList.filter { rate -> rate.code != base }
                            } else {
                                fullRatesList.filter { rate ->
                                    visible.contains(rate.code) && rate.code != base
                                }
                            }
                        )
                    }
                }
                lastBaseCurrency = base
                lastVisibleCurrencies = visible
            }
        }
    }

    fun fetchRates() {
        viewModelScope.launch {
            val visible = prefsRepository.visibleCurrenciesFlow.first()
            fetchRatesInternal(_homeScreenState.value.base, visible)
        }
    }

    private suspend fun fetchRatesInternal(currentBase: String, visibleCurrencies: Set<String>) {
        val now = LocalDate.now()

        val lastDate = now.minusDays(1).toString()

        val quotes = if (visibleCurrencies.isNotEmpty()) {
            visibleCurrencies.joinToString(",")
        } else null

        // Determine if this is a background refresh or initial load
        val isManualRefresh = _homeScreenState.value.ratesList.isNotEmpty()

        if (isManualRefresh) {
            _homeScreenState.update {
                it.copy(
                    isRefreshing = true
                )
            }
        } else {
            _homeScreenState.update {
                it.copy(
                    isLoading = true
                )
            }
        }

        when (val result = ratesWithCurrencyUseCase.invoke(lastDate, currentBase, quotes)) {
            is NetworkResult.Success -> {
                val filteredRates = result.data.rates.filter { it.code != currentBase }
                fullRatesList = filteredRates
                _homeScreenState.update {
                    it.copy(
                        base = currentBase,
                        baseName = result.data.name,
                        baseFlagUrl = result.data.baseFlagUrl,
                        ratesList = filteredRates,
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = null
                    )
                }
            }

            is NetworkResult.Error -> {
                _homeScreenState.update {
                    it.copy(
                        base = currentBase,
                        ratesList = emptyList(),
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = result.error.toUiText()
                    )
                }
            }
        }
    }

    fun onRemoveCurrency(currencyCode: String) {
        viewModelScope.launch {
            val currentVisible = prefsRepository.visibleCurrenciesFlow.first()
            val currentBase = _homeScreenState.value.base
            val newVisible = if (currentVisible.isEmpty()) {
                // Combine fullRatesList with currentBase to ensure base currency isn't lost
                val allCurrencies = (fullRatesList.map { it.code } + currentBase).toSet()
                allCurrencies - currencyCode
            } else {
                currentVisible - currencyCode
            }
            prefsRepository.saveVisibleCurrencies(newVisible)
        }
    }

    fun onUndoRemove(currencyCode: String) {
        viewModelScope.launch {
            val currentVisible = prefsRepository.visibleCurrenciesFlow.first()
            if (currentVisible.isNotEmpty()) {
                prefsRepository.saveVisibleCurrencies(currentVisible + currencyCode)
            }
        }
    }

    fun fetchCurrencies() {
        viewModelScope.launch {
            when (val result = currencyRepository.getCurrencies()) {
                is NetworkResult.Success -> {
                    _allCurrencies.value = result.data
                    _currenciesDialogState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }

                is NetworkResult.Error -> {
                    _allCurrencies.value = emptyList()
                    _currenciesDialogState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.error.toUiText()
                        )
                    }
                }
            }
        }
    }

    fun onCurrencyChanged(newCurrency: String) {
        viewModelScope.launch {
            prefsRepository.saveBaseCurrency(newCurrency)
        }
    }

    fun onToggleNotificationCurrency(currencyCode: String, onLimitReached: () -> Unit) {
        viewModelScope.launch {
            val current = _notificationCurrencies.value
            if (current.contains(currencyCode)) {
                prefsRepository.saveNotificationCurrencies(current - currencyCode)
            } else {
                if (current.size >= 3) {
                    onLimitReached()
                } else {
                    prefsRepository.saveNotificationCurrencies(current + currencyCode)
                }
            }
        }
    }
}