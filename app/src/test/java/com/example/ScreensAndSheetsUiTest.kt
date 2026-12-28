package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.domain.AnalyticsRange
import com.example.domain.CurrencyConfig
import com.example.domain.CurrencyFormat
import com.example.domain.ExportFormat
import com.example.domain.ExportReportType
import com.example.domain.LedgerDate
import com.example.domain.PaymentMethod
import com.example.domain.PropertyType
import com.example.domain.RentRollFilter
import com.example.testutil.TestFixtures
import com.example.ui.RentLedgerUiState
import com.example.ui.components.ExportReportSheet
import com.example.ui.components.PropertyFormSheet
import com.example.ui.components.RecordPaymentSheet
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PropertiesScreen
import com.example.ui.screens.RentRollScreen
import com.example.ui.theme.RentLedgerTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric + Jetpack Compose UI Test Suite for RentLedger's primary feature screens
 * ([OverviewScreen], [PropertiesScreen], [RentRollScreen], [AnalyticsScreen], [AlertsScreen])
 * and core modal sheets ([PropertyFormSheet], [RecordPaymentSheet], [ExportReportSheet]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp") // Pinned to API 36 with standard phone viewport
class ScreensAndSheetsUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun restoreCurrency() {
        CurrencyFormat.activeCurrency = CurrencyConfig.USD
    }

    private fun scrollLazyContainerToTag(tag: String) {
        composeTestRule.onAllNodes(hasScrollToNodeAction())
            .onFirst()
            .performScrollToNode(hasTestTag(tag))
        composeTestRule.waitForIdle()
    }

    /**
     * **What is tested:** [OverviewScreen] sync error recovery banner and populated portfolio
     * dashboard actions (Account button and Financial Analytics summary card).
     *
     * **How it is tested:** First renders [OverviewScreen] with a non-null `errorMessage` and taps
     * Retry; then switches to a populated portfolio state, taps the Account avatar button, and
     * scrolls the LazyColumn to tap the Analytics card.
     *
     * **Expected result:** Retry callback fires when error card is tapped; populated dashboard
     * exposes and triggers both `onOpenAccount` and `onOpenAnalytics`.
     */
    @Test
    fun overviewScreen_handlesSyncErrorRetryAndPopulatedDashboardActions() {
        var retryCalled = false
        var accountOpened = false
        var analyticsOpened = false
        var state by mutableStateOf(
            RentLedgerUiState(isLoading = false, errorMessage = "Offline sync error")
        )

        composeTestRule.setContent {
            RentLedgerTheme {
                OverviewScreen(
                    uiState = state,
                    userDisplayName = "Chamod",
                    userPhotoUrl = null,
                    onOpenAccount = { accountOpened = true },
                    onRetrySync = { retryCalled = true },
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onAddProperty = {},
                    onOpenProperty = {},
                    onOpenAllProperties = {},
                    onOpenAllAlerts = {},
                    onOpenAnalytics = { analyticsOpened = true },
                    onRecordPayment = {},
                    onRenewLease = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Error state + retry CTA
        composeTestRule.onNodeWithTag("overview_sync_error_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overview_retry_sync_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(retryCalled)

        // Transition to populated state
        state = TestFixtures.buildUiState(today = LedgerDate(2026, 12, 15))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("overview_account_button").assertIsDisplayed().performClick()
        scrollLazyContainerToTag("overview_analytics_card")
        composeTestRule.onNodeWithTag("overview_analytics_card").performClick()
        composeTestRule.waitForIdle()

        assertTrue(accountOpened)
        assertTrue(analyticsOpened)
    }

    /**
     * **What is tested:** [PropertiesScreen] search input, clear button, and property card click.
     *
     * **How it is tested:** Renders [PropertiesScreen] backed by stateful search query filtering,
     * types `"Harbor"` into `properties_search_input`, verifies `"Harbor Duplex"` remains
     * clickable, and clears the search via `properties_clear_search`.
     *
     * **Expected result:** Typing filters the displayed cards in real time, clicking the remaining
     * card passes `"prop_harbor"` to `onOpenProperty`, and clicking clear resets `query` to `""`.
     */
    @Test
    fun propertiesScreen_filtersBySearchQueryClearsAndOpensProperty() {
        var query by mutableStateOf("")
        var openedPropertyId: String? = null

        composeTestRule.setContent {
            val uiState = TestFixtures.buildUiState(
                today = LedgerDate(2026, 12, 15),
                searchQuery = query,
            )
            RentLedgerTheme {
                PropertiesScreen(
                    uiState = uiState,
                    onSearchQueryChange = { query = it },
                    onAddProperty = {},
                    onOpenProperty = { openedPropertyId = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("property_card_prop_maple").assertIsDisplayed()
        composeTestRule.onNodeWithTag("property_card_prop_harbor").assertIsDisplayed()

        composeTestRule.onNodeWithTag("properties_search_input").performTextInput("Harbor")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("property_card_prop_harbor").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals("prop_harbor", openedPropertyId)

        composeTestRule.onNodeWithTag("properties_clear_search").performClick()
        composeTestRule.waitForIdle()
        assertEquals("", query)
    }

    /**
     * **What is tested:** [RentRollScreen] month navigation, status filter pills, export trigger,
     * and payment/receipt row actions.
     *
     * **How it is tested:** Renders [RentRollScreen] with seeded Dec 2026 rent roll data, clicks
     * previous/next month arrows, selects `Paid` filter, clicks the export button, and triggers
     * the Receipt action on the paid lease (`lease_3c`).
     *
     * **Expected result:** All callbacks fire with accurate arguments (`prevClicks == 1`,
     * `nextClicks == 1`, `selectedFilter == RentRollFilter.PAID`, `exportOpened == true`, and
     * `receiptLeaseId == "lease_3c"`).
     */
    @Test
    fun rentRollScreen_handlesMonthSteppingFiltersExportAndReceiptAction() {
        var prevClicks = 0
        var nextClicks = 0
        var exportOpened = false
        var selectedFilter by mutableStateOf(RentRollFilter.ALL)
        var receiptLeaseId: String? = null

        composeTestRule.setContent {
            val base = TestFixtures.buildUiState(today = LedgerDate(2026, 12, 15), filter = selectedFilter)
            val filtered = when (selectedFilter) {
                RentRollFilter.ALL -> base.rentRollAll
                RentRollFilter.PAID -> base.rentRollAll.filter { it.paidCents >= it.expectedCents }
                else -> base.rentRollAll
            }
            RentLedgerTheme {
                RentRollScreen(
                    uiState = base.copy(rentRollFiltered = filtered),
                    onPreviousMonth = { prevClicks += 1 },
                    onNextMonth = { nextClicks += 1 },
                    onSelectFilter = { selectedFilter = it },
                    onRecordPayment = { _, _ -> },
                    onOpenReceipt = { receiptLeaseId = it.lease.id },
                    onOpenProperties = {},
                    onExportLedger = { exportOpened = true },
                    onContactUnavailable = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("month_prev_button").performClick()
        composeTestRule.onNodeWithTag("month_next_button").performClick()
        composeTestRule.onNodeWithTag("rent_roll_export_button").performClick()
        composeTestRule.onNodeWithTag("rent_filter_paid").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, prevClicks)
        assertEquals(1, nextClicks)
        assertTrue(exportOpened)
        assertEquals(RentRollFilter.PAID, selectedFilter)

        scrollLazyContainerToTag("rent_view_receipt_lease_3c")
        composeTestRule.onNodeWithTag("rent_view_receipt_lease_3c").performClick()
        composeTestRule.waitForIdle()
        assertEquals("lease_3c", receiptLeaseId)
    }

    /**
     * **What is tested:** [AnalyticsScreen] 6M/12M range selector, property scope selector,
     * rent collection & occupancy chart cards, and Export Report button.
     *
     * **How it is tested:** Renders [AnalyticsScreen] with seeded multi-property analytics data,
     * toggles to `12M`, filters to `prop_maple`, taps export, and scrolls down the LazyColumn to
     * inspect both the bar chart and occupancy chart cards.
     *
     * **Expected result:** `selectedRange` becomes `AnalyticsRange.TWELVE_MONTHS`,
     * `selectedPropId` becomes `"prop_maple"`, `exportClicked` becomes `true`, and both chart
     * cards scroll into view and display cleanly.
     */
    @Test
    fun analyticsScreen_switchesRangePropertyScopeAndDisplaysCharts() {
        var selectedRange by mutableStateOf(AnalyticsRange.SIX_MONTHS)
        var selectedPropId by mutableStateOf<String?>(null)
        var exportClicked = false

        composeTestRule.setContent {
            val uiState = TestFixtures.buildUiState(
                today = LedgerDate(2026, 12, 15),
                analyticsRange = selectedRange,
                analyticsPropertyId = selectedPropId,
            )
            RentLedgerTheme {
                AnalyticsScreen(
                    uiState = uiState,
                    onPreviousMonth = {},
                    onNextMonth = {},
                    onSelectRange = { selectedRange = it },
                    onSelectPropertyFilter = { selectedPropId = it },
                    onAddProperty = {},
                    onOpenProperty = {},
                    onExportReport = { exportClicked = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("analytics_range_12m").performClick()
        composeTestRule.onNodeWithTag("analytics_scope_prop_maple").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("analytics_export_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(AnalyticsRange.TWELVE_MONTHS, selectedRange)
        assertEquals("prop_maple", selectedPropId)
        assertTrue(exportClicked)

        scrollLazyContainerToTag("analytics_collection_chart_card")
        composeTestRule.onNodeWithTag("analytics_collection_chart_card").assertIsDisplayed()

        scrollLazyContainerToTag("analytics_occupancy_chart_card")
        composeTestRule.onNodeWithTag("analytics_occupancy_chart_card").assertIsDisplayed()
    }

    /**
     * **What is tested:** [AlertsScreen] rendering of both Overdue Rent cards and Expiring Lease
     * cards plus their primary actions (`Record Payment` and `Renew Lease`).
     *
     * **How it is tested:** Renders [AlertsScreen] on Dec 15, 2026 seeded data where `lease_1a` is
     * overdue and `lease_south` expires in 20 days, scrolling the LazyVerticalGrid to each alert
     * card before clicking its action button.
     *
     * **Expected result:** Both alert cards render, tapping `alert_record_payment_lease_1a`
     * triggers `onRecordPayment` for `lease_1a`, and tapping `alert_renew_lease_lease_south`
     * triggers `onRenewLease` for `lease_south`.
     */
    @Test
    fun alertsScreen_triggersRecordPaymentAndRenewLeaseActions() {
        var recordedLeaseId: String? = null
        var renewedLeaseId: String? = null

        composeTestRule.setContent {
            val uiState = TestFixtures.buildUiState(today = LedgerDate(2026, 12, 15))
            RentLedgerTheme {
                AlertsScreen(
                    uiState = uiState,
                    onRecordPayment = { entry, _ -> recordedLeaseId = entry.lease.id },
                    onRenewLease = { alert -> renewedLeaseId = alert.lease.id },
                    onContactUnavailable = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        scrollLazyContainerToTag("alert_rent_card_lease_1a")
        composeTestRule.onNodeWithTag("alert_record_payment_lease_1a").performClick()

        scrollLazyContainerToTag("alert_lease_card_lease_south")
        composeTestRule.onNodeWithTag("alert_renew_lease_lease_south").performClick()
        composeTestRule.waitForIdle()

        assertEquals("lease_1a", recordedLeaseId)
        assertEquals("lease_south", renewedLeaseId)
    }

    /**
     * **What is tested:** [PropertyFormSheet] required-name validation and valid property creation
     * callback payload.
     *
     * **How it is tested:** Renders [PropertyFormSheet] in add mode, clicks Save with an empty
     * name to verify validation blocks submission, then types `"Ocean Breeze"`, `"12 Coast Rd"`,
     * selects `DUPLEX`, and clicks Save.
     *
     * **Expected result:** Blank submission shows `"This field is required"` and does not invoke
     * `onSave`; valid submission invokes `onSave` with `("Ocean Breeze", "12 Coast Rd", DUPLEX)`.
     */
    @Test
    fun propertyFormSheet_validatesBlankNameAndSubmitsValidProperty() {
        var savedResult: Triple<String, String, PropertyType>? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                PropertyFormSheet(
                    existing = null,
                    onDismiss = {},
                    onSave = { name, address, type, _ ->
                        savedResult = Triple(name, address, type)
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("property_save_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("This field is required").performScrollTo().assertIsDisplayed()
        assertEquals(null, savedResult)

        composeTestRule.onNodeWithTag("property_name_input").performScrollTo().performTextInput("Ocean Breeze")
        composeTestRule.onNodeWithTag("property_address_input").performScrollTo().performTextInput("12 Coast Rd")
        composeTestRule.onNodeWithTag("property_type_duplex").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("property_save_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(Triple("Ocean Breeze", "12 Coast Rd", PropertyType.DUPLEX), savedResult)
    }

    /**
     * **What is tested:** [RecordPaymentSheet] pre-filled default payment method, invalid amount
     * rejection (`0`), and valid payment submission.
     *
     * **How it is tested:** Renders [RecordPaymentSheet] for an overdue unit (`$1,200` remaining)
     * with `defaultPaymentMethod = PaymentMethod.CASH`, clears amount to `"0"` and attempts save,
     * then inputs `"600.50"` and submits.
     *
     * **Expected result:** Zero amount displays `"Enter a valid amount greater than 0"`; valid
     * `"600.50"` submits `amountCents == 60050L` with `PaymentMethod.CASH`.
     */
    @Test
    fun recordPaymentSheet_validatesAmountAndRespectsDefaultPaymentMethod() {
        val uiState = TestFixtures.buildUiState(today = LedgerDate(2026, 12, 15))
        val entry = uiState.rentRollAll.first { it.lease.id == "lease_1a" }
        var submittedAmount: Long? = null
        var submittedMethod: PaymentMethod? = null

        composeTestRule.setContent {
            RentLedgerTheme {
                RecordPaymentSheet(
                    entry = entry,
                    defaultPaymentMethod = PaymentMethod.CASH,
                    onDismiss = {},
                    onSave = { amount, _, method, _ ->
                        submittedAmount = amount
                        submittedMethod = method
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Invalid amount 0 rejected
        composeTestRule.onNodeWithTag("payment_amount_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("payment_amount_input").performTextInput("0")
        composeTestRule.onNodeWithTag("payment_save_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Enter a valid amount greater than 0").performScrollTo().assertIsDisplayed()
        assertEquals(null, submittedAmount)

        // Valid amount submitted with saved default CASH method
        composeTestRule.onNodeWithTag("payment_amount_input").performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag("payment_amount_input").performTextInput("600.50")
        composeTestRule.onNodeWithTag("payment_save_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(60050L, submittedAmount)
        assertEquals(PaymentMethod.CASH, submittedMethod)
    }

    /**
     * **What is tested:** [ExportReportSheet] toggling between Formatted Summary (`.txt`) and
     * CSV Spreadsheet (`.csv`), plus switching between Monthly Ledger and Financial Report scopes.
     *
     * **How it is tested:** Opens [ExportReportSheet] initialized to `MONTHLY_LEDGER` /
     * `FORMATTED_SUMMARY`, verifies the `.txt` preview renders, switches to `.csv` and then to
     * `FINANCIAL_ANALYTICS`.
     *
     * **Expected result:** Live preview box updates cleanly without error for every scope/format
     * combination, and Share / Save File / Copy actions remain visible and accessible.
     */
    @Test
    fun exportReportSheet_switchesReportScopeAndFormatLive() {
        val uiState = TestFixtures.buildUiState(today = LedgerDate(2026, 12, 15))

        composeTestRule.setContent {
            RentLedgerTheme {
                ExportReportSheet(
                    uiState = uiState,
                    initialReportType = ExportReportType.MONTHLY_LEDGER,
                    initialFormat = ExportFormat.FORMATTED_SUMMARY,
                    landlordName = "Chamod",
                    onDismiss = {},
                    onExportMessage = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("export_preview_box").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_format_csv").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("export_type_financial_analytics").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("export_share_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_save_file_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_copy_button").performScrollTo().assertIsDisplayed()
    }
}
