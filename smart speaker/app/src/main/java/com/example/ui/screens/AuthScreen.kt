package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.onGoogleSignInClicked
import com.example.model.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.expressiveBreath
import com.example.ui.theme.expressiveFloatBob
import com.example.ui.theme.expressivePressScale
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class AuthMode {
    LOGIN,
    SIGN_UP
}

@Composable
fun AuthScreen(
    language: AppLanguage = AppLanguage.BENGALI,
    onToggleLanguage: (() -> Unit)? = null,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var activeLang by remember(language) { mutableStateOf(language) }
    val strings = stringsFor(activeLang)

    var authMode by remember { mutableStateOf(AuthMode.LOGIN) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    val cardCornerRadius by animateDpAsState(
        targetValue = if (authMode == AuthMode.LOGIN) 28.dp else 34.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f),
        label = "authCardRadius"
    )

    val cardAccentBorderColor by animateColorAsState(
        targetValue = if (authMode == AuthMode.LOGIN) {
            MaterialTheme.colorScheme.outlineVariant
        } else {
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
        },
        animationSpec = tween(320),
        label = "authCardBorderColor"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Spotify-inspired organic Light-Mode atmospheric aurora mesh background
        AuthAtmosphericBackdrop(
            authMode = authMode,
            isLoading = isLoading,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AuthTopHeader(
                    appTitle = strings.appTitle,
                    activeLang = activeLang,
                    onToggleLanguage = {
                        activeLang = if (activeLang == AppLanguage.BENGALI) {
                            AppLanguage.ENGLISH
                        } else {
                            AppLanguage.BENGALI
                        }
                        onToggleLanguage?.invoke()
                    }
                )

                // Spotify-like expressive segmented Login / Sign Up switcher
                AuthModeSegmentedPill(
                    selectedMode = authMode,
                    loginLabel = strings.authLoginTab,
                    signUpLabel = strings.authSignUpTab,
                    onSelectMode = { target ->
                        if (authMode != target) {
                            errorMessage = null
                            authMode = target
                        }
                    }
                )

                Surface(
                    shape = RoundedCornerShape(cardCornerRadius),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, cardAccentBorderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Kinetic Spotify-inspired Sonic Orb + Live Equalizer Bars
                        SpotifyStyleHeroEmblem(
                            authMode = authMode,
                            isLoading = isLoading
                        )

                        // Directional fluid page transition between Login and Sign Up
                        AnimatedContent(
                            targetState = authMode,
                            transitionSpec = {
                                val movingToSignUp = targetState == AuthMode.SIGN_UP
                                val slideDirection = if (movingToSignUp) 1 else -1
                                val enter = slideInHorizontally(
                                    animationSpec = tween(
                                        durationMillis = 360,
                                        easing = ExpressiveMotion.EmphasizedEasing
                                    ),
                                    initialOffsetX = { fullWidth -> slideDirection * (fullWidth / 3) }
                                ) + fadeIn(
                                    animationSpec = tween(280)
                                ) + scaleIn(
                                    initialScale = 0.95f,
                                    animationSpec = ExpressiveMotion.SpatialDefault
                                )
                                val exit = slideOutHorizontally(
                                    animationSpec = tween(
                                        durationMillis = 240,
                                        easing = ExpressiveMotion.EmphasizedEasing
                                    ),
                                    targetOffsetX = { fullWidth -> -slideDirection * (fullWidth / 3) }
                                ) + fadeOut(
                                    animationSpec = tween(180)
                                ) + scaleOut(
                                    targetScale = 0.96f,
                                    animationSpec = tween(180)
                                )
                                ContentTransform(enter, exit)
                            },
                            label = "authPageContent"
                        ) { mode ->
                            AuthModePageContent(
                                mode = mode,
                                strings = strings
                            )
                        }

                        AnimatedVisibility(
                            visible = errorMessage != null,
                            enter = fadeIn() + expandVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec),
                            exit = fadeOut() + shrinkVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec)
                        ) {
                            errorMessage?.let { msg ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_error_banner")
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }

                        ExpressiveAuthPrimaryButton(
                            authMode = authMode,
                            isLoading = isLoading,
                            strings = strings,
                            onClick = {
                                errorMessage = null
                                isLoading = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isLoading = false
                                    }
                                )
                            }
                        )
                    }
                }

                // Bottom quick switcher prompt (Spotify-style)
                val switchInteraction = remember { MutableInteractionSource() }
                TextButton(
                    onClick = {
                        errorMessage = null
                        authMode = if (authMode == AuthMode.LOGIN) AuthMode.SIGN_UP else AuthMode.LOGIN
                    },
                    interactionSource = switchInteraction,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .expressivePressScale(switchInteraction, pressedScale = 0.95f)
                        .testTag("auth_mode_switch_link")
                ) {
                    AnimatedContent(
                        targetState = authMode,
                        transitionSpec = {
                            (fadeIn(tween(240)) + scaleIn(
                                initialScale = 0.94f,
                                animationSpec = ExpressiveMotion.SpatialFast
                            )) togetherWith (fadeOut(tween(160)) + scaleOut(targetScale = 0.95f))
                        },
                        label = "authSwitchPrompt"
                    ) { mode ->
                        Text(
                            text = if (mode == AuthMode.LOGIN) {
                                strings.authSwitchToSignUpPrompt
                            } else {
                                strings.authSwitchToLoginPrompt
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (mode == AuthMode.LOGIN) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthTopHeader(
    appTitle: String,
    activeLang: AppLanguage,
    onToggleLanguage: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .size(40.dp)
                    .expressiveBreath(
                        active = true,
                        minScale = 0.97f,
                        maxScale = 1.04f,
                        durationMillis = 2000
                    )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Speaker,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Text(
                text = appTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        val langInteraction = remember { MutableInteractionSource() }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .expressivePressScale(langInteraction, pressedScale = 0.92f)
                .clip(CircleShape)
                .clickable(
                    interactionSource = langInteraction,
                    indication = ripple(color = MaterialTheme.colorScheme.primary),
                    onClick = onToggleLanguage
                )
                .testTag("auth_language_toggle")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = "Switch language",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                AnimatedContent(
                    targetState = activeLang,
                    transitionSpec = {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.88f)) togetherWith
                            (fadeOut(tween(140)) + scaleOut(targetScale = 0.90f))
                    },
                    label = "langLabel"
                ) { lang ->
                    Text(
                        text = if (lang == AppLanguage.BENGALI) "EN" else "বাংলা",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthAtmosphericBackdrop(
    authMode: AuthMode,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryGlow = MaterialTheme.colorScheme.primaryContainer
    val tertiaryGlow = MaterialTheme.colorScheme.tertiaryContainer
    val secondaryGlow = MaterialTheme.colorScheme.secondaryContainer

    val transition = rememberInfiniteTransition(label = "authAurora")
    val driftPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auroraDrift"
    )

    val modeShift by animateFloatAsState(
        targetValue = if (authMode == AuthMode.LOGIN) 0f else 1f,
        animationSpec = ExpressiveMotion.SpatialSlow,
        label = "auroraModeShift"
    )
    val energyBoost by animateFloatAsState(
        targetValue = if (isLoading) 1.35f else 1f,
        animationSpec = ExpressiveMotion.EffectsDefault,
        label = "auroraEnergy"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val oscX = sin(driftPhase.toDouble()).toFloat()
        val oscY = sin((driftPhase + 1.57f).toDouble()).toFloat()

        // Primary cyan bloom drifts smoothly across top region when switching Login <-> Sign Up
        val primaryCenter = Offset(
            x = w * (0.22f + 0.52f * modeShift + 0.06f * oscX),
            y = h * (0.18f + 0.04f * oscY)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryGlow.copy(alpha = (0.58f * energyBoost).coerceAtMost(0.78f)),
                    primaryGlow.copy(alpha = 0f)
                ),
                center = primaryCenter,
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = primaryCenter
        )

        // Emerald bloom counter-balances on the opposite side
        val tertiaryCenter = Offset(
            x = w * (0.82f - 0.56f * modeShift - 0.05f * oscX),
            y = h * (0.36f - 0.05f * oscY)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    tertiaryGlow.copy(alpha = 0.52f),
                    tertiaryGlow.copy(alpha = 0f)
                ),
                center = tertiaryCenter,
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = tertiaryCenter
        )

        // Warm amber acoustic accent near the bottom CTA area
        val secondaryCenter = Offset(
            x = w * (0.50f + 0.14f * oscX),
            y = h * (0.86f + 0.04f * oscY)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryGlow.copy(alpha = 0.42f),
                    secondaryGlow.copy(alpha = 0f)
                ),
                center = secondaryCenter,
                radius = w * 0.75f
            ),
            radius = w * 0.75f,
            center = secondaryCenter
        )
    }
}

@Composable
private fun AuthModeSegmentedPill(
    selectedMode: AuthMode,
    loginLabel: String,
    signUpLabel: String,
    onSelectMode: (AuthMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .height(48.dp)
        ) {
            val segmentWidth: Dp = maxWidth / 2
            val indicatorOffset by animateDpAsState(
                targetValue = if (selectedMode == AuthMode.LOGIN) 0.dp else segmentWidth,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
                label = "authTabPillOffset"
            )
            val indicatorColor by animateColorAsState(
                targetValue = if (selectedMode == AuthMode.LOGIN) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.tertiary
                },
                animationSpec = tween(280),
                label = "authTabPillColor"
            )

            // Sliding expressive capsule
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = indicatorColor,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
            ) {}

            Row(modifier = Modifier.fillMaxSize()) {
                AuthSegmentTabItem(
                    label = loginLabel,
                    selected = selectedMode == AuthMode.LOGIN,
                    testTagName = "auth_tab_login",
                    onClick = { onSelectMode(AuthMode.LOGIN) },
                    modifier = Modifier.weight(1f)
                )
                AuthSegmentTabItem(
                    label = signUpLabel,
                    selected = selectedMode == AuthMode.SIGN_UP,
                    testTagName = "auth_tab_signup",
                    onClick = { onSelectMode(AuthMode.SIGN_UP) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AuthSegmentTabItem(
    label: String,
    selected: Boolean,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(220),
        label = "segmentTextColor"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .minimumInteractiveComponentSize()
            .expressivePressScale(interaction, pressedScale = 0.95f)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = MaterialTheme.colorScheme.primary),
                onClick = onClick
            )
            .testTag(testTagName),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = textColor
        )
    }
}

