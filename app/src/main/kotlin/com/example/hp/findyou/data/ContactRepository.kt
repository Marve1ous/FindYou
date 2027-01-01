package com.example.hp.findyou.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface ContactRepository {
    /** Null indicates an empty store. IO failures propagate to allow an explicit retry. */
    val phone: Flow<String?>
    suspend fun save(input: String)
    suspend fun delete()
}

private val Context.contactStore by preferencesDataStore(name = "family_contact")
private val phoneKey = stringPreferencesKey("phone")

class DataStoreContactRepository internal constructor(
    private val store: DataStore<Preferences>,
) : ContactRepository {
    constructor(context: Context) : this(context.applicationContext.contactStore)

    override val phone: Flow<String?> = store.data.map { preferences ->
        val value = preferences.asMap()[phoneKey] ?: return@map null
        if (value !is String || normalizePhone(value) != value) {
            throw IOException("Invalid stored contact")
        }
        value
    }

    override suspend fun save(input: String) {
        val normalized = requireNotNull(normalizePhone(input)) { "Invalid phone number" }
        store.edit { it[phoneKey] = normalized }
    }

    override suspend fun delete() {
        store.edit { it.remove(phoneKey) }
    }
}
