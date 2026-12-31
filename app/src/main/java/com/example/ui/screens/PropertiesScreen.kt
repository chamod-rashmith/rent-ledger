package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CurrencyFormat
import com.example.domain.PropertySummary
import com.example.domain.PropertyType
import com.example.ui.RentLedgerUiState
import com.example.ui.adaptive.AdaptiveNavType
import com.example.ui.adaptive.LocalAdaptiveLayoutInfo
import com.example.ui.adaptive.addContentPadding
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.ExpressiveLoadingState
import com.example.ui.components.IllustratedEmptyState
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.components.expressiveBadgeShape
import com.example.ui.theme.LedgerNumberMediumStyle

@Composable
fun PropertiesScreen(
    uiState: RentLedgerUiState,
    onSearchQueryChange: (String) -> Unit,
    onAddProperty: () -> Unit,
    onOpenProperty: (String) -> Unit,
    selectedPropertyId: String? = null,
    isListDetailMaster: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        ExpressiveLoadingState(
            modifier = modifier
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding),
        )
        return
    }

    val adaptive = LocalAdaptiveLayoutInfo.current
    val horizontalPad = if (isListDetailMaster) 16.dp else adaptive.horizontalPadding
    val bottomExtraPadding = if (adaptive.navType == AdaptiveNavType.BOTTOM_BAR) 112.dp else 32.dp

    LazyVerticalGrid(
        columns = if (isListDetailMaster) GridCells.Fixed(1) else GridCells.Adaptive(minSize = 320.dp),
        modifier = modifier
            .fillMaxSize()
            .consumeWindowInsets(contentPadding),
        contentPadding = contentPadding.addContentPadding(
            horizontal = horizontalPad,
            top = 16.dp,
            bottom = bottomExtraPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
        verticalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "properties_header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.properties_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (uiState.properties.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = uiState.propertySearchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text(stringResource(R.string.properties_search_hint)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        trailingIcon = if (uiState.propertySearchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("properties_clear_search"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("properties_search_input"),
                    )
                }
            }
        }

        if (uiState.properties.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty_state") {
                IllustratedEmptyState(
                    title = stringResource(R.string.properties_empty_title),
                    body = stringResource(R.string.properties_empty_body),
                    actionLabel = stringResource(R.string.properties_add),
                    onAction = onAddProperty,
                    actionTestTag = "properties_empty_add_button",
                )
            }
        } else if (uiState.filteredProperties.isEmpty()) {
            item(key = "no_matches", span = { GridItemSpan(maxLineSpan) }, contentType = "empty_state") {
                IllustratedEmptyState(
                    title = stringResource(R.string.properties_no_results),
                    body = stringResource(R.string.properties_search_hint),
                    showIllustration = false,
                )
            }
        } else {
            items(
                items = uiState.filteredProperties,
                key = { it.property.id },
                contentType = { "property_card" },
            ) { summary ->
                val isSelected = isListDetailMaster && summary.property.id == selectedPropertyId
                PropertyPortfolioCard(
                    summary = summary,
                    selected = isSelected,
                    onClick = { onOpenProperty(summary.property.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PropertyPortfolioCard(
    summary: PropertySummary,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typeLabel = PropertyType.fromStored(summary.property.propertyType).label
    LedgerCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        containerColor = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        borderColor = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        modifier = modifier.testTag("property_card_${summary.property.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                val propertyType = PropertyType.fromStored(summary.property.propertyType)
                ExpressiveIconBadge(
                    icon = Icons.Outlined.Apartment,
                    badgeShape = propertyType.expressiveBadgeShape(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    size = 52.dp,
                    iconSize = 25.dp,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = summary.property.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (summary.property.address.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = summary.property.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                text = typeLabel,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val occupancyText = if (summary.totalUnits == 0) {
                stringResource(R.string.property_no_units)
            } else {
                stringResource(
                    R.string.property_units_count_fmt,
                    summary.occupiedUnits,
                    summary.totalUnits,
                )
            }
            StatusPill(
                text = occupancyText,
                containerColor = if (summary.vacantUnits > 0) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else if (summary.totalUnits > 0) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (summary.vacantUnits > 0) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else if (summary.totalUnits > 0) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = stringResource(
                    R.string.property_monthly_expected_fmt,
                    CurrencyFormat.formatCents(summary.expectedMonthlyRentCents),
                ),
                style = LedgerNumberMediumStyle,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
