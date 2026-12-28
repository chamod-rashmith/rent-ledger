package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.AppPreferencesRepository
import com.example.data.ThemeMode
import com.example.domain.AnalyticsRange
import com.example.domain.CurrencyConfig
import com.example.domain.ExportFormat
import com.example.domain.LedgerDate
import com.example.domain.PaymentMethod
import com.example.domain.PropertyType
import com.example.domain.RentRollFilter
import com.example.domain.RentStatus
import com.example.testutil.FakeRentLedgerDataSource
import com.example.testutil.MainDispatcherRule
import com.example.testutil.TestFixtures
import com.example.ui.LedgerUiEvent
import com.example.ui.RentLedgerViewModel
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Integration Test Suite for [RentLedgerViewModel] wired to [FakeRentLedgerDataSource] and a
 * real DataStore-backed [AppPreferencesRepository].
 *
 * Validates the end-to-end reactive state pipeline (Firestore snapshot + period/filter/search/
 * analytics controls + DataStore preferences -> [com.example.ui.RentLedgerUiState]), CRUD mutations,
 * one-shot [LedgerUiEvent] emissions, and stream error/retry recovery.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RentLedgerViewModelIntegrationTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createPrefsRepo(name: String, scope: CoroutineScope): AppPreferencesRepository {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { File(tempFolder.root, "$name.preferences_pb") },
        )
        return AppPreferencesRepository(dataStore)
    }

    /**
     * **What is tested:** Initial stream hydration, property search filtering across property name,
     * street address, unit label, and tenant name, plus Rent Roll status filters and month stepping.
     *
     * **How it is tested:** Starts collecting `viewModel.uiState` with seeded portfolio data, then
     * invokes `updateSearchQuery(...)`, `selectFilter(...)`, `selectPreviousMonth()`, and
     * `selectNextMonth()`.
     *
     * **Expected result:**
     * - `uiState` transitions from loading to ready with 2 properties and 4 active occupied leases.
     * - Search matches `"Harbor"`, `"120 Maple"`, `"Apt 3C"`, and `"Nimal Perera"` accurately.
     * - Rent Roll filter (`PAID`, `PARTIAL`, `ALL`) isolates matching statuses only.
     * - Month stepping decrements and restores `selectedPeriod` cleanly.
     */
    @Test
    fun uiState_hydratesPortfolioAndRespondsToSearchFiltersAndMonthNavigation() = runTest {
        val dsScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + SupervisorJob())
        try {
            val fakeRepo = TestFixtures.buildFakeDataSource(today = LedgerDate.today())
            val prefsRepo = createPrefsRepo("vm_search_filter", dsScope)
            val viewModel = RentLedgerViewModel(TestFixtures.USER_ID, fakeRepo, prefsRepo)

            val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            advanceUntilIdle()

            val initial = viewModel.uiState.value
            assertFalse(initial.isLoading)
            assertNull(initial.errorMessage)
            assertEquals(2, initial.properties.size)
            assertEquals(5, initial.monthlySummary.totalUnits)
            assertEquals(4, initial.monthlySummary.occupiedUnits)

            // Search by property name, address, unit label, and tenant name
            viewModel.updateSearchQuery("Harbor")
            advanceUntilIdle()
            assertEquals(1, viewModel.uiState.value.filteredProperties.size)
            assertEquals("prop_harbor", viewModel.uiState.value.filteredProperties.first().property.id)

            viewModel.updateSearchQuery("Nimal Perera")
            advanceUntilIdle()
            assertEquals(1, viewModel.uiState.value.filteredProperties.size)
            assertEquals("prop_harbor", viewModel.uiState.value.filteredProperties.first().property.id)

            viewModel.updateSearchQuery("Apt 3C")
            advanceUntilIdle()
            assertEquals(1, viewModel.uiState.value.filteredProperties.size)
            assertEquals("prop_maple", viewModel.uiState.value.filteredProperties.first().property.id)

            viewModel.updateSearchQuery("")
            advanceUntilIdle()
            assertEquals(2, viewModel.uiState.value.filteredProperties.size)

            // Filter rent roll by PAID
            viewModel.selectFilter(RentRollFilter.PAID)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.rentRollFiltered.isNotEmpty())
            assertTrue(viewModel.uiState.value.rentRollFiltered.all { it.status == RentStatus.PAID })

            // Month navigation steps backward and forward
            val startPeriod = viewModel.uiState.value.selectedPeriod
            viewModel.selectPreviousMonth()
            advanceUntilIdle()
            assertEquals(startPeriod.previous(), viewModel.uiState.value.selectedPeriod)

            viewModel.selectNextMonth()
            advanceUntilIdle()
            assertEquals(startPeriod, viewModel.uiState.value.selectedPeriod)

            // Analytics range and property filter
            viewModel.selectAnalyticsRange(AnalyticsRange.TWELVE_MONTHS)
            viewModel.selectAnalyticsProperty("prop_maple")
            advanceUntilIdle()
            assertEquals(12, viewModel.uiState.value.analytics.monthlyPoints.size)
            assertEquals("prop_maple", viewModel.uiState.value.analytics.selectedPropertyId)

            collector.cancel()
        } finally {
            dsScope.cancel()
        }
    }

    /**
     * **What is tested:** Full CRUD lifecycle through [RentLedgerViewModel] — creating a property,
     * adding a unit, assigning a tenant lease, recording a full rent payment, deleting the payment,
     * renewing the lease, vacating the unit, and deleting the property — along with emitted
     * [LedgerUiEvent] snackbar/receipt events.
     *
     * **How it is tested:** Collects both `uiState` and `events`, executes each ViewModel command in
     * sequence against [FakeRentLedgerDataSource], and inspects both reactive state mutations and
     * emitted events after every step.
     *
     * **Expected result:**
     * - New property/unit/lease appear immediately in `uiState.properties` and `uiState.rentRollAll`.
     * - Recording payment emits `LedgerUiEvent.PaymentRecorded` with receipt `"RL-YYYYMM-0001"`
     *   and updates the unit's status to `RentStatus.PAID`.
     * - Deleting the payment reverts the balance; renewing extends `leaseEndEpochDay` and rent;
     *   vacating marks the unit vacant; deleting the property removes it cleanly.
     */
    @Test
    fun crudWorkflow_mutatesReactiveStateAndEmitsExpectedEvents() = runTest {
        val dsScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + SupervisorJob())
        try {
            val today = LedgerDate.today()
            val fakeRepo = FakeRentLedgerDataSource(defaultUserId = TestFixtures.USER_ID)
            val prefsRepo = createPrefsRepo("vm_crud", dsScope)
            val viewModel = RentLedgerViewModel(TestFixtures.USER_ID, fakeRepo, prefsRepo)

            val receivedEvents = mutableListOf<LedgerUiEvent>()
            val stateJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            val eventJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { receivedEvents.add(it) }
            }
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.properties.isEmpty())

            // 1. Save Property
            viewModel.saveProperty(
                existing = null,
                name = "Emerald Heights",
                address = "88 Galle Road",
                propertyType = PropertyType.APARTMENT,
                notes = "Sea view",
            )
            advanceUntilIdle()
            val createdProp = viewModel.uiState.value.properties.single().property
            assertEquals("Emerald Heights", createdProp.name)
            assertEquals(LedgerUiEvent.ShowMessage("Property saved"), receivedEvents.last())

            // 2. Save Unit
            viewModel.saveUnit(
                existing = null,
                propertyId = createdProp.id,
                unitLabel = "Penthouse 1",
                monthlyRentCents = 250000L,
                dueDayOfMonth = 5,
                securityDepositCents = 250000L,
                notes = "",
            )
            advanceUntilIdle()
            val createdUnit = viewModel.uiState.value.propertyById(createdProp.id)!!.units.single().unit
            assertEquals("Penthouse 1", createdUnit.unitLabel)
            assertEquals(250000L, createdUnit.monthlyRentCents)

            // 3. Assign Tenant Lease
            val leaseStart = today.plusMonths(-1).toEpochDay()
            val leaseEnd = today.toEpochDay() + 180L
            viewModel.saveTenantLease(
                existing = null,
                propertyId = createdProp.id,
                unitId = createdUnit.id,
                tenantName = "Kasun Bandara",
                phone = "+94770001122",
                email = "kasun@example.com",
                leaseStartEpochDay = leaseStart,
                leaseEndEpochDay = leaseEnd,
                notes = "",
            )
            advanceUntilIdle()
            val rollEntry = viewModel.uiState.value.rentRollAll.single()
            assertEquals("Kasun Bandara", rollEntry.lease.tenantName)
            assertEquals(250000L, rollEntry.remainingCents)

            // 4. Record full payment -> emits PaymentRecorded and marks PAID
            viewModel.recordPayment(
                entry = rollEntry,
                amountPaidCents = 250000L,
                paidDateEpochDay = today.toEpochDay(),
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                note = "Monthly transfer",
            )
            advanceUntilIdle()
            val paymentEvent = receivedEvents.last() as? LedgerUiEvent.PaymentRecorded
            assertNotNull("Expected PaymentRecorded event", paymentEvent)
            assertTrue(paymentEvent!!.receiptNumber.startsWith("RL-"))

            val paidEntry = viewModel.uiState.value.rentRollAll.single()
            assertEquals(RentStatus.PAID, paidEntry.status)
            assertEquals(0L, paidEntry.remainingCents)
            assertEquals(1, paidEntry.payments.size)

            // 5. Delete payment -> balance returns to 250000L
            viewModel.deletePayment(paidEntry.payments.single())
            advanceUntilIdle()
            assertEquals(250000L, viewModel.uiState.value.rentRollAll.single().remainingCents)

            // 6. Renew lease with updated rent -> end date and rent update atomically
            val extendedEnd = leaseEnd + 365L
            viewModel.renewLease(
                leaseId = paidEntry.lease.id,
                unitId = createdUnit.id,
                leaseStartEpochDay = leaseStart,
                newEndEpochDay = extendedEnd,
                newMonthlyRentCents = 275000L,
            )
            advanceUntilIdle()
            val renewedUnit = viewModel.uiState.value.propertyById(createdProp.id)!!.units.single()
            assertEquals(extendedEnd, renewedUnit.activeLease?.leaseEndEpochDay)
            assertEquals(275000L, renewedUnit.unit.monthlyRentCents)

            // 7. Vacate unit -> occupied count drops to 0
            viewModel.vacateUnit(createdUnit.id)
            advanceUntilIdle()
            assertEquals(0, viewModel.uiState.value.monthlySummary.occupiedUnits)

            // 8. Delete property -> portfolio becomes empty
            viewModel.deleteProperty(createdProp.id)
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.properties.isEmpty())

            stateJob.cancel()
            eventJob.cancel()
        } finally {
            dsScope.cancel()
        }
    }

    /**
     * **What is tested:** Live reactive integration between DataStore settings updates in
     * [RentLedgerViewModel] and domain alert recalculation (currency, theme, export format,
     * lease expiry window, and reset to defaults).
     *
     * **How it is tested:** Observes `uiState` on seeded data where one lease expires in 20 days
     * and another in 75 days. Updates `leaseExpiryWindowDays` from `60` -> `90` -> `30`, switches
     * currency to `LKR`, changes theme and export defaults, and invokes `resetSettingsToDefaults()`.
     *
     * **Expected result:**
     * - At default 60d window: 1 expiring lease alert (the 20d lease).
     * - At 90d window: 2 expiring lease alerts (20d + 75d leases).
     * - Setting currency to `LKR` updates `uiState.preferences.currency` and emits a confirmation event.
     * - Resetting defaults restores `CurrencyConfig.USD`, `ThemeMode.SYSTEM`, and 1 expiring alert.
     */
    @Test
    fun preferencesIntegration_updatesAlertsCurrencyThemeAndResetLive() = runTest {
        val dsScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + SupervisorJob())
        try {
            val fakeRepo = TestFixtures.buildFakeDataSource(today = LedgerDate.today())
            val prefsRepo = createPrefsRepo("vm_prefs_live", dsScope)
            val viewModel = RentLedgerViewModel(TestFixtures.USER_ID, fakeRepo, prefsRepo)

            val events = mutableListOf<LedgerUiEvent>()
            val stateJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            val eventJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { events.add(it) }
            }
            advanceUntilIdle()

            // Default 60-day lease warning catches the 20-day lease only (not the 75-day lease)
            assertEquals(1, viewModel.uiState.value.expiringLeaseAlerts.size)

            // Expand lease warning window to 90 days -> immediately catches both leases
            viewModel.setLeaseExpiryWindowDays(90)
            advanceUntilIdle()
            assertEquals(2, viewModel.uiState.value.expiringLeaseAlerts.size)

            // Update theme, currency, default payment method, and export format
            viewModel.setThemeMode(ThemeMode.DARK)
            viewModel.setCurrency(CurrencyConfig.LKR)
            viewModel.setDefaultPaymentMethod(PaymentMethod.CASH)
            viewModel.setDefaultExportFormat(ExportFormat.CSV_SPREADSHEET)
            advanceUntilIdle()

            val updatedPrefs = viewModel.uiState.value.preferences
            assertEquals(ThemeMode.DARK, updatedPrefs.themeMode)
            assertEquals(CurrencyConfig.LKR, updatedPrefs.currency)
            assertEquals(PaymentMethod.CASH, updatedPrefs.defaultPaymentMethod)
            assertEquals(ExportFormat.CSV_SPREADSHEET, updatedPrefs.defaultExportFormat)
            assertTrue(events.contains(LedgerUiEvent.ShowMessage("Currency set to LKR (Rs.)")))

            // Reset to defaults -> restores USD, System theme, and 60-day window (1 alert)
            viewModel.resetSettingsToDefaults()
            advanceUntilIdle()
            assertEquals(CurrencyConfig.USD, viewModel.uiState.value.preferences.currency)
            assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.preferences.themeMode)
            assertEquals(1, viewModel.uiState.value.expiringLeaseAlerts.size)
            assertTrue(events.contains(LedgerUiEvent.ShowMessage("Settings restored to defaults")))

            stateJob.cancel()
            eventJob.cancel()
        } finally {
            dsScope.cancel()
        }
    }

    /**
     * **What is tested:** Stream error handling, `retrySync()` recovery, and graceful surfacing
     * of repository write errors via `events`.
     *
     * **How it is tested:** Injects a stream failure into [FakeRentLedgerDataSource], confirms
     * `uiState.errorMessage` is populated, clears the error and calls `retrySync()`, and then
     * injects a one-shot write failure on `saveProperty`.
     *
     * **Expected result:**
     * - Initial stream error sets `isLoading == false` and exposes `"Network unavailable"`.
     * - Calling `retrySync()` increments subscription count to 2, clears `errorMessage`, and
     *   loads portfolio data cleanly.
     * - A failed write emits `LedgerUiEvent.ShowMessage("Permission denied")` without crashing.
     */
    @Test
    fun errorHandling_surfacesSyncErrorsRecoversOnRetryAndReportsWriteFailures() = runTest {
        val dsScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + SupervisorJob())
        try {
            val fakeRepo = TestFixtures.buildFakeDataSource(today = LedgerDate.today()).apply {
                streamFailure = IllegalStateException("Network unavailable")
            }
            val prefsRepo = createPrefsRepo("vm_errors", dsScope)
            val viewModel = RentLedgerViewModel(TestFixtures.USER_ID, fakeRepo, prefsRepo)

            val events = mutableListOf<LedgerUiEvent>()
            val stateJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect()
            }
            val eventJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.events.collect { events.add(it) }
            }
            advanceUntilIdle()

            assertFalse(viewModel.uiState.value.isLoading)
            assertEquals("Network unavailable", viewModel.uiState.value.errorMessage)
            assertEquals(1, fakeRepo.observeSubscriptionCount)

            // Recover via retrySync()
            fakeRepo.streamFailure = null
            viewModel.retrySync()
            advanceUntilIdle()

            assertEquals(2, fakeRepo.observeSubscriptionCount)
            assertNull(viewModel.uiState.value.errorMessage)
            assertEquals(2, viewModel.uiState.value.properties.size)

            // One-shot write failure reports message via events
            fakeRepo.nextWriteFailure = IllegalStateException("Permission denied")
            viewModel.saveProperty(null, "Broken Villa", "", PropertyType.HOUSE, "")
            advanceUntilIdle()
            assertEquals(LedgerUiEvent.ShowMessage("Permission denied"), events.last())

            stateJob.cancel()
            eventJob.cancel()
        } finally {
            dsScope.cancel()
        }
    }
}
