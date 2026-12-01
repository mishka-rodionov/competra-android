package com.competra.healthconnect

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.competra.domain.models.diary.DeviceSyncError
import com.competra.domain.models.diary.HealthConnectState
import com.competra.domain.repository.diary.HealthConnectStateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.healthConnectDataStore by preferencesDataStore(name = "health_connect_prefs")

/** Состояние Health Connect этого телефона в DataStore `health_connect_prefs` (`watch-sync.md`, раздел 5.3). */
class HealthConnectStateRepositoryImpl(private val context: Context) : HealthConnectStateRepository {

    private val connected = booleanPreferencesKey("connected")
    private val connectedAt = longPreferencesKey("connected_at")
    private val lastSyncAt = longPreferencesKey("last_sync_at")
    private val lastError = stringPreferencesKey("last_error")
    private val skipped = intPreferencesKey("skipped_count")
    private val token = stringPreferencesKey("changes_token")
    private val consentAt = longPreferencesKey("consent_at")
    private val consentSynced = booleanPreferencesKey("consent_synced")
    private val historyLoadedAt = longPreferencesKey("history_loaded_at")
    private val newWorkouts = stringSetPreferencesKey("new_workout_ids")
    private val routePending = stringSetPreferencesKey("route_consent_pending")
    private val hintDismissed = booleanPreferencesKey("hint_dismissed")

    private val store get() = context.healthConnectDataStore

    override fun observe(): Flow<HealthConnectState> = store.data.map { it.toState() }

    override suspend fun get(): HealthConnectState = store.data.first().toState()

    override suspend fun update(transform: (HealthConnectState) -> HealthConnectState) {
        store.edit { prefs ->
            val next = transform(prefs.toState())
            prefs[connected] = next.isConnected
            prefs.setOrRemove(connectedAt, next.connectedAt)
            prefs.setOrRemove(lastSyncAt, next.lastSyncAt)
            prefs.setOrRemove(lastError, next.lastError?.name)
            prefs[skipped] = next.skippedCount
            prefs.setOrRemove(token, next.changesToken)
            prefs.setOrRemove(consentAt, next.consentAt)
            prefs[consentSynced] = next.isConsentSynced
            prefs.setOrRemove(historyLoadedAt, next.historyLoadedAt)
        }
    }

    override suspend fun newWorkoutIds(): Set<Long> = store.data.first()[newWorkouts].orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    override suspend fun addNewWorkoutIds(ids: Collection<Long>) {
        store.edit { it[newWorkouts] = it[newWorkouts].orEmpty() + ids.map(Long::toString) }
    }

    override suspend fun clearNewWorkoutIds() {
        store.edit { it.remove(newWorkouts) }
    }

    override fun observeRouteConsentPending(): Flow<Set<String>> = store.data.map { it[routePending].orEmpty() }

    override suspend fun addRouteConsentPending(externalIds: Collection<String>) {
        store.edit { it[routePending] = it[routePending].orEmpty() + externalIds }
    }

    override suspend fun removeRouteConsentPending(externalId: String) {
        store.edit { it[routePending] = it[routePending].orEmpty() - externalId }
    }

    override fun observeHintDismissed(): Flow<Boolean> = store.data.map { it[hintDismissed] == true }

    override suspend fun dismissHint() {
        store.edit { it[hintDismissed] = true }
    }

    private fun Preferences.toState() = HealthConnectState(
        isConnected = this[connected] == true,
        connectedAt = this[connectedAt],
        lastSyncAt = this[lastSyncAt],
        lastError = this[lastError]?.let { name -> DeviceSyncError.entries.firstOrNull { it.name == name } },
        skippedCount = this[skipped] ?: 0,
        changesToken = this[token],
        consentAt = this[consentAt],
        isConsentSynced = this[consentSynced] == true,
        historyLoadedAt = this[historyLoadedAt]
    )

    private fun <T> androidx.datastore.preferences.core.MutablePreferences.setOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }
}
