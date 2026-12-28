package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppPreferences
import com.example.data.AppPreferencesRepository
import com.example.domain.CurrencyConfig
import com.example.domain.CurrencyFormat
import com.example.domain.LedgerDate
import com.example.testutil.FakeRentLedgerDataSource
import com.example.testutil.TestFixtures
import com.example.ui.RentLedgerApp
import com.example.ui.RentLedgerViewModel
import com.example.ui.adaptive.AdaptiveLayoutInfo
import com.example.ui.adaptive.LocalAdaptiveLayoutInfo
import com.example.ui.theme.RentLedgerTheme
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * End-to-End Critical User Journey (CUJ) Integration & UI Test Suite for the complete
 * [RentLedgerApp] composable stack (`NavHost` + [RentLedgerViewModel] + [FakeRentLedgerDataSource]
 * + real Jetpack DataStore [AppPreferencesRepository]).
 *
 * Runs locally on JVM via Robolectric without an emulator while exercising genuine navigation,
 * bottom sheets, form mutations, DataStore persistence, and adaptive form-factor layouts.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp") // Pinned to API 36 with standard phone viewport
class RentLedgerEndToEndCujTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val activeScopes = mutableListOf<CoroutineScope>()

    @After
    fun tearDown() {
        CurrencyFormat.activeCurrency = CurrencyConfig.USD
        activeScopes.forEach { it.cancel() }
        activeScopes.clear()
    }

    private fun scrollLazyContainerToTag(tag: String) {
        composeTestRule.onAllNodes(hasScrollToNodeAction())
            .onFirst()
            .performScrollToNode(hasTestTag(tag))
        composeTestRule.waitForIdle()
    }

    private fun createAppHarness(
        fileName: String,
        adaptiveInfo: AdaptiveLayoutInfo = AdaptiveLayoutInfo.fromDimensions(412.dp, 915.dp),
        dataSource: FakeRentLedgerDataSource = TestFixtures.buildFakeDataSource(LedgerDate.today()),
    ): Pair<RentLedgerViewModel, AppPreferencesRepository> {
        val dsScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        activeScopes.add(dsScope)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dsScope,
            produceFile = { File(tempFolder.root, "$fileName.preferences_pb") },
        )
        val prefsRepo = AppPreferencesRepository(dataStore)
        val viewModel = RentLedgerViewModel(TestFixtures.USER_ID, dataSource, prefsRepo)

        composeTestRule.setContent {
            val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = AppPreferences())
            val activeCurrency = prefs.currency
            SideEffect {
                CurrencyFormat.activeCurrency = activeCurrency
            }
            CompositionLocalProvider(LocalAdaptiveLayoutInfo provides adaptiveInfo) {
                RentLedgerTheme(
                    themeMode = prefs.themeMode,
                    useDynamicColor = prefs.useDynamicColor,
                ) {
                    RentLedgerApp(
                        viewModel = viewModel,
                        userDisplayName = "Chamod Landlord",
                        userEmail = "chamod@example.com",
                        userPhotoUrl = null,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        return viewModel to prefsRepo
    }

    /**
     * **What is tested:** CUJ 1 — Primary Bottom Navigation across all 5 destinations on a
     * compact phone (`Overview`, `Properties`, `Rent Roll`, `Analytics`, `Alerts`).
     *
     * **How it is tested:** Launches [RentLedgerApp] with compact phone dimensions (`412x915`),
     * verifies the Overview account button, then taps each bottom navigation tab in sequence and
     * verifies each destination's live data renders.
     *
     * **Expected result:** Each destination renders its signature content (`Maple Court` on
     * Properties, `rent_filter_all` on Rent Roll, `analytics_range_6m` on Analytics, and
     * `alert_lease_card_lease_south` on Alerts) without crashes or stale routes.
     */
    @Test
    fun cuj_bottomNavigationTraversesAllFiveDestinationsCleanly() {
        createAppHarness("cuj_bottom_nav")

        // Overview
        composeTestRule.onNodeWithTag("overview_account_button").assertIsDisplayed()

        // Properties
        composeTestRule.onNodeWithTag("nav_tab_properties").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("property_card_prop_maple").assertIsDisplayed()

        // Rent Roll
        composeTestRule.onNodeWithTag("nav_tab_rent_roll").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("rent_filter_all").assertIsDisplayed()

        // Analytics
        composeTestRule.onNodeWithTag("nav_tab_analytics").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_range_6m").assertIsDisplayed()

        // Alerts
        composeTestRule.onNodeWithTag("nav_tab_alerts").performClick()
        composeTestRule.waitForIdle()
        scrollLazyContainerToTag("alert_lease_card_lease_south")
        composeTestRule.onNodeWithTag("alert_renew_lease_lease_south").assertIsDisplayed()
    }

    /**
     * **What is tested:** CUJ 2 — Opening the Home screen Account bottom sheet, navigating to
     * Settings via the `App Settings` button, switching active currency to **LKR (`Rs.`)**,
     * persisting it through real DataStore, and returning to Overview.
     *
     * **How it is tested:** Taps `overview_account_button`, taps `account_open_settings_button`
     * inside `AccountSheet`, scrolls to and clicks `settings_currency_lkr`, waits for DataStore
     * to persist and recompose, then taps `settings_back_button`.
     *
     * **Expected result:** Settings opens from the Account sheet, `CurrencyFormat.activeCurrency`
     * and ViewModel state update to `CurrencyConfig.LKR`, navigating back returns cleanly to
     * Overview, and the Account button is visible again with LKR active app-wide.
     */
    @Test
    fun cuj_accountSheetToSettingsSwitchesCurrencyToLkrAndReturnsHome() {
        val (viewModel, _) = createAppHarness("cuj_account_settings_lkr")

        // 1. Open Account bottom sheet from Overview
        composeTestRule.onNodeWithTag("overview_account_button").performClick()
        composeTestRule.waitForIdle()

        // 2. Tap App Settings row inside Account sheet
        composeTestRule.onNodeWithTag("account_open_settings_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_back_button").assertIsDisplayed()

        // 3. Scroll to and select LKR currency in Settings
        scrollLazyContainerToTag("settings_currency_lkr")
        composeTestRule.onNodeWithTag("settings_currency_lkr").assertIsDisplayed().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            viewModel.uiState.value.preferences.currency == CurrencyConfig.LKR &&
                CurrencyFormat.activeCurrency == CurrencyConfig.LKR
        }
        composeTestRule.waitForIdle()
        assertEquals(CurrencyConfig.LKR, viewModel.uiState.value.preferences.currency)
        assertEquals(CurrencyConfig.LKR, CurrencyFormat.activeCurrency)

        // 4. Return to Overview
        composeTestRule.onNodeWithTag("settings_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("overview_account_button").assertIsDisplayed()
    }

    /**
     * **What is tested:** CUJ 3 — Adding a new rental property end-to-end via the Properties tab
     * FAB and verifying immediate reactive list update.
     *
     * **How it is tested:** Navigates to Properties, clicks `add_property_fab`, enters `"Kandy
     * Terrace"` and `"21 Peradeniya Rd"`, clicks `property_save_button`, and waits for the
     * reactive snapshot to recompose the Properties list.
     *
     * **Expected result:** The newly saved `"Kandy Terrace"` property card appears immediately in
     * the Properties screen list.
     */
    @Test
    fun cuj_addPropertyFlowPersistsAndDisplaysInPropertiesList() {
        createAppHarness("cuj_add_property")

        composeTestRule.onNodeWithTag("nav_tab_properties").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_property_fab").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("property_name_input").performScrollTo().performTextInput("Kandy Terrace")
        composeTestRule.onNodeWithTag("property_address_input").performScrollTo().performTextInput("21 Peradeniya Rd")
        composeTestRule.onNodeWithTag("property_save_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Kandy Terrace").assertIsDisplayed()
    }

    /**
     * **What is tested:** CUJ 4 — Adaptive large-screen (`1360x900`) layout switching to a
     * `PermanentDrawerSheet` with direct 1-tap Settings access.
     *
     * **How it is tested:** Configures Robolectric with `1360dp x 900dp` desktop dimensions,
     * launches [RentLedgerApp] with `AdaptiveLayoutInfo.fromDimensions(1360.dp, 900.dp)`, asserts
     * the permanent drawer controls (`drawer_add_property_button`, `drawer_settings_item`) are
     * visible, and taps `drawer_settings_item`.
     *
     * **Expected result:** Large-screen layout renders the permanent navigation drawer, and tapping
     * `drawer_settings_item` opens [com.example.ui.screens.SettingsScreen] displaying the theme
     * controls immediately.
     */
    @Test
    @Config(sdk = [36], qualifiers = "w1360dp-h900dp")
    fun cuj_largeScreenUsesPermanentDrawerAndOpensSettingsDirectly() {
        createAppHarness(
            fileName = "cuj_large_drawer",
            adaptiveInfo = AdaptiveLayoutInfo.fromDimensions(widthDp = 1360.dp, heightDp = 900.dp),
        )

        composeTestRule.onNodeWithTag("drawer_add_property_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_settings_item").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_theme_system").assertIsDisplayed()
    }
}
