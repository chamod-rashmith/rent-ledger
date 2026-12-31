package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.ui.adaptive.HeightSizeClass
import com.example.ui.adaptive.LocalAdaptiveLayoutInfo
import com.example.ui.adaptive.WidthSizeClass
import com.example.ui.components.ExpressiveBadgeShape
import com.example.ui.components.ExpressiveIconBadge

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adaptive = LocalAdaptiveLayoutInfo.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isSigningIn by remember { mutableStateOf(false) }
    var isCheckingSession by remember { mutableStateOf(true) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ledger_hero_1798332260740)
    } else {
        null
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingSession = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingSession = false
            },
            scope = scope,
        )
    }

    val useTwoPane = adaptive.widthClass >= WidthSizeClass.MEDIUM ||
        adaptive.heightClass == HeightSizeClass.COMPACT

    val triggerGoogleSignIn: () -> Unit = {
        errorMessage = null
        isSigningIn = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isSigningIn = false
                onAuthSuccess()
            },
            onAuthError = { message ->
                isSigningIn = false
                errorMessage = message
            },
            scope = scope,
            onAuthCancelled = {
                isSigningIn = false
            },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            if (useTwoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 980.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = adaptive.horizontalPadding, vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AuthHeroCard(
                        previewPainter = previewPainter,
                        heroHeight = if (adaptive.heightClass == HeightSizeClass.COMPACT) 248.dp else 360.dp,
                        modifier = Modifier.weight(0.95f),
                    )
                    Column(
                        modifier = Modifier.weight(1.05f),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        AuthSignInContent(
                            isSigningIn = isSigningIn,
                            isCheckingSession = isCheckingSession,
                            errorMessage = errorMessage,
                            textAlign = TextAlign.Start,
                            onSignInClick = triggerGoogleSignIn,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AuthHeroCard(
                        previewPainter = previewPainter,
                        heroHeight = 200.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    AuthSignInContent(
                        isSigningIn = isSigningIn,
                        isCheckingSession = isCheckingSession,
                        errorMessage = errorMessage,
                        textAlign = TextAlign.Center,
                        onSignInClick = triggerGoogleSignIn,
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthHeroCard(
    previewPainter: Painter?,
    heroHeight: Dp,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight),
        ) {
            AsyncImage(
                model = R.drawable.img_ledger_hero_1798332260740,
                contentDescription = stringResource(R.string.cd_hero_banner),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            val surfaceBase = MaterialTheme.colorScheme.surfaceContainerLow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val scrimBrush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to surfaceBase.copy(alpha = 0.72f),
                            1.0f to surfaceBase,
                        )
                        onDrawBehind {
                            drawRect(brush = scrimBrush)
                        }
                    },
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(20.dp),
            ) {
                Text(
                    text = stringResource(R.string.overview_subtitle).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AuthSignInContent(
    isSigningIn: Boolean,
    isCheckingSession: Boolean,
    errorMessage: String?,
    textAlign: TextAlign,
    onSignInClick: () -> Unit,
) {
    Text(
        text = stringResource(R.string.auth_welcome_title),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = textAlign,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.auth_welcome_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = textAlign,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(modifier = Modifier.height(20.dp))

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AuthFeatureRow(
                icon = Icons.Outlined.CloudDone,
                badgeShape = ExpressiveBadgeShape.CLOVER_4,
                title = stringResource(R.string.auth_feature_sync_title),
                body = stringResource(R.string.auth_feature_sync_body),
            )
            AuthFeatureRow(
                icon = Icons.Outlined.OfflinePin,
                badgeShape = ExpressiveBadgeShape.SUNNY,
                title = stringResource(R.string.auth_feature_offline_title),
                body = stringResource(R.string.auth_feature_offline_body),
            )
            AuthFeatureRow(
                icon = Icons.Outlined.Lock,
                badgeShape = ExpressiveBadgeShape.COOKIE_9,
                title = stringResource(R.string.auth_feature_private_title),
                body = stringResource(R.string.auth_feature_private_body),
            )
        }
    }

    if (errorMessage != null) {
        Spacer(modifier = Modifier.height(16.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_error_banner"),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(22.dp))

    Button(
        onClick = onSignInClick,
        enabled = !isSigningIn && !isCheckingSession,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("google_sign_in_button"),
    ) {
        if (isSigningIn || isCheckingSession) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(
                    if (isCheckingSession) R.string.auth_checking_session
                    else R.string.auth_signing_in
                ),
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Login,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(stringResource(R.string.auth_sign_in_google))
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    badgeShape: ExpressiveBadgeShape,
    title: String,
    body: String,
) {
    Row(verticalAlignment = Alignment.Top) {
        ExpressiveIconBadge(
            icon = icon,
            badgeShape = badgeShape,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
            size = 44.dp,
            iconSize = 21.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
