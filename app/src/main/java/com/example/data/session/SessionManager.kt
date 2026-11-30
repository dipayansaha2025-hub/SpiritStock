package com.example.data.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "barledger_session")

enum class UserRole {
    NONE,
    OWNER,
    EMPLOYEE
}

data class UserSession(
    val role: UserRole = UserRole.NONE,
    val displayName: String = "",
    val phoneNumber: String = "",
    val employeeId: Long? = null,
    val socketHost: String = "127.0.0.1",
    val socketPort: Int = 9876
)

class SessionManager(private val context: Context) {

    private object Keys {
        val ROLE = stringPreferencesKey("session_role")
        val DISPLAY_NAME = stringPreferencesKey("session_display_name")
        val PHONE_NUMBER = stringPreferencesKey("session_phone")
        val EMPLOYEE_ID = longPreferencesKey("session_employee_id")
        val SOCKET_HOST = stringPreferencesKey("socket_host")
        val SOCKET_PORT = stringPreferencesKey("socket_port")
    }

    val sessionFlow: Flow<UserSession> = context.dataStore.data.map { prefs ->
        val roleRaw = prefs[Keys.ROLE] ?: UserRole.NONE.name
        val role = UserRole.entries.firstOrNull { it.name == roleRaw } ?: UserRole.NONE
        UserSession(
            role = role,
            displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
            phoneNumber = prefs[Keys.PHONE_NUMBER].orEmpty(),
            employeeId = prefs[Keys.EMPLOYEE_ID]?.takeIf { it > 0L },
            socketHost = prefs[Keys.SOCKET_HOST] ?: "127.0.0.1",
            socketPort = prefs[Keys.SOCKET_PORT]?.toIntOrNull() ?: 9876
        )
    }

    suspend fun saveOwnerSession(ownerName: String, phone: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ROLE] = UserRole.OWNER.name
            prefs[Keys.DISPLAY_NAME] = ownerName
            prefs[Keys.PHONE_NUMBER] = phone
            prefs.remove(Keys.EMPLOYEE_ID)
        }
    }

    suspend fun saveEmployeeSession(employeeId: Long, name: String, phone: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ROLE] = UserRole.EMPLOYEE.name
            prefs[Keys.DISPLAY_NAME] = name
            prefs[Keys.PHONE_NUMBER] = phone
            prefs[Keys.EMPLOYEE_ID] = employeeId
        }
    }

    suspend fun saveSocketTarget(host: String, port: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SOCKET_HOST] = host.trim().ifBlank { "127.0.0.1" }
            prefs[Keys.SOCKET_PORT] = port.coerceIn(1024, 65535).toString()
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs[Keys.ROLE] = UserRole.NONE.name
            prefs.remove(Keys.DISPLAY_NAME)
            prefs.remove(Keys.PHONE_NUMBER)
            prefs.remove(Keys.EMPLOYEE_ID)
        }
    }

    companion object {
        fun hashPin(pin: String): String {
            if (pin.isBlank()) return ""
            val bytes = MessageDigest.getInstance("SHA-256").digest(pin.trim().toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun normalizePhone(phone: String): String {
            return phone.filter { it.isDigit() }
        }
    }
}
