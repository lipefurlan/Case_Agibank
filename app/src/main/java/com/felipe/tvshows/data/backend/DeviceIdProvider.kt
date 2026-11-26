package com.felipe.tvshows.data.backend

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.util.UUID

private val Context.deviceStore by preferencesDataStore(name = "device")

/**
 * Identidade anônima do aparelho, sem login.
 * Na primeira vez gera um UUID e salva no DataStore (o "SharedPreferences moderno",
 * assíncrono e seguro para coroutines). Nas próximas, devolve o mesmo valor.
 * Apagar o app apaga o id: é a troca consciente por não ter conta de usuário.
 */
class DeviceIdProvider(private val context: Context) {

    private val key = stringPreferencesKey("device_id")

    @Volatile private var cached: String? = null

    suspend fun get(): String {
        cached?.let { return it }
        val prefs = context.deviceStore.data.first()
        val id = prefs[key] ?: UUID.randomUUID().toString().also { newId ->
            context.deviceStore.edit { it[key] = newId }
        }
        cached = id
        return id
    }
}
