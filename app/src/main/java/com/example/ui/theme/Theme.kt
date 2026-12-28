package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

private val LightLedgerColorScheme = lightColorScheme(
    primary = DeepEmeraldLight,
    onPrimary = IvoryPaperLight,
    primaryContainer = SoftSageContainerLight,
    onPrimaryContainer = OnSageContainerLight,
    secondary = BurnishedAmberLight,
    onSecondary = IvoryPaperLight,
    secondaryContainer = WarmParchmentContainerLight,
    onSecondaryContainer = OnParchmentContainerLight,
    tertiary = SlatePineLight,
    onTertiary = IvoryPaperLight,
    tertiaryContainer = MistPineContainerLight,
    onTertiaryContainer = OnMistPineLight,
    error = TerracottaClayLight,
    onError = IvoryPaperLight,
    errorContainer = BlushContainerLight,
    onErrorContainer = OnBlushContainerLight,
    background = StoneCanvasLight,
    onBackground = CharcoalInkLight,
    surface = StoneCanvasLight,
    onSurface = CharcoalInkLight,
    surfaceVariant = StoneVariantLight,
    onSurfaceVariant = StoneGreyInkLight,
    surfaceContainerLowest = IvoryPaperLight,
    surfaceContainerLow = IvoryPaperLight,
    surfaceContainer = StoneSurfaceLight,
    surfaceContainerHigh = LimestoneHighLight,
    surfaceContainerHighest = LimestoneHighestLight,
    outline = MutedOutlineLight,
    outlineVariant = HairlineOutlineLight,
)

private val DarkLedgerColorScheme = darkColorScheme(
    primary = MintEmeraldDark,
    onPrimary = OnMintDark,
    primaryContainer = ForestContainerDark,
    onPrimaryContainer = OnForestContainerDark,
    secondary = BurnishedGoldDark,
    onSecondary = OnGoldDark,
    secondaryContainer = BronzeContainerDark,
    onSecondaryContainer = OnBronzeContainerDark,
    tertiary = SeafoamPineDark,
    onTertiary = OnSeafoamDark,
    tertiaryContainer = DeepPineContainerDark,
    onTertiaryContainer = OnDeepPineDark,
    error = CoralClayDark,
    onError = OnCoralDark,
    errorContainer = ClayContainerDark,
    onErrorContainer = OnClayContainerDark,
    background = PineSlateDark,
    onBackground = WarmIvoryInkDark,
    surface = PineSlateDark,
    onSurface = WarmIvoryInkDark,
    surfaceVariant = PineVariantDark,
    onSurfaceVariant = MutedStoneInkDark,
    surfaceContainerLowest = PineSlateDark,
    surfaceContainerLow = ObsidianLeafDark,
    surfaceContainer = PineSurfaceDark,
    surfaceContainerHigh = PineHighDark,
    surfaceContainerHighest = PineHighestDark,
    outline = MutedOutlineDark,
    outlineVariant = HairlineOutlineDark,
)

val RentLedgerExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun resolveDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RentLedgerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = resolveDarkTheme(themeMode)
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkLedgerColorScheme
        else -> LightLedgerColorScheme
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = RentLedgerTypography,
        shapes = RentLedgerExpressiveShapes,
        content = content,
    )
}
