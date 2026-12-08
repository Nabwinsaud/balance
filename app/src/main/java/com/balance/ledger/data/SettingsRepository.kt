package com.balance.ledger.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

enum class ThemeMode { SYSTEM, DARK, LIGHT }

/** Which of the phone's default sounds a reminder rings with. */
enum class ReminderSound(val label: String) { ALARM("Alarm"), RINGTONE("Ringtone"), NOTIFICATION("Notification") }

class SettingsRepository(private val context: Context) {
    private val currencyKey = stringPreferencesKey("default_currency")
    private val themeKey = stringPreferencesKey("theme_mode")
    private val myNameKey = stringPreferencesKey("my_name")
    private val soundKey = stringPreferencesKey("reminder_sound")
    private val appLockKey = androidx.datastore.preferences.core.booleanPreferencesKey("app_lock")
    private val smsScanKey = androidx.datastore.preferences.core.longPreferencesKey("sms_scanned_until")

    private val prefs = context.dataStore.data.catch { emit(emptyPreferences()) }

    val defaultCurrency: Flow<String> =
        prefs.map { it[currencyKey] ?: DEFAULT_CURRENCY }.distinctUntilChanged()

    val themeMode: Flow<ThemeMode> = prefs.map { p ->
        runCatching { ThemeMode.valueOf(p[themeKey] ?: ThemeMode.SYSTEM.name) }.getOrDefault(ThemeMode.SYSTEM)
    }.distinctUntilChanged()

    suspend fun setDefaultCurrency(code: String) {
        context.dataStore.edit { it[currencyKey] = code }
    }

    /** Your name as it appears on the other person's phone when they scan your QR. */
    val myName: Flow<String> = prefs.map { it[myNameKey].orEmpty() }.distinctUntilChanged()

    suspend fun setMyName(name: String) {
        context.dataStore.edit { it[myNameKey] = name.trim() }
    }

    val reminderSound: Flow<ReminderSound> = prefs.map { p ->
        runCatching { ReminderSound.valueOf(p[soundKey] ?: ReminderSound.ALARM.name) }.getOrDefault(ReminderSound.ALARM)
    }.distinctUntilChanged()

    suspend fun setReminderSound(sound: ReminderSound) {
        context.dataStore.edit { it[soundKey] = sound.name }
    }

    /** Date of the newest SMS already scanned for Expenses. */
    val smsScannedUntil: Flow<Long> = prefs.map { it[smsScanKey] ?: 0L }

    suspend fun setSmsScannedUntil(date: Long) {
        context.dataStore.edit { it[smsScanKey] = date }
    }

    /** Ask for fingerprint / face / phone PIN when the app opens. */
    val appLock: Flow<Boolean> = prefs.map { it[appLockKey] ?: false }.distinctUntilChanged()

    suspend fun setAppLock(on: Boolean) {
        context.dataStore.edit { it[appLockKey] = on }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    companion object {
        const val DEFAULT_CURRENCY = "NPR"
    }
}
