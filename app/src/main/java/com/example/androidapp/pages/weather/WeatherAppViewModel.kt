package com.example.androidapp.pages.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidapp.repository.PasswordRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WeatherAppViewModel(
    private val passwordRepository: PasswordRepository
) : ViewModel() {

    private val _passcode = MutableStateFlow("")
    val passcode: StateFlow<String> = _passcode.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _passcodeError = MutableStateFlow(false)
    val passcodeError: StateFlow<Boolean> = _passcodeError.asStateFlow()

    fun updatePasscode(newPasscode: String) {
        _passcode.value = newPasscode
    }

    fun checkPasscode() {
        viewModelScope.launch {
            val isCorrect = passwordRepository.verifyPassword(_passcode.value)

            _isUnlocked.value = isCorrect
            _passcodeError.value = !isCorrect
        }
    }
}