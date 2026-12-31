package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.CurrencyConfig
import com.example.domain.ExportFormat
import com.example.domain.PaymentMethod
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromStored(value: String?): ThemeMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

@Immutable
data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val currency: CurrencyConfig = CurrencyConfig.USD,
    val defaultPaymentMethod: PaymentMethod = PaymentMethod.BANK_TRANSFER,
    val dueSoonWindowDays: Int = RentLedgerRepository.DUE_SOON_WINDOW_DAYS,
    val leaseExpiryWindowDays: Int = RentLedgerRepository.LEASE_EXPIRY_WINDOW_DAYS,
    val defaultExportFormat: ExportFormat = ExportFormat.FORMATTED_SUMMARY,
    val notificationsEnabled: Boolean = false,
    val notifyOverdueRent: Boolean = true,
    val notifyExpiringLeases: Boolean = true,
    val reminderHour: Int = DEFAULT_REMINDER_HOUR,
) {
    companion object {
        val DUE_SOON_OPTIONS = listOf(3, 5, 7)
        val LEASE_EXPIRY_OPTIONS = listOf(30, 60, 90)
        val REMINDER_HOUR_OPTIONS = listOf(8, 9, 18)
        const val DEFAULT_REMINDER_HOUR = 9
    }
}

/**
 * Central place to configure hosted legal URLs before publishing to Google Play.
 * Replace the empty strings with your live HTTPS URLs (e.g. "https://yourdomain.com/privacy").
 * While empty, tapping a legal row opens an in-app summary dialog so controls remain useful.
 */
object LegalLinks {
    const val PRIVACY_POLICY_URL: String = ""
    const val TERMS_OF_SERVICE_URL: String = ""
    const val DATA_DELETION_URL: String = ""

    fun isConfiguredHttpUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }
}

private val Context.appPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rent_ledger_settings",
)

class AppPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.appPreferencesDataStore)

    val preferencesFlow: Flow<AppPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val dueSoon = prefs[KEY_DUE_SOON_DAYS] ?: RentLedgerRepository.DUE_SOON_WINDOW_DAYS
            val leaseExpiry = prefs[KEY_LEASE_EXPIRY_DAYS] ?: RentLedgerRepository.LEASE_EXPIRY_WINDOW_DAYS
            val exportFormat = ExportFormat.entries.firstOrNull {
                it.name == prefs[KEY_DEFAULT_EXPORT_FORMAT]
            } ?: ExportFormat.FORMATTED_SUMMARY
            val currency = CurrencyConfig.fromStored(
                code = prefs[KEY_CURRENCY_CODE],
                symbol = prefs[KEY_CURRENCY_SYMBOL],
                spaceAfterSymbol = prefs[KEY_CURRENCY_SPACE_AFTER],
                isCustom = prefs[KEY_CURRENCY_IS_CUSTOM] ?: false,
            )

            val reminderHour = prefs[KEY_REMINDER_HOUR] ?: AppPreferences.DEFAULT_REMINDER_HOUR

            AppPreferences(
                themeMode = ThemeMode.fromStored(prefs[KEY_THEME_MODE]),
                useDynamicColor = prefs[KEY_USE_DYNAMIC_COLOR] ?: false,
                currency = currency,
                defaultPaymentMethod = PaymentMethod.fromStored(prefs[KEY_DEFAULT_PAYMENT_METHOD].orEmpty()),
                dueSoonWindowDays = if (dueSoon in AppPreferences.DUE_SOON_OPTIONS) {
                    dueSoon
                } else {
                    RentLedgerRepository.DUE_SOON_WINDOW_DAYS
                },
                leaseExpiryWindowDays = if (leaseExpiry in AppPreferences.LEASE_EXPIRY_OPTIONS) {
                    leaseExpiry
                } else {
                    RentLedgerRepository.LEASE_EXPIRY_WINDOW_DAYS
                },
                defaultExportFormat = exportFormat,
                notificationsEnabled = prefs[KEY_NOTIFICATIONS_ENABLED] ?: false,
                notifyOverdueRent = prefs[KEY_NOTIFY_OVERDUE_RENT] ?: true,
                notifyExpiringLeases = prefs[KEY_NOTIFY_EXPIRING_LEASES] ?: true,
                reminderHour = if (reminderHour in AppPreferences.REMINDER_HOUR_OPTIONS) {
                    reminderHour
                } else {
                    AppPreferences.DEFAULT_REMINDER_HOUR
                },
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        dataStore.edit { it[KEY_USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setCurrency(currency: CurrencyConfig) {
        dataStore.edit { prefs ->
            prefs[KEY_CURRENCY_CODE] = currency.code
            prefs[KEY_CURRENCY_SYMBOL] = currency.symbol
            prefs[KEY_CURRENCY_SPACE_AFTER] = currency.spaceAfterSymbol
            prefs[KEY_CURRENCY_IS_CUSTOM] = currency.isCustom
        }
    }

    suspend fun setDefaultPaymentMethod(method: PaymentMethod) {
        dataStore.edit { it[KEY_DEFAULT_PAYMENT_METHOD] = method.name }
    }

    suspend fun setDueSoonWindowDays(days: Int) {
        val valid = if (days in AppPreferences.DUE_SOON_OPTIONS) {
            days
        } else {
            RentLedgerRepository.DUE_SOON_WINDOW_DAYS
        }
        dataStore.edit { it[KEY_DUE_SOON_DAYS] = valid }
    }

    suspend fun setLeaseExpiryWindowDays(days: Int) {
        val valid = if (days in AppPreferences.LEASE_EXPIRY_OPTIONS) {
            days
        } else {
            RentLedgerRepository.LEASE_EXPIRY_WINDOW_DAYS
        }
        dataStore.edit { it[KEY_LEASE_EXPIRY_DAYS] = valid }
    }

    suspend fun setDefaultExportFormat(format: ExportFormat) {
        dataStore.edit { it[KEY_DEFAULT_EXPORT_FORMAT] = format.name }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setNotifyOverdueRent(enabled: Boolean) {
        dataStore.edit { it[KEY_NOTIFY_OVERDUE_RENT] = enabled }
    }

    suspend fun setNotifyExpiringLeases(enabled: Boolean) {
        dataStore.edit { it[KEY_NOTIFY_EXPIRING_LEASES] = enabled }
    }

    suspend fun setReminderHour(hour: Int) {
        val valid = if (hour in AppPreferences.REMINDER_HOUR_OPTIONS) {
            hour
        } else {
            AppPreferences.DEFAULT_REMINDER_HOUR
        }
        dataStore.edit { it[KEY_REMINDER_HOUR] = valid }
    }

    suspend fun resetDefaults() {
        dataStore.edit { it.clear() }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        private val KEY_CURRENCY_CODE = stringPreferencesKey("currency_code")
        private val KEY_CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        private val KEY_CURRENCY_SPACE_AFTER = booleanPreferencesKey("currency_space_after")
        private val KEY_CURRENCY_IS_CUSTOM = booleanPreferencesKey("currency_is_custom")
        private val KEY_DEFAULT_PAYMENT_METHOD = stringPreferencesKey("default_payment_method")
        private val KEY_DUE_SOON_DAYS = intPreferencesKey("due_soon_window_days")
        private val KEY_LEASE_EXPIRY_DAYS = intPreferencesKey("lease_expiry_window_days")
        private val KEY_DEFAULT_EXPORT_FORMAT = stringPreferencesKey("default_export_format")
        private val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_NOTIFY_OVERDUE_RENT = booleanPreferencesKey("notify_overdue_rent")
        private val KEY_NOTIFY_EXPIRING_LEASES = booleanPreferencesKey("notify_expiring_leases")
        private val KEY_REMINDER_HOUR = intPreferencesKey("reminder_hour")
    }
}
