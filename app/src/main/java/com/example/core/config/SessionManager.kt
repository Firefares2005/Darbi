package com.example.core.config

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.models.User
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tariki_session")

object SessionManager {
    private lateinit var dataStore: DataStore<Preferences>
    private val KEY_USER_ID   = stringPreferencesKey("user_id")
    private val KEY_USER_TYPE = stringPreferencesKey("user_type")
    private val KEY_PHONE     = stringPreferencesKey("phone")
    private val KEY_NAME      = stringPreferencesKey("user_name")
    private val KEY_AVATAR    = stringPreferencesKey("user_avatar")
    private val KEY_DARK_MODE = androidx.datastore.preferences.core.booleanPreferencesKey("dark_mode")
    private val KEY_COMPLETED_DELIVERIES = androidx.datastore.preferences.core.stringSetPreferencesKey("completed_deliveries")
    private val KEY_ACKNOWLEDGED_REJECTED_OFFERS = androidx.datastore.preferences.core.stringSetPreferencesKey("acknowledged_rejected_offers")

    fun init(context: Context) {
        dataStore = context.dataStore
    }

    suspend fun markOfferRejectedAcknowledged(id: String) {
        if (id.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_ACKNOWLEDGED_REJECTED_OFFERS] ?: emptySet()
            prefs[KEY_ACKNOWLEDGED_REJECTED_OFFERS] = current + id
        }
    }

    suspend fun getAcknowledgedRejectedOfferIds(): Set<String> {
        val prefs = dataStore.data.first()
        return prefs[KEY_ACKNOWLEDGED_REJECTED_OFFERS] ?: emptySet()
    }

    suspend fun markDeliveryCompleted(deliveryId: String) {
        if (deliveryId.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_COMPLETED_DELIVERIES] ?: emptySet()
            prefs[KEY_COMPLETED_DELIVERIES] = current + deliveryId
        }
    }

    suspend fun getCompletedDeliveryIds(): Set<String> {
        val prefs = dataStore.data.first()
        return prefs[KEY_COMPLETED_DELIVERIES] ?: emptySet()
    }

    suspend fun isDeliveryCompleted(deliveryId: String): Boolean {
        if (deliveryId.isBlank()) return false
        val prefs = dataStore.data.first()
        val current = prefs[KEY_COMPLETED_DELIVERIES] ?: emptySet()
        return deliveryId in current
    }

    suspend fun saveUser(user: User) {
        dataStore.edit { prefs ->
            prefs[KEY_USER_ID]   = user.id
            prefs[KEY_USER_TYPE] = user.userType
            prefs[KEY_PHONE]     = user.phone
            prefs[KEY_NAME]      = user.fullName ?: ""
            prefs[KEY_AVATAR]    = user.profilePhotoUrl ?: ""
        }
    }

    suspend fun getUser(): Triple<String, String, String>? {
        val prefs = dataStore.data.first()
        val id    = prefs[KEY_USER_ID]   ?: return null
        val type  = prefs[KEY_USER_TYPE] ?: return null
        val phone = prefs[KEY_PHONE]     ?: return null
        return Triple(id, type, phone)
    }

    suspend fun getUserDetails(): Map<String, String> {
        val prefs = dataStore.data.first()
        return mapOf(
            "id" to (prefs[KEY_USER_ID] ?: ""),
            "type" to (prefs[KEY_USER_TYPE] ?: ""),
            "phone" to (prefs[KEY_PHONE] ?: ""),
            "name" to (prefs[KEY_NAME] ?: ""),
            "avatar" to (prefs[KEY_AVATAR] ?: "")
        )
    }

    suspend fun clear() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_USER_ID)
            prefs.remove(KEY_USER_TYPE)
            prefs.remove(KEY_PHONE)
            prefs.remove(KEY_NAME)
            prefs.remove(KEY_AVATAR)
            // Note: KEY_DARK_MODE is NOT removed here to persist the user's theme preference
        }
    }

    suspend fun setDarkMode(isDark: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_DARK_MODE] = isDark
        }
    }

    fun isDarkMode(): kotlinx.coroutines.flow.Flow<Boolean> {
        return dataStore.data.map { prefs ->
            prefs[KEY_DARK_MODE] ?: false
        }
    }
}