@Composable
private fun SpotifyStyleHeroEmblem(
    authMode: AuthMode,
    isLoading: Boolean
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer

    val infiniteTransition = rememberInfiniteTransition(label = "spotifySonicOrb")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isLoading) 1200 else 2200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "eqWavePhase"
    )
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "acousticPulse"
    )
    val orbitRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitRotation"
    )

    val activeAccent by animateColorAsState(
        targetValue = if (authMode == AuthMode.LOGIN) primaryColor else tertiaryColor,
        animationSpec = tween(320),
        label = "heroAccent"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left animated soundwave bars
        SoundwaveBarsCanvas(
            phase = wavePhase,
            mirror = true,
            primaryColor = activeAccent,
            secondaryColor = secondaryColor,
            modifier = Modifier
                .width(68.dp)
                .height(48.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        // Central sonic orb with expanding ripples & rotating orbital halo
        Box(
            modifier = Modifier.size(86.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = orbitRotation }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f

                // Outer expanding acoustic ripple 1
                val r1 = maxR * (0.64f + 0.36f * pulseRadius)
                drawCircle(
                    color = activeAccent.copy(alpha = (1f - pulseRadius) * 0.28f),
                    radius = r1,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                // Secondary phase-shifted ripple 2
                val p2 = (pulseRadius + 0.5f) % 1f
                val r2 = maxR * (0.64f + 0.36f * p2)
                drawCircle(
                    color = secondaryColor.copy(alpha = (1f - p2) * 0.20f),
                    radius = r2,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Dashed rotating orbit ring
                drawCircle(
                    color = activeAccent.copy(alpha = 0.28f),
                    radius = maxR * 0.84f,
                    center = center,
                    style = Stroke(
                        width = 1.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    )
                )
            }

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .expressiveBreath(
                        active = true,
                        minScale = 0.96f,
                        maxScale = 1.06f,
                        durationMillis = 1500
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = if (authMode == AuthMode.LOGIN) {
                                listOf(primaryContainer, tertiaryContainer.copy(alpha = 0.72f))
                            } else {
                                listOf(tertiaryContainer, primaryContainer.copy(alpha = 0.78f))
                            }
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = authMode,
                    transitionSpec = {
                        (scaleIn(
                            initialScale = 0.65f,
                            animationSpec = ExpressiveMotion.SpatialFast
                        ) + fadeIn(tween(220))) togetherWith
                            (scaleOut(targetScale = 0.70f) + fadeOut(tween(140)))
                    },
                    label = "heroOrbIcon"
                ) { mode ->
                    Icon(
                        imageVector = if (mode == AuthMode.LOGIN) {
                            Icons.Rounded.CloudDone
                        } else {
                            Icons.Rounded.AutoAwesome
                        },
                        contentDescription = null,
                        tint = activeAccent,
                        modifier = Modifier
                            .size(32.dp)
                            .expressiveFloatBob(
                                active = true,
                                amplitudeDp = 2.5f,
                                durationMillis = 1800
                            )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Right animated soundwave bars
        SoundwaveBarsCanvas(
            phase = wavePhase + 0.7f,
            mirror = false,
            primaryColor = activeAccent,
            secondaryColor = secondaryColor,
            modifier = Modifier
                .width(68.dp)
                .height(48.dp)
        )
    }
}

@Composable
private fun SoundwaveBarsCanvas(
    phase: Float,
    mirror: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barCount = 5
        val spacing = size.width / (barCount * 2f - 1f)
        val barWidth = spacing * 0.95f
        val maxHeight = size.height

        for (i in 0 until barCount) {
            val idx = if (mirror) (barCount - 1 - i) else i
            val harmonic = sin((phase + idx * 0.95f).toDouble()).toFloat()
            val normalized = 0.28f + 0.72f * abs(harmonic)
            val envelope = 1f - (idx * 0.10f)
            val barH = (maxHeight * normalized * envelope).coerceAtLeast(barWidth)
            val x = i * (barWidth + spacing)
            val y = (maxHeight - barH) / 2f
            val color = if (idx % 2 == 0) primaryColor else secondaryColor.copy(alpha = 0.85f)

            drawRoundRect(
                color = color.copy(alpha = 0.82f),
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun AuthModePageContent(
    mode: AuthMode,
    strings: AppStrings
) {
    val isLogin = mode == AuthMode.LOGIN
    val title = if (isLogin) strings.authHeroTitle else strings.authSignUpHeroTitle
    val subtitle = if (isLogin) strings.authHeroSubtitle else strings.authSignUpHeroSubtitle
    val features = if (isLogin) {
        listOf(
            Icons.Rounded.Speaker to strings.authFeatureCloudProfiles,
            Icons.Rounded.Devices to strings.authFeatureCrossDevice,
            Icons.Rounded.Lock to strings.authFeaturePrivateSync
        )
    } else {
        listOf(
            Icons.Rounded.GraphicEq to strings.authSignUpFeatureAutoEq,
            Icons.Rounded.Shield to strings.authSignUpFeatureLimiter,
            Icons.Rounded.CloudDone to strings.authSignUpFeatureCloudBackup
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(2.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            features.forEachIndexed { index, (icon, text) ->
                AuthFeatureRow(
                    icon = icon,
                    text = text,
                    accentTint = if (isLogin) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    },
                    staggerIndex = index
                )
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    text: String,
    accentTint: Color,
    staggerIndex: Int
) {
    val anim = remember(staggerIndex, text) { Animatable(0f) }
    LaunchedEffect(staggerIndex, text) {
        delay(staggerIndex * 55L)
        anim.animateTo(
            targetValue = 1f,
            animationSpec = ExpressiveMotion.SpatialDefault
        )
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = anim.value.coerceIn(0f, 1f)
                alpha = p
                translationY = (1f - anim.value) * 16.dp.toPx()
                val scale = 0.95f + 0.05f * anim.value
                scaleX = scale
                scaleY = scale
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accentTint.copy(alpha = 0.12f),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentTint,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ExpressiveAuthPrimaryButton(
    authMode: AuthMode,
    isLoading: Boolean,
    strings: AppStrings,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()

    val buttonCorner by animateDpAsState(
        targetValue = if (isPressed || isLoading) 16.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 550f),
        label = "authButtonRadius"
    )
    val buttonColor by animateColorAsState(
        targetValue = if (authMode == AuthMode.LOGIN) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.tertiary
        },
        animationSpec = tween(260),
        label = "authButtonColor"
    )

    Button(
        onClick = onClick,
        enabled = !isLoading,
        interactionSource = interaction,
        shape = RoundedCornerShape(buttonCorner),
        colors = ButtonDefaults.buttonColors(
            containerColor = buttonColor,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = buttonColor.copy(alpha = 0.85f),
            disabledContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .expressivePressScale(interaction, pressedScale = 0.96f)
            .testTag("google_sign_in_button")
    ) {
        AnimatedContent(
            targetState = Pair(isLoading, authMode),
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(
                    initialScale = 0.92f,
                    animationSpec = ExpressiveMotion.SpatialFast
                )) togetherWith (fadeOut(tween(150)) + scaleOut(targetScale = 0.94f))
            },
            label = "authButtonContent"
        ) { (loading, mode) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.4.dp
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = strings.signingInLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = if (mode == AuthMode.LOGIN) {
                            strings.signInWithGoogle
                        } else {
                            strings.signUpWithGoogle
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
