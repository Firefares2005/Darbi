package com.example.presentation.auth

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.config.SessionManager
import com.example.data.models.User
import com.example.data.repository.TarikiRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "AuthViewModel"

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /**
     * Checks if the user exists with the entered phone number.
     * Direct login - NO OTP/SMS.
     */
    fun loginOrRegister(
        phone: String,
        userType: String,
        onExistingUser: (User) -> Unit,
        onNewUser: (User) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val deviceId = getDeviceId()

            TarikiRepository.loginOrRegister(phone, userType, deviceId)
                .onSuccess { user ->
                    _isLoading.value = false
                    SessionManager.saveUser(user)
                    
                    if (user.fullName.isNullOrBlank()) {
                        onNewUser(user)
                    } else {
                        onExistingUser(user)
                    }
                }
                .onFailure { exception ->
                    handleFailure(exception, onError)
                }
        }
    }

    fun loginWithGoogle(
        email: String,
        userType: String,
        onExistingUser: (User) -> Unit,
        onNewUser: (User) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val deviceId = getDeviceId()

            TarikiRepository.loginWithGoogle(email, userType, deviceId)
                .onSuccess { user ->
                    _isLoading.value = false
                    SessionManager.saveUser(user)
                    
                    if (user.fullName.isNullOrBlank()) {
                        onNewUser(user)
                    } else {
                        onExistingUser(user)
                    }
                }
                .onFailure { exception ->
                    handleFailure(exception, onError)
                }
        }
    }

    private fun getDeviceId(): String {
        return try {
            android.provider.Settings.Secure.getString(
                getApplication<Application>().contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            ) ?: "simulated_device_id"
        } catch (e: Exception) {
            "simulated_device_id"
        }
    }

    private fun handleFailure(exception: Throwable, onError: (String) -> Unit) {
        _isLoading.value = false
        val errorMsg = when (exception.message) {
            "BANNED_DEVICE" -> "عذراً، هذا الجهاز تم حظره من استخدام تطبيق طريقي بسبب مخالفة الشروط والسياسات."
            "BANNED_USER" -> "عذراً، هذا الحساب تم إيقافه بشكل كلي. يرجى مراجعة الإدارة."
            else -> "حدث خطأ بالاتصال بالخادم. يرجى المحاولة لاحقاً."
        }
        _error.value = errorMsg
        onError(errorMsg)
        Log.e(TAG, "Auth failed", exception)
    }
}
