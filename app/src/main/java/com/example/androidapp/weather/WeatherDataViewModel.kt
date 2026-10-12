package com.example.androidapp.weather

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class WeatherUiState {

    object Loading : WeatherUiState()

    data class Success(
        val result: WeatherResult
    ) : WeatherUiState()

    data class Error(
        val message: String
    ) : WeatherUiState()
}


class WeatherDataViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository =
        WeatherRepository(application)

    private val _uiState =
        MutableStateFlow<WeatherUiState>(
            WeatherUiState.Loading
        )

    val uiState: StateFlow<WeatherUiState> =
        _uiState.asStateFlow()


    init {

        refreshWeather()

        // Refresh every 30 minutes while this ViewModel exists.
        viewModelScope.launch {

            while (true) {

                delay(
                    30 * 60 * 1000L
                )

                refreshWeather()
            }
        }
    }


    fun refreshWeather() {

        viewModelScope.launch {

            try {

                val result =
                    repository
                        .getEdmontonWeather()

                _uiState.value =
                    WeatherUiState.Success(
                        result
                    )

            } catch (e: Exception) {

                _uiState.value =
                    WeatherUiState.Error(
                        "Weather unavailable. Connect to the internet and tap refresh."
                    )
            }
        }
    }
}