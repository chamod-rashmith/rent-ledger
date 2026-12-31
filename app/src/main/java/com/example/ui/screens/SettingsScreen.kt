package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.AppPreferences
import com.example.data.LegalLinks
import com.example.data.ThemeMode
import com.example.domain.CurrencyConfig
import com.example.domain.CurrencyFormat
import com.example.domain.ExportFormat
import com.example.domain.PaymentMethod
import com.example.ui.adaptive.LocalAdaptiveLayoutInfo
import com.example.ui.components.ExpressiveBadgeShape
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LedgerNumberSmallStyle

private data class LegalDialogInfo(
    val title: String,
    val body: String,
)

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectCurrency: (CurrencyConfig) -> Unit,
    onSelectDefaultPaymentMethod: (PaymentMethod) -> Unit,
    onSelectDueSoonDays: (Int) -> Unit,
    onSelectLeaseExpiryDays: (Int) -> Unit,
    onSelectDefaultExportFormat: (ExportFormat) -> Unit,
    onToggleNotificationsEnabled: (Boolean) -> Unit = {},
    onToggleNotifyOverdueRent: (Boolean) -> Unit = {},
    onToggleNotifyExpiringLeases: (Boolean) -> Unit = {},
    onSelectReminderHour: (Int) -> Unit = {},
    onResetDefaults: () -> Unit,
    onShowMessage: (String) -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
) {
    val adaptive = LocalAdaptiveLayoutInfo.current
    val layoutDirection = LocalLayoutDirection.current
    val context = LocalContext.current

    val browserUnavailableMsg = stringResource(R.string.settings_browser_unavailable)
    val resetDoneMsg = stringResource(R.string.settings_reset_done)
    val currencyUpdatedFmt = stringResource(R.string.settings_currency_updated_fmt)

    var showCustomCurrencySheet by rememberSaveable { mutableStateOf(false) }
    var activeLegalDialog by remember { mutableStateOf<LegalDialogInfo?>(null) }

    val handleLegalClick: (String, String, String) -> Unit = { url, title, fallbackBody ->
        if (LegalLinks.isConfiguredHttpUrl(url)) {
            if (!launchExternalUrl(context, url)) {
                onShowMessage(browserUnavailableMsg)
            }
        } else {
            activeLegalDialog = LegalDialogInfo(title = title, body = fallbackBody)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.padding(
                    top = contentPadding.calculateTopPadding(),
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    end = contentPadding.calculateEndPadding(layoutDirection),
                ),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onBack,
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .testTag("settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.settings_back),
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection) + adaptive.horizontalPadding,
                end = contentPadding.calculateEndPadding(layoutDirection) + adaptive.horizontalPadding,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 36.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
        ) {
            if (adaptive.supportsTwoColumnBento) {
                item(key = "settings_bento_columns", contentType = "settings_bento") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = adaptive.contentMaxWidth),
                        horizontalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                        ) {
                            AppearanceSettingsCard(
                                themeMode = preferences.themeMode,
                                useDynamicColor = preferences.useDynamicColor,
                                onSelectThemeMode = onSelectThemeMode,
                                onToggleDynamicColor = onToggleDynamicColor,
                            )
                            CurrencySettingsCard(
                                activeCurrency = preferences.currency,
                                onSelectCurrency = { selected ->
                                    onSelectCurrency(selected)
                                    onShowMessage(
                                        String.format(currencyUpdatedFmt, selected.code, selected.symbol),
                                    )
                                },
                                onOpenCustomCurrency = { showCustomCurrencySheet = true },
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                        ) {
                            NotificationsSettingsCard(
                                preferences = preferences,
                                onToggleNotificationsEnabled = onToggleNotificationsEnabled,
                                onToggleNotifyOverdueRent = onToggleNotifyOverdueRent,
                                onToggleNotifyExpiringLeases = onToggleNotifyExpiringLeases,
                                onSelectReminderHour = onSelectReminderHour,
                                onShowMessage = onShowMessage,
                            )
                            LedgerAlertsSettingsCard(
                                defaultPaymentMethod = preferences.defaultPaymentMethod,
                                dueSoonWindowDays = preferences.dueSoonWindowDays,
                                leaseExpiryWindowDays = preferences.leaseExpiryWindowDays,
                                onSelectDefaultPaymentMethod = onSelectDefaultPaymentMethod,
                                onSelectDueSoonDays = onSelectDueSoonDays,
                                onSelectLeaseExpiryDays = onSelectLeaseExpiryDays,
                            )
                            ExportsSettingsCard(
                                defaultExportFormat = preferences.defaultExportFormat,
                                onSelectDefaultExportFormat = onSelectDefaultExportFormat,
                            )
                            LegalSettingsCard(
                                onOpenLegalLink = handleLegalClick,
                            )
                        }
                    }
                }
            } else {
                item(key = "appearance_card", contentType = "settings_card") {
                    Box(modifier = Modifier.widthIn(max = 760.dp)) {
                        AppearanceSettingsCard(
                            themeMode = preferences.themeMode,
                            useDynamicColor = preferences.useDynamicColor,
                            onSelectThemeMode = onSelectThemeMode,
                            onToggleDynamicColor = onToggleDynamicColor,
                        )
                    }
                }
                item(key = "currency_card", contentType = "settings_card") {
                    Box(modifier = Modifier.widthIn(max = 760.dp)) {
                        CurrencySettingsCard(
                            activeCurrency = preferences.currency,
                            onSelectCurrency = { selected ->
                                onSelectCurrency(selected)
                                onShowMessage(
                                    String.format(currencyUpdatedFmt, selected.code, selected.symbol),
                                )
                            },
                            onOpenCustomCurrency = { showCustomCurrencySheet = true },
                        )
                    }
                }
                item(key = "notifications_card", contentType = "settings_card") {
                    Box(modifier = Modifier.widthIn(max = 760.dp)) {
                        NotificationsSettingsCard(
                            preferences = preferences,
                            onToggleNotificationsEnabled = onToggleNotificationsEnabled,
                            onToggleNotifyOverdueRent = onToggleNotifyOverdueRent,
                            onToggleNotifyExpiringLeases = onToggleNotifyExpiringLeases,
                            onSelectReminderHour = onSelectReminderHour,
                            onShowMessage = onShowMessage,
                        )
                    }
                }
                item(key = "ledger_alerts_card", contentType = "settings_card") {
                    Box(modifier = Modifier.widthIn(max = 760.dp)) {
                        LedgerAlertsSettingsCard(
                            defaultPaymentMethod = preferences.defaultPaymentMethod,
                            dueSoonWindowDays = preferences.dueSoonWindowDays,
                            leaseExpiryWindowDays = preferences.leaseExpiryWindowDays,
                            onSelectDefaultPaymentMethod = onSelectDefaultPaymentMethod,
                            onSelectDueSoonDays = onSelectDueSoonDays,
                            onSelectLeaseExpiryDays = onSelectLeaseExpiryDays,
                        )
                    }
                }
                item(key = "exports_card", contentType = "settings_card") {
                    Box(modifier = Modifier.widthIn(max = 760.dp)) {
                        ExportsSettingsCard(
                            defaultExportFormat = preferences.defaultExportFormat,
                            onSelectDefaultExportFormat = onSelectDefaultExportFormat,
                        )
                    }
                }
                item(key = "legal_card", contentType = "settings_card") {
                    Box(modifier = Modifier.widthIn(max = 760.dp)) {
                        LegalSettingsCard(
                            onOpenLegalLink = handleLegalClick,
                        )
                    }
                }
            }

            item(key = "reset_defaults_row", contentType = "reset_button") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (adaptive.supportsTwoColumnBento) 480.dp else 760.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OutlinedButton(
                        onClick = {
                            onResetDefaults()
                            onShowMessage(resetDoneMsg)
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("settings_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.settings_reset_defaults))
                    }
                }
            }

            item(key = "app_version_footer", contentType = "version_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 12.dp)
                        .testTag("settings_version_footer"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_version_tagline),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.settings_version_fmt,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE,
                            ),
                            style = LedgerNumberSmallStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCustomCurrencySheet) {
        CustomCurrencySheet(
            initialCurrency = preferences.currency,
            onDismiss = { showCustomCurrencySheet = false },
            onSave = { customConfig ->
                onSelectCurrency(customConfig)
                onShowMessage(
                    String.format(currencyUpdatedFmt, customConfig.code, customConfig.symbol),
                )
                showCustomCurrencySheet = false
            },
        )
    }

    val legalDialog = activeLegalDialog
    if (legalDialog != null) {
        AlertDialog(
            onDismissRequest = { activeLegalDialog = null },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = legalDialog.title,
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = legalDialog.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { activeLegalDialog = null },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("settings_legal_dialog_close"),
                ) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeShape: ExpressiveBadgeShape = ExpressiveBadgeShape.COOKIE_6,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExpressiveIconBadge(
            icon = icon,
            badgeShape = badgeShape,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
            size = 46.dp,
            iconSize = 22.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppearanceSettingsCard(
    themeMode: ThemeMode,
    useDynamicColor: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
) {
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val themeOptions = remember {
        listOf(
            Triple(ThemeMode.SYSTEM, R.string.settings_theme_system, Icons.Outlined.BrightnessAuto),
            Triple(ThemeMode.LIGHT, R.string.settings_theme_light, Icons.Outlined.LightMode),
            Triple(ThemeMode.DARK, R.string.settings_theme_dark, Icons.Outlined.DarkMode),
        )
    }

    LedgerCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        SettingsSectionHeader(
            icon = Icons.Outlined.Palette,
            title = stringResource(R.string.settings_section_appearance),
            subtitle = stringResource(R.string.settings_section_appearance_sub),
            badgeShape = ExpressiveBadgeShape.CLOVER_4,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.settings_theme_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            themeOptions.forEachIndexed { index, (mode, labelRes, icon) ->
                ToggleButton(
                    checked = themeMode == mode,
                    onCheckedChange = { onSelectThemeMode(mode) },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        themeOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.RadioButton }
                        .testTag("settings_theme_${mode.name.lowercase()}"),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            onClick = { if (dynamicSupported) onToggleDynamicColor(!useDynamicColor) },
            enabled = dynamicSupported,
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_dynamic_color_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (dynamicSupported) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            if (dynamicSupported) {
                                R.string.settings_dynamic_color_body
                            } else {
                                R.string.settings_dynamic_color_unsupported
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = dynamicSupported && useDynamicColor,
                    onCheckedChange = { if (dynamicSupported) onToggleDynamicColor(it) },
                    enabled = dynamicSupported,
                    modifier = Modifier.testTag("settings_dynamic_color_switch"),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun CurrencySettingsCard(
    activeCurrency: CurrencyConfig,
    onSelectCurrency: (CurrencyConfig) -> Unit,
    onOpenCustomCurrency: () -> Unit,
) {
    LedgerCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        SettingsSectionHeader(
            icon = Icons.Outlined.Payments,
            title = stringResource(R.string.settings_section_currency),
            subtitle = stringResource(R.string.settings_section_currency_sub),
            badgeShape = ExpressiveBadgeShape.COOKIE_7,
            trailing = {
                StatusPill(
                    text = "${activeCurrency.code} • ${activeCurrency.symbol}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            },
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Live preview banner
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeCurrency.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_currency_preview_fmt,
                            CurrencyFormat.formatCentsExact(12500000L, currency = activeCurrency),
                        ),
                        style = LedgerNumberSmallStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (activeCurrency.isCustom) {
                    StatusPill(
                        text = stringResource(R.string.settings_currency_custom),
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CurrencyConfig.BUILT_IN.forEach { option ->
                val isSelected = !activeCurrency.isCustom && activeCurrency.code == option.code
                ToggleButton(
                    checked = isSelected,
                    onCheckedChange = { onSelectCurrency(option) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.RadioButton }
                        .testTag("settings_currency_${option.code.lowercase()}"),
                ) {
                    Text(
                        text = "${option.code}  ${option.symbol}",
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        FilledTonalButton(
            onClick = onOpenCustomCurrency,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_custom_currency_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.settings_currency_custom_button))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun LedgerAlertsSettingsCard(
    defaultPaymentMethod: PaymentMethod,
    dueSoonWindowDays: Int,
    leaseExpiryWindowDays: Int,
    onSelectDefaultPaymentMethod: (PaymentMethod) -> Unit,
    onSelectDueSoonDays: (Int) -> Unit,
    onSelectLeaseExpiryDays: (Int) -> Unit,
) {
    LedgerCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        SettingsSectionHeader(
            icon = Icons.Outlined.NotificationsActive,
            title = stringResource(R.string.settings_section_ledger),
            subtitle = stringResource(R.string.settings_section_ledger_sub),
            badgeShape = ExpressiveBadgeShape.SOFT_BURST,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Default payment method
        Text(
            text = stringResource(R.string.settings_default_payment_method),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PaymentMethod.entries.forEach { method ->
                ToggleButton(
                    checked = defaultPaymentMethod == method,
                    onCheckedChange = { onSelectDefaultPaymentMethod(method) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.RadioButton }
                        .testTag("settings_payment_method_${method.name.lowercase()}"),
                ) {
                    Text(text = method.label, maxLines = 1)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(14.dp))

        // Due-soon notice window
        Text(
            text = stringResource(R.string.settings_due_soon_label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.settings_due_soon_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            AppPreferences.DUE_SOON_OPTIONS.forEachIndexed { index, days ->
                ToggleButton(
                    checked = dueSoonWindowDays == days,
                    onCheckedChange = { onSelectDueSoonDays(days) },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        AppPreferences.DUE_SOON_OPTIONS.lastIndex ->
                            ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.RadioButton }
                        .testTag("settings_due_soon_$days"),
                ) {
                    Text(
                        text = stringResource(R.string.settings_days_fmt, days),
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Lease expiry warning window
        Text(
            text = stringResource(R.string.settings_lease_expiry_label),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.settings_lease_expiry_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            AppPreferences.LEASE_EXPIRY_OPTIONS.forEachIndexed { index, days ->
                ToggleButton(
                    checked = leaseExpiryWindowDays == days,
                    onCheckedChange = { onSelectLeaseExpiryDays(days) },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        AppPreferences.LEASE_EXPIRY_OPTIONS.lastIndex ->
                            ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.RadioButton }
                        .testTag("settings_lease_expiry_$days"),
                ) {
                    Text(
                        text = stringResource(R.string.settings_days_fmt, days),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExportsSettingsCard(
    defaultExportFormat: ExportFormat,
    onSelectDefaultExportFormat: (ExportFormat) -> Unit,
) {
    val formats = listOf(
        ExportFormat.FORMATTED_SUMMARY to stringResource(R.string.export_format_summary),
        ExportFormat.CSV_SPREADSHEET to stringResource(R.string.export_format_csv),
    )

    LedgerCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        SettingsSectionHeader(
            icon = Icons.Outlined.Description,
            title = stringResource(R.string.settings_section_exports),
            subtitle = stringResource(R.string.settings_section_exports_sub),
            badgeShape = ExpressiveBadgeShape.ARCH,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.settings_default_export_format),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            formats.forEachIndexed { index, (fmt, label) ->
                ToggleButton(
                    checked = defaultExportFormat == fmt,
                    onCheckedChange = { onSelectDefaultExportFormat(fmt) },
                    shapes = if (index == 0) {
                        ButtonGroupDefaults.connectedLeadingButtonShapes()
                    } else {
                        ButtonGroupDefaults.connectedTrailingButtonShapes()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.RadioButton }
                        .testTag("settings_export_format_${fmt.name.lowercase()}"),
                ) {
                    Text(
                        text = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LegalSettingsCard(
    onOpenLegalLink: (url: String, title: String, fallbackBody: String) -> Unit,
) {
    val privacyTitle = stringResource(R.string.settings_privacy_policy)
    val privacyBody = stringResource(R.string.settings_legal_dialog_privacy_body)
    val termsTitle = stringResource(R.string.settings_terms_of_service)
    val termsBody = stringResource(R.string.settings_legal_dialog_terms_body)
    val securityTitle = stringResource(R.string.settings_data_deletion)
    val securityBody = stringResource(R.string.settings_legal_dialog_security_body)

    LedgerCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        SettingsSectionHeader(
            icon = Icons.Outlined.VerifiedUser,
            title = stringResource(R.string.settings_section_legal),
            subtitle = stringResource(R.string.settings_section_legal_sub),
            badgeShape = ExpressiveBadgeShape.COOKIE_9,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LegalLinkRow(
                icon = Icons.Outlined.PrivacyTip,
                badgeShape = ExpressiveBadgeShape.COOKIE_4,
                title = privacyTitle,
                subtitle = stringResource(R.string.settings_privacy_policy_sub),
                url = LegalLinks.PRIVACY_POLICY_URL,
                testTag = "settings_privacy_policy_row",
                onClick = { onOpenLegalLink(LegalLinks.PRIVACY_POLICY_URL, privacyTitle, privacyBody) },
            )
            LegalLinkRow(
                icon = Icons.Outlined.Gavel,
                badgeShape = ExpressiveBadgeShape.GEM,
                title = termsTitle,
                subtitle = stringResource(R.string.settings_terms_of_service_sub),
                url = LegalLinks.TERMS_OF_SERVICE_URL,
                testTag = "settings_terms_of_service_row",
                onClick = { onOpenLegalLink(LegalLinks.TERMS_OF_SERVICE_URL, termsTitle, termsBody) },
            )
            LegalLinkRow(
                icon = Icons.Outlined.Security,
                badgeShape = ExpressiveBadgeShape.PENTAGON,
                title = securityTitle,
                subtitle = stringResource(R.string.settings_data_deletion_sub),
                url = LegalLinks.DATA_DELETION_URL,
                testTag = "settings_data_deletion_row",
                onClick = { onOpenLegalLink(LegalLinks.DATA_DELETION_URL, securityTitle, securityBody) },
            )
        }
    }
}

@Composable
private fun LegalLinkRow(
    icon: ImageVector,
    badgeShape: ExpressiveBadgeShape,
    title: String,
    subtitle: String,
    url: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val isLiveUrl = LegalLinks.isConfiguredHttpUrl(url)
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveIconBadge(
                icon = icon,
                badgeShape = badgeShape,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
                size = 38.dp,
                iconSize = 19.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (!isLiveUrl) {
                StatusPill(
                    text = stringResource(R.string.settings_url_ready_badge),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Icon(
                imageVector = if (isLiveUrl) {
                    Icons.AutoMirrored.Filled.OpenInNew
                } else {
                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CustomCurrencySheet(
    initialCurrency: CurrencyConfig,
    onDismiss: () -> Unit,
    onSave: (CurrencyConfig) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var codeInput by rememberSaveable {
        mutableStateOf(if (initialCurrency.isCustom) initialCurrency.code else "")
    }
    var symbolInput by rememberSaveable {
        mutableStateOf(if (initialCurrency.isCustom) initialCurrency.symbol else "")
    }
    var spaceAfterSymbol by rememberSaveable {
        mutableStateOf(if (initialCurrency.isCustom) initialCurrency.spaceAfterSymbol else true)
    }
    var showError by rememberSaveable { mutableStateOf(false) }

    val previewConfig = remember(codeInput, symbolInput, spaceAfterSymbol) {
        CurrencyConfig.custom(
            code = codeInput.ifBlank { "CUR" },
            symbol = symbolInput.ifBlank { "$" },
            spaceAfterSymbol = spaceAfterSymbol,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_currency_custom_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = codeInput,
                onValueChange = { raw ->
                    codeInput = raw.uppercase().take(6)
                    showError = false
                },
                label = { Text(stringResource(R.string.settings_currency_code_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_currency_code_input"),
            )

            OutlinedTextField(
                value = symbolInput,
                onValueChange = { raw ->
                    symbolInput = raw.take(8)
                    showError = false
                },
                label = { Text(stringResource(R.string.settings_currency_symbol_label)) },
                singleLine = true,
                isError = showError && symbolInput.isBlank(),
                supportingText = if (showError && symbolInput.isBlank()) {
                    { Text(stringResource(R.string.error_required_field)) }
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_currency_symbol_input"),
            )

            Surface(
                onClick = { spaceAfterSymbol = !spaceAfterSymbol },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.settings_currency_space_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = spaceAfterSymbol,
                        onCheckedChange = { spaceAfterSymbol = it },
                        modifier = Modifier.testTag("custom_currency_space_switch"),
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = previewConfig.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_currency_preview_fmt,
                            CurrencyFormat.formatCentsExact(12500000L, currency = previewConfig),
                        ),
                        style = LedgerNumberSmallStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("custom_currency_cancel_button"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        if (symbolInput.isBlank()) {
                            showError = true
                            return@Button
                        }
                        onSave(
                            CurrencyConfig.custom(
                                code = codeInput,
                                symbol = symbolInput,
                                spaceAfterSymbol = spaceAfterSymbol,
                            ),
                        )
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("custom_currency_save_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}

private fun launchExternalUrl(context: Context, url: String): Boolean {
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()))
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}
