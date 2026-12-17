package com.example.presentation.auth

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.config.SessionManager
import com.example.data.models.User
import com.example.data.repository.TarikiRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "AuthViewModel"

    // ⚠️ ضع هنا اسم بوت تيليجرام الخاص بك (بدون @)
    private val TELEGRAM_BOT_USERNAME = "TarikiLoginBot"

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** مستخدم دخل بغوغل/تيليجرام وينتظر ربط رقم الهاتف (لا تُحفظ الجلسة قبل ذلك). */
    private val _pendingSocialUser = MutableStateFlow<User?>(null)
    val pendingSocialUser: StateFlow<User?> = _pendingSocialUser.asStateFlow()

    private val _lastAuthProvider = MutableStateFlow<String?>(null)
    val lastAuthProvider: StateFlow<String?> = _lastAuthProvider.asStateFlow()

    fun setError(message: String?) {
        _error.value = message
    }

    // ───────────────────────── الدخول برقم الهاتف ─────────────────────────
    fun loginWithPhone(
        phone: String,
        userType: String,
        onNavigateToProfile: (phone: String, userType: String) -> Unit,
        onNavigateToHome: (phone: String, userType: String) -> Unit
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            val deviceId = getDeviceId()
            val pending = _pendingSocialUser.value

            // إن كان المستخدم قادماً من غوغل/تيليجرام نربط الرقم بحسابه بدل إنشاء حساب جديد
            val result = if (pending != null) {
                TarikiRepository.linkPhoneToUser(pending.id, phone)
            } else {
                TarikiRepository.loginOrRegister(phone, userType, deviceId)
            }

            result
                .onSuccess { user ->
                    _isLoading.value = false
                    _pendingSocialUser.value = null
                    SessionManager.saveUser(user)

                    if (user.fullName.isNullOrBlank()) {
                        onNavigateToProfile(user.phone, user.userType)
                    } else {
                        onNavigateToHome(user.phone, user.userType)
                    }
                }
                .onFailure { exception ->
                    handleFailure(exception) { msg -> _error.value = msg }
                }
        }
    }

    // ───────────────────────── غوغل ← شاشة الرقم ─────────────────────────
    fun startGoogleSignIn(email: String, userType: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            TarikiRepository.loginWithGoogle(email, userType, getDeviceId())
                .onSuccess { user ->
                    _lastAuthProvider.value = "google"
                    _pendingSocialUser.value = user
                    _isLoading.value = false
                    onDone()
                }
                .onFailure { handleFailure(it) { } }
        }
    }

    // ───────────────────────── تيليجرام ← شاشة الرقم ─────────────────────────
    /**
     * 1) نفتح بوت تيليجرام برابط يحمل رمزاً عشوائياً.
     * 2) البوت (عبر Edge Function) يسجّل الرمز مع هوية المستخدم.
     * 3) التطبيق يسأل كل ثانيتين حتى يتأكد الدخول (دقيقتان كحد أقصى).
     */
    fun startTelegramSignIn(userType: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            val token = UUID.randomUUID().toString().replace("-", "")
            val link = "https://t.me/$TELEGRAM_BOT_USERNAME?start=$token"

            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                getApplication<Application>().startActivity(intent)
            } catch (e: Exception) {
                _isLoading.value = false
                _error.value = "تعذّر فتح تيليجرام. تأكد من تثبيت التطبيق."
                return@launch
            }

            val deviceId = getDeviceId()
            val deadline = System.currentTimeMillis() + 120_000L

            while (System.currentTimeMillis() < deadline) {
                delay(2_000L)
                val result = TarikiRepository.pollTelegramLogin(token, userType, deviceId)
                val user = result.getOrNull()
                if (user != null) {
                    _lastAuthProvider.value = "telegram"
                    _pendingSocialUser.value = user
                    _isLoading.value = false
                    onDone()
                    return@launch
                }
                result.exceptionOrNull()?.let {
                    handleFailure(it) { }
                    return@launch
                }
            }

            _isLoading.value = false
            _error.value = "انتهت مهلة تسجيل الدخول عبر تيليجرام. حاول مجدداً."
        }
    }

    // ───────────────────────── (قديم) يبقى كما هو للتوافق ─────────────────────────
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
