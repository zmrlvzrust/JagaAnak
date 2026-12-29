package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jagaAnakDataStore: DataStore<Preferences> by preferencesDataStore(name = "jaga_anak_session")

data class LocalSession(
    val role: DeviceRole = DeviceRole.NONE,
    val familyId: String = "",
    val deviceId: String = "",
    val childName: String = "",
)

class SessionStore(context: Context) {
    private val dataStore = context.applicationContext.jagaAnakDataStore

    private object Keys {
        val ROLE = stringPreferencesKey("device_role")
        val FAMILY_ID = stringPreferencesKey("family_id")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val CHILD_NAME = stringPreferencesKey("child_name")
    }

    val sessionFlow: Flow<LocalSession> = dataStore.data.map { prefs ->
        LocalSession(
            role = DeviceRole.fromRaw(prefs[Keys.ROLE].orEmpty()),
            familyId = prefs[Keys.FAMILY_ID].orEmpty(),
            deviceId = prefs[Keys.DEVICE_ID].orEmpty(),
            childName = prefs[Keys.CHILD_NAME].orEmpty(),
        )
    }

    suspend fun saveSession(role: DeviceRole, familyId: String, deviceId: String = "", childName: String = "") {
        dataStore.edit { prefs ->
            prefs[Keys.ROLE] = role.raw
            prefs[Keys.FAMILY_ID] = familyId
            prefs[Keys.DEVICE_ID] = deviceId
            prefs[Keys.CHILD_NAME] = childName
        }
    }

    suspend fun clearSession() {
        dataStore.edit { prefs -> prefs.clear() }
    }
}
