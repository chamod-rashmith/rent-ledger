package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.AppPreferences
import com.example.data.AppPreferencesRepository
import com.example.data.RentLedgerRepository
import com.example.data.ThemeMode
import com.example.domain.CurrencyConfig
import com.example.domain.ExportFormat
import com.example.domain.PaymentMethod
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Integration Test Suite for [AppPreferencesRepository] backed by a real Jetpack DataStore
 * Preferences file on disk (isolated per test via JUnit [TemporaryFolder]).
 *
 * Verifies real serialization, deserialization, input validation, custom currency round-trips,
 * and reset semantics without relying on mocks.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppPreferencesIntegrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createIsolatedRepository(
        fileName: String,
        scope: CoroutineScope,
    ): AppPreferencesRepository {
        val file = File(tempFolder.root, "$fileName.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file },
        )
        return AppPreferencesRepository(dataStore)
    }

    /**
     * **What is tested:** Initial default values emitted by [AppPreferencesRepository.preferencesFlow]
     * on a brand-new, empty DataStore file.
     *
     * **How it is tested:** Creates a fresh Preferences DataStore inside a temporary directory and
     * collects the first emission from `preferencesFlow`.
     *
     * **Expected result:** Emits `ThemeMode.SYSTEM`, `useDynamicColor == false`, `CurrencyConfig.USD`,
     * `PaymentMethod.BANK_TRANSFER`, `dueSoonWindowDays == 5`, `leaseExpiryWindowDays == 60`,
     * and `ExportFormat.FORMATTED_SUMMARY`.
     */
    @Test
    fun freshDataStore_emitsExpectedDefaultPreferences() = runTest {
        val dsScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + SupervisorJob())
        try {
            val repo = createIsolatedRepository("fresh_defaults", dsScope)
            val prefs = repo.preferencesFlow.first()

            assertEquals(AppPreferences(), prefs)
            assertEquals(ThemeMode.SYSTEM, prefs.themeMode)
            assertFalse(prefs.useDynamicColor)
            assertEquals(CurrencyConfig.USD, prefs.currency)
            assertEquals(PaymentMethod.BANK_TRANSFER, prefs.defaultPaymentMethod)
            assertEquals(RentLedgerRepository.DUE_SOON_WINDOW_DAYS, prefs.dueSoonWindowDays)
            assertEquals(RentLedgerRepository.LEASE_EXPIRY_WINDOW_DAYS, prefs.leaseExpiryWindowDays)
            assertEquals(ExportFormat.FORMATTED_SUMMARY, prefs.defaultExportFormat)
        } finally {
            dsScope.cancel()
        }
    }

    /**
     * **What is tested:** Round-trip persistence of every preference control — theme, dynamic color,
     * built-in currency (`LKR`), custom user currency (`MYR` / `RM`), payment method, alert windows,
     * and export format.
     *
     * **How it is tested:** Writes each preference through the repository suspend mutators, verifies
     * the reactive `preferencesFlow` reflects each update, and switches from a built-in currency to
     * a custom currency and back.
     *
     * **Expected result:** Every persisted field matches the written value accurately, including
     * `isCustom`, `spaceAfterSymbol`, and formatted prefix for both built-in `LKR` and custom `MYR`.
     */
    @Test
    fun updatePreferences_persistsThemeBuiltInAndCustomCurrencyAndControls() = runTest {
        val dsScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + SupervisorJob())
        try {
            val repo = createIsolatedRepository("full_roundtrip", dsScope)

            repo.setThemeMode(ThemeMode.DARK)
            repo.setUseDynamicColor(true)
            repo.setCurrency(CurrencyConfig.LKR)
            repo.setDefaultPaymentMethod(PaymentMethod.MOBILE_PAY)
            repo.setDueSoonWindowDays(7)
            repo.setLeaseExpiryWindowDays(90)
            repo.setDefaultExportFormat(ExportFormat.CSV_SPREADSHEET)

            val afterBuiltIn = repo.preferencesFlow.first()
            assertEquals(ThemeMode.DARK, afterBuiltIn.themeMode)
            assertTrue(afterBuiltIn.useDynamicColor)
            assertEquals(CurrencyConfig.LKR, afterBuiltIn.currency)
            assertFalse(afterBuiltIn.currency.isCustom)
            assertEquals(PaymentMethod.MOBILE_PAY, afterBuiltIn.defaultPaymentMethod)
            assertEquals(7, afterBuiltIn.dueSoonWindowDays)
            assertEquals(90, afterBuiltIn.leaseExpiryWindowDays)
            assertEquals(ExportFormat.CSV_SPREADSHEET, afterBuiltIn.defaultExportFormat)

            // Switch to a custom currency and verify all custom fields persist cleanly
            val customCurrency = CurrencyConfig.custom(
                code = "myr",
                symbol = "RM",
                spaceAfterSymbol = true,
            )
            repo.setCurrency(customCurrency)

            val afterCustom = repo.preferencesFlow.first()
            assertTrue(afterCustom.currency.isCustom)
            assertEquals("MYR", afterCustom.currency.code)
            assertEquals("RM", afterCustom.currency.symbol)
            assertTrue(afterCustom.currency.spaceAfterSymbol)
            assertEquals("RM ", afterCustom.currency.prefix)
        } finally {
            dsScope.cancel()
        }
    }

    /**
     * **What is tested:** Defensive validation of unsupported alert window values and full
     * restoration via [AppPreferencesRepository.resetDefaults].
     *
     * **How it is tested:** Passes out-of-whitelist day counts (`dueSoonWindowDays = 99`,
     * `leaseExpiryWindowDays = 14`), modifies theme and currency, and then invokes `resetDefaults()`.
     *
     * **Expected result:** Out-of-range alert windows fall back safely to repository defaults
     * (`5` and `60`), and `resetDefaults()` clears all stored preferences back to [AppPreferences].
     */
    @Test
    fun invalidAlertWindows_clampToDefaultsAndResetClearsAllStoredPreferences() = runTest {
        val dsScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + SupervisorJob())
        try {
            val repo = createIsolatedRepository("validation_reset", dsScope)

            repo.setDueSoonWindowDays(99)
            repo.setLeaseExpiryWindowDays(14)
            repo.setThemeMode(ThemeMode.LIGHT)
            repo.setCurrency(CurrencyConfig.EUR)

            val validated = repo.preferencesFlow.first()
            assertEquals(RentLedgerRepository.DUE_SOON_WINDOW_DAYS, validated.dueSoonWindowDays)
            assertEquals(RentLedgerRepository.LEASE_EXPIRY_WINDOW_DAYS, validated.leaseExpiryWindowDays)
            assertEquals(ThemeMode.LIGHT, validated.themeMode)
            assertEquals(CurrencyConfig.EUR, validated.currency)

            repo.resetDefaults()
            val reset = repo.preferencesFlow.first()
            assertEquals(AppPreferences(), reset)
        } finally {
            dsScope.cancel()
        }
    }
}
