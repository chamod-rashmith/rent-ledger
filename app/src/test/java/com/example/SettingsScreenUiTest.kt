package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.data.AppPreferences
import com.example.data.ThemeMode
import com.example.domain.CurrencyConfig
import com.example.domain.CurrencyFormat
import com.example.domain.ExportFormat
import com.example.domain.PaymentMethod
import com.example.ui.adaptive.AdaptiveLayoutInfo
import com.example.ui.adaptive.LocalAdaptiveLayoutInfo
import com.example.ui.screens.SettingsScreen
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
 * Robolectric + Jetpack Compose UI Test Suite for [SettingsScreen].
 *
 * Verifies theme controls, built-in & custom currency selection, ledger/alert defaults,
 * privacy/legal URL slots, reset button, app version footer, and adaptive 2-column Bento layout
 * deterministically on the JVM.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp") // Pinned to API 36 with standard phone viewport
class SettingsScreenUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun resetCurrencyState() {
        CurrencyFormat.activeCurrency = CurrencyConfig.USD
    }

    private fun scrollLazyListToTag(tag: String) {
        composeTestRule.onAllNodes(hasScrollToNodeAction())
            .onFirst()
            .performScrollToNode(hasTestTag(tag))
        composeTestRule.waitForIdle()
    }

    /**
     * **What is tested:** Theme switcher (`System` / `Light` / `Dark`), built-in currency selection
     * (`LKR`), live currency preview update, and back navigation button on [SettingsScreen].
     *
     * **How it is tested:** Renders [SettingsScreen] with stateful [AppPreferences], taps the
     * `Dark` theme button, scrolls to and taps `LKR`, verifies the live preview updates to
     * Sri Lankan Rupee formatting, and taps the back button.
     *
     * **Expected result:** `selectedTheme` updates to `ThemeMode.DARK`, `selectedCurrency` updates
     * to `CurrencyConfig.LKR`, the UI renders `"Sri Lankan Rupee"`, a confirmation message is
     * emitted, and `backClicked` becomes `true`.
     */
    @Test
    fun settingsScreen_switchesThemeAndBuiltInLkrCurrencyWithLivePreview() {
        var prefs by mutableStateOf(AppPreferences())
        var backClicked = false
        val messages = mutableListOf<String>()

        composeTestRule.setContent {
            RentLedgerTheme(themeMode = prefs.themeMode, useDynamicColor = prefs.useDynamicColor) {
                SettingsScreen(
                    preferences = prefs,
                    onBack = { backClicked = true },
                    onSelectThemeMode = { prefs = prefs.copy(themeMode = it) },
                    onToggleDynamicColor = { prefs = prefs.copy(useDynamicColor = it) },
                    onSelectCurrency = { prefs = prefs.copy(currency = it) },
                    onSelectDefaultPaymentMethod = { prefs = prefs.copy(defaultPaymentMethod = it) },
                    onSelectDueSoonDays = { prefs = prefs.copy(dueSoonWindowDays = it) },
                    onSelectLeaseExpiryDays = { prefs = prefs.copy(leaseExpiryWindowDays = it) },
                    onSelectDefaultExportFormat = { prefs = prefs.copy(defaultExportFormat = it) },
                    onResetDefaults = { prefs = AppPreferences() },
                    onShowMessage = { messages.add(it) },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch theme to Dark
        composeTestRule.onNodeWithTag("settings_theme_dark").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ThemeMode.DARK, prefs.themeMode)

        // Select built-in LKR currency
        scrollLazyListToTag("settings_currency_lkr")
        composeTestRule.onNodeWithTag("settings_currency_lkr").performClick()
        composeTestRule.waitForIdle()

        assertEquals(CurrencyConfig.LKR, prefs.currency)
        assertTrue(messages.any { it.contains("LKR") && it.contains("Rs.") })
        composeTestRule.onNodeWithText("Sri Lankan Rupee").assertIsDisplayed()

        // Back button callback
        composeTestRule.onNodeWithTag("settings_back_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(backClicked)
    }

    /**
     * **What is tested:** Custom currency modal bottom sheet validation and submission flow.
     *
     * **How it is tested:** Opens the Custom Currency sheet via `settings_custom_currency_button`,
     * taps Save with an empty symbol to verify validation prevents saving, then enters `"MYR"` and
     * `"RM"`, taps Save, and checks the updated preference state.
     *
     * **Expected result:** Blank symbol triggers `"This field is required"` and keeps the sheet
     * open; valid input saves `CurrencyConfig(code = "MYR", symbol = "RM", isCustom = true)` and
     * displays `"Custom (MYR)"` in the Settings card.
     */
    @Test
    fun customCurrencySheet_validatesRequiredSymbolAndSavesCustomCurrency() {
        var prefs by mutableStateOf(AppPreferences())

        composeTestRule.setContent {
            RentLedgerTheme {
                SettingsScreen(
                    preferences = prefs,
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleDynamicColor = {},
                    onSelectCurrency = { prefs = prefs.copy(currency = it) },
                    onSelectDefaultPaymentMethod = {},
                    onSelectDueSoonDays = {},
                    onSelectLeaseExpiryDays = {},
                    onSelectDefaultExportFormat = {},
                    onResetDefaults = {},
                    onShowMessage = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Open custom currency sheet
        scrollLazyListToTag("settings_custom_currency_button")
        composeTestRule.onNodeWithTag("settings_custom_currency_button").performClick()
        composeTestRule.waitForIdle()

        // Attempt to save with empty symbol -> shows required error
        composeTestRule.onNodeWithTag("custom_currency_save_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("This field is required").performScrollTo().assertIsDisplayed()
        assertEquals(CurrencyConfig.USD, prefs.currency)

        // Enter valid custom code & symbol and save
        composeTestRule.onNodeWithTag("custom_currency_code_input").performScrollTo().performTextInput("MYR")
        composeTestRule.onNodeWithTag("custom_currency_symbol_input").performScrollTo().performTextInput("RM")
        composeTestRule.onNodeWithTag("custom_currency_save_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertTrue(prefs.currency.isCustom)
        assertEquals("MYR", prefs.currency.code)
        assertEquals("RM", prefs.currency.symbol)
        composeTestRule.onNodeWithText("Custom (MYR)").assertIsDisplayed()
    }

    /**
     * **What is tested:** Ledger/alert window controls, default export format toggle, Privacy
     * Policy in-app dialog fallback (when URL slot is unconfigured), Reset to Defaults action,
     * and App Version footer display.
     *
     * **How it is tested:** Uses LazyColumn `performScrollToNode` to scroll to and tap `Cash`
     * payment method, `7 days` due-soon notice, `90 days` lease warning, `.csv` export format,
     * opens & closes the Privacy Policy dialog, verifies the version footer contains
     * `BuildConfig.VERSION_NAME`, and clicks Reset to Defaults.
     *
     * **Expected result:** Each callback updates preferences accurately, Privacy Policy opens its
     * summary dialog with a close button (no dead-end tap), version footer displays `"Version 1.0
     * (Build 1)"`, and Reset invokes `onResetDefaults` cleanly.
     */
    @Test
    fun settingsScreen_controlsLegalDialogVersionFooterAndResetWorkCorrectly() {
        var prefs by mutableStateOf(AppPreferences())
        var resetCalled = false

        composeTestRule.setContent {
            RentLedgerTheme {
                SettingsScreen(
                    preferences = prefs,
                    onBack = {},
                    onSelectThemeMode = {},
                    onToggleDynamicColor = {},
                    onSelectCurrency = {},
                    onSelectDefaultPaymentMethod = { prefs = prefs.copy(defaultPaymentMethod = it) },
                    onSelectDueSoonDays = { prefs = prefs.copy(dueSoonWindowDays = it) },
                    onSelectLeaseExpiryDays = { prefs = prefs.copy(leaseExpiryWindowDays = it) },
                    onSelectDefaultExportFormat = { prefs = prefs.copy(defaultExportFormat = it) },
                    onResetDefaults = {
                        resetCalled = true
                        prefs = AppPreferences()
                    },
                    onShowMessage = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Payment method, due-soon, lease expiry, export format
        scrollLazyListToTag("settings_payment_method_cash")
        composeTestRule.onNodeWithTag("settings_payment_method_cash").performClick()

        scrollLazyListToTag("settings_due_soon_7")
        composeTestRule.onNodeWithTag("settings_due_soon_7").performClick()

        scrollLazyListToTag("settings_lease_expiry_90")
        composeTestRule.onNodeWithTag("settings_lease_expiry_90").performClick()

        scrollLazyListToTag("settings_export_format_csv_spreadsheet")
        composeTestRule.onNodeWithTag("settings_export_format_csv_spreadsheet").performClick()
        composeTestRule.waitForIdle()

        assertEquals(PaymentMethod.CASH, prefs.defaultPaymentMethod)
        assertEquals(7, prefs.dueSoonWindowDays)
        assertEquals(90, prefs.leaseExpiryWindowDays)
        assertEquals(ExportFormat.CSV_SPREADSHEET, prefs.defaultExportFormat)

        // Open Privacy Policy fallback dialog and dismiss it
        scrollLazyListToTag("settings_privacy_policy_row")
        composeTestRule.onNodeWithTag("settings_privacy_policy_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_legal_dialog_close").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // Reset to defaults
        scrollLazyListToTag("settings_reset_button")
        composeTestRule.onNodeWithTag("settings_reset_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(resetCalled)
        assertEquals(AppPreferences(), prefs)

        // Verify App Version footer at the bottom of Settings
        scrollLazyListToTag("settings_version_footer")
        composeTestRule.onNodeWithTag("settings_version_footer").assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
        ).assertIsDisplayed()
    }

    /**
     * **What is tested:** Adaptive two-column Bento layout on `Expanded` / `Large` screens.
     *
     * **How it is tested:** Configures Robolectric with a `1280dp x 900dp` tablet viewport,
     * provides `AdaptiveLayoutInfo.fromDimensions(1280.dp, 900.dp)` via [LocalAdaptiveLayoutInfo],
     * and renders [SettingsScreen].
     *
     * **Expected result:** Both left-column cards (Theme & Currency) and right-column cards
     * (Ledger & Privacy) compose cleanly side-by-side in the two-column Bento layout.
     */
    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h900dp")
    fun settingsScreen_rendersTwoColumnBentoOnExpandedLayout() {
        val expandedInfo = AdaptiveLayoutInfo.fromDimensions(widthDp = 1280.dp, heightDp = 900.dp)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalAdaptiveLayoutInfo provides expandedInfo) {
                RentLedgerTheme {
                    SettingsScreen(
                        preferences = AppPreferences(),
                        onBack = {},
                        onSelectThemeMode = {},
                        onToggleDynamicColor = {},
                        onSelectCurrency = {},
                        onSelectDefaultPaymentMethod = {},
                        onSelectDueSoonDays = {},
                        onSelectLeaseExpiryDays = {},
                        onSelectDefaultExportFormat = {},
                        onResetDefaults = {},
                        onShowMessage = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_theme_system").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_due_soon_5").assertIsDisplayed()
        scrollLazyListToTag("settings_privacy_policy_row")
        composeTestRule.onNodeWithTag("settings_privacy_policy_row").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("settings_currency_lkr").fetchSemanticsNodes().isNotEmpty())
    }
}
