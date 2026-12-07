package com.example.data.firestore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.localization.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bihanDataStore by preferencesDataStore(name = "bihan_prefs")

data class RememberedAccount(
    val uid: String,
    val email: String,
    val displayName: String
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val REMEMBER_SESSION = booleanPreferencesKey("remember_session")
        val SAVED_ACCOUNTS = stringSetPreferencesKey("saved_accounts")
    }

    val languageFlow: Flow<AppLanguage> = context.bihanDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE])
    }

    val rememberSessionFlow: Flow<Boolean> = context.bihanDataStore.data.map { prefs ->
        prefs[Keys.REMEMBER_SESSION] ?: true
    }

    val rememberedAccountsFlow: Flow<List<RememberedAccount>> = context.bihanDataStore.data.map { prefs ->
        (prefs[Keys.SAVED_ACCOUNTS] ?: emptySet()).mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size >= 3) RememberedAccount(parts[0], parts[1], parts[2]) else null
        }.sortedBy { it.displayName }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.bihanDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setRememberSession(remember: Boolean) {
        context.bihanDataStore.edit { prefs ->
            prefs[Keys.REMEMBER_SESSION] = remember
        }
    }

    suspend fun recordAccount(uid: String, email: String, displayName: String) {
        val cleanName = displayName.replace("|", " ").ifBlank { "BIHAN User" }
        val cleanEmail = email.replace("|", " ").ifBlank { "Google Account" }
        context.bihanDataStore.edit { prefs ->
            val existing = (prefs[Keys.SAVED_ACCOUNTS] ?: emptySet())
                .filterNot { it.startsWith("$uid|") }
                .toMutableSet()
            existing.add("$uid|$cleanEmail|$cleanName")
            prefs[Keys.SAVED_ACCOUNTS] = existing
        }
    }
}
