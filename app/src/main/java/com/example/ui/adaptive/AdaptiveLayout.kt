package com.example.ui.adaptive

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.LedgerDate

/**
 * Window width size classes aligned with official Android Material 3 adaptive breakpoints:
 * - COMPACT:  width < 600dp (portrait phones, narrow split-screen)
 * - MEDIUM:   600dp <= width < 840dp (portrait tablets, unfolded inner foldables)
 * - EXPANDED: 840dp <= width < 1200dp (landscape tablets, wide foldables)
 * - LARGE:    width >= 1200dp (large tablets, ChromeOS / desktop windows)
 */
enum class WidthSizeClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
    LARGE,
}

/**
 * Window height size classes aligned with official Android adaptive breakpoints:
 * - COMPACT:  height < 480dp (landscape phones, compact multi-window)
 * - MEDIUM:   480dp <= height < 900dp (portrait phones, landscape tablets)
 * - EXPANDED: height >= 900dp (portrait tablets, desktop)
 */
enum class HeightSizeClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

enum class AdaptiveNavType {
    BOTTOM_BAR,
    RAIL,
    PERMANENT_DRAWER,
}

@Immutable
data class AdaptiveLayoutInfo(
    val widthClass: WidthSizeClass = WidthSizeClass.COMPACT,
    val heightClass: HeightSizeClass = HeightSizeClass.MEDIUM,
    val navType: AdaptiveNavType = AdaptiveNavType.BOTTOM_BAR,
    val supportsListDetail: Boolean = false,
    val supportsTwoColumnBento: Boolean = false,
    val horizontalPadding: Dp = 16.dp,
    val gridSpacing: Dp = 14.dp,
    val contentMaxWidth: Dp = 1280.dp,
) {
    companion object {
        fun fromDimensions(widthDp: Dp, heightDp: Dp): AdaptiveLayoutInfo {
            val widthClass = when {
                widthDp < 600.dp -> WidthSizeClass.COMPACT
                widthDp < 840.dp -> WidthSizeClass.MEDIUM
                widthDp < 1200.dp -> WidthSizeClass.EXPANDED
                else -> WidthSizeClass.LARGE
            }
            val heightClass = when {
                heightDp < 480.dp -> HeightSizeClass.COMPACT
                heightDp < 900.dp -> HeightSizeClass.MEDIUM
                else -> HeightSizeClass.EXPANDED
            }
            // Prefer NavigationRail on compact-height landscape phones to preserve vertical space,
            // NavigationRail on Medium/Expanded, and PermanentDrawer on Large/Desktop windows.
            val navType = when {
                widthClass == WidthSizeClass.LARGE && heightClass != HeightSizeClass.COMPACT ->
                    AdaptiveNavType.PERMANENT_DRAWER
                widthClass >= WidthSizeClass.MEDIUM || heightClass == HeightSizeClass.COMPACT ->
                    AdaptiveNavType.RAIL
                else -> AdaptiveNavType.BOTTOM_BAR
            }
            // Official Android guidance: avoid two-pane list-detail when height is compact.
            val supportsListDetail =
                widthClass >= WidthSizeClass.EXPANDED && heightClass != HeightSizeClass.COMPACT
            val supportsTwoColumnBento = widthClass >= WidthSizeClass.EXPANDED
            val horizontalPadding = when (widthClass) {
                WidthSizeClass.COMPACT -> 16.dp
                WidthSizeClass.MEDIUM -> 24.dp
                WidthSizeClass.EXPANDED, WidthSizeClass.LARGE -> 28.dp
            }
            val gridSpacing = when (widthClass) {
                WidthSizeClass.COMPACT -> 14.dp
                WidthSizeClass.MEDIUM -> 16.dp
                WidthSizeClass.EXPANDED, WidthSizeClass.LARGE -> 20.dp
            }
            return AdaptiveLayoutInfo(
                widthClass = widthClass,
                heightClass = heightClass,
                navType = navType,
                supportsListDetail = supportsListDetail,
                supportsTwoColumnBento = supportsTwoColumnBento,
                horizontalPadding = horizontalPadding,
                gridSpacing = gridSpacing,
            )
        }
    }
}

val LocalAdaptiveLayoutInfo = compositionLocalOf { AdaptiveLayoutInfo() }

@Composable
fun ProvideAdaptiveLayoutInfo(
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val adaptiveInfo = AdaptiveLayoutInfo.fromDimensions(
            widthDp = maxWidth,
            heightDp = maxHeight,
        )
        CompositionLocalProvider(LocalAdaptiveLayoutInfo provides adaptiveInfo) {
            content()
        }
    }
}

/**
 * Combines Scaffold edge-to-edge innerPadding with screen-specific content padding so
 * scrollable lists draw smoothly behind translucent system bars without clipping.
 */
@Composable
fun PaddingValues.addContentPadding(
    horizontal: Dp = 0.dp,
    top: Dp = 0.dp,
    bottom: Dp = 0.dp,
): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(layoutDirection) + horizontal,
        end = calculateEndPadding(layoutDirection) + horizontal,
        top = calculateTopPadding() + top,
        bottom = calculateBottomPadding() + bottom,
    )
}

val LedgerDateSaver: Saver<LedgerDate, Long> = Saver(
    save = { it.toEpochDay() },
    restore = { LedgerDate.fromEpochDay(it) },
)
