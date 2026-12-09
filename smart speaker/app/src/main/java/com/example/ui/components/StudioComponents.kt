package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioFxState
import com.example.model.AutoAppliedBanner
import com.example.model.BluetoothDeviceUiState
import com.example.model.DeviceAudioProfile
import com.example.model.EqBandInfo
import com.example.model.VisualizerStyle
import com.example.model.VisualizerUiState
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveRollingText
import com.example.ui.theme.expressiveBreath
import com.example.ui.theme.expressiveFloatBob
import com.example.ui.theme.expressivePressScale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    accentBorder: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val animatedBorderColor by animateColorAsState(
        targetValue = accentBorder?.copy(alpha = 0.62f) ?: MaterialTheme.colorScheme.outline,
        animationSpec = spring(stiffness = 520f),
        label = "cardBorderColor"
    )
    val animatedContainerColor by animateColorAsState(
        targetValue = if (accentBorder != null) {
            lerp(MaterialTheme.colorScheme.surface, accentBorder, 0.045f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = spring(stiffness = 480f),
        label = "cardBgColor"
    )
    val animatedShadow by animateDpAsState(
        targetValue = if (accentBorder != null) 4.dp else 2.dp,
        animationSpec = spring(stiffness = 480f),
        label = "cardShadow"
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = ExpressiveMotion.SizeSpatialSpec),
        shape = MaterialTheme.shapes.large,
        color = animatedContainerColor,
        tonalElevation = if (accentBorder != null) 2.dp else 0.dp,
        shadowElevation = animatedShadow,
        border = BorderStroke(
            width = if (accentBorder != null) 1.35.dp else 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    animatedBorderColor,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            content = content
        )
    }
}

@Composable
fun LiveSpectrumBars(
    isActive: Boolean,
    energy: Float,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "spectrum")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spectrumPhase"
    )

    val animatedEnergy by animateFloatAsState(
        targetValue = if (isActive) energy.coerceIn(0.25f, 1f) else 0.12f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "spectrumEnergy"
    )

    Canvas(modifier = modifier.size(width = 36.dp, height = 22.dp)) {
        val barCount = 5
        val spacing = 3.dp.toPx()
        val barWidth = (size.width - spacing * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val wave = if (isActive) {
                0.35f + 0.65f * ((kotlin.math.sin(phase + i * 1.15f) + 1f) / 2f)
            } else {
                0.18f
            }
            val barH = (size.height * wave * animatedEnergy).coerceAtLeast(3.dp.toPx())
            drawRoundRect(
                color = if (isActive) color else color.copy(alpha = 0.35f),
                topLeft = Offset(i * (barWidth + spacing), size.height - barH),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun ArcGaugeDial(
    progress: Float,
    accentColor: Color,
    size: Dp = 84.dp,
    strokeWidth: Dp = 7.dp,
    centerContent: @Composable () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = ExpressiveMotion.SpatialDefault,
        label = "arcProgress"
    )
    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = spring(stiffness = 600f),
        label = "arcAccent"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val pulseTransition = rememberInfiniteTransition(label = "arcTipPulse")
    val tipPulse by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arcTipScale"
    )

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val startAngle = 135f
            val totalSweep = 270f
            val centerPt = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = arcSize.width / 2f

            // Subtle radial tick marks around the dial
            val tickCount = 14
            for (t in 0..tickCount) {
                val frac = t.toFloat() / tickCount
                val angleRad = Math.toRadians((startAngle + totalSweep * frac).toDouble())
                val innerR = radius - strokePx * 0.92f
                val outerR = radius - strokePx * 0.58f
                val tickActive = frac <= animatedProgress
                drawLine(
                    color = if (tickActive) animatedAccent.copy(alpha = 0.45f)
                    else trackColor.copy(alpha = 0.55f),
                    start = Offset(
                        centerPt.x + (innerR * cos(angleRad)).toFloat(),
                        centerPt.y + (innerR * sin(angleRad)).toFloat()
                    ),
                    end = Offset(
                        centerPt.x + (outerR * cos(angleRad)).toFloat(),
                        centerPt.y + (outerR * sin(angleRad)).toFloat()
                    ),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            if (animatedProgress > 0.01f) {
                val sweep = totalSweep * animatedProgress
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(animatedAccent.copy(alpha = 0.52f), animatedAccent, animatedAccent)
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Expressive animated pulsing tip halo dot at the active arc endpoint
                val endRad = Math.toRadians((startAngle + sweep).toDouble())
                val cx = centerPt.x + (radius * cos(endRad)).toFloat()
                val cy = centerPt.y + (radius * sin(endRad)).toFloat()
                drawCircle(
                    color = animatedAccent.copy(alpha = 0.22f),
                    radius = strokePx * 0.95f * tipPulse,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = animatedAccent,
                    radius = strokePx * 0.42f,
                    center = Offset(cx, cy)
                )
            }
        }
        centerContent()
    }
}

@Composable
fun BluetoothHeroCard(
    state: BluetoothDeviceUiState,
    isAudioPlaying: Boolean,
    audioPulse: Float,
    strings: AppStrings,
    onRequestPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "btPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val haloProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "btHaloSweep"
    )

    val statusColor by animateColorAsState(
        targetValue = when {
            state.isConnected -> MaterialTheme.colorScheme.tertiary
            state.isBluetoothEnabled -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.error
        },
        animationSpec = tween(300),
        label = "btStatusColor"
    )
    val heroScrimColor = MaterialTheme.colorScheme.surface

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 3.dp,
        border = BorderStroke(
            1.25.dp,
            if (state.isConnected) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.50f)
            else MaterialTheme.colorScheme.outline
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_speaker_hero),
                contentDescription = stringResource(id = R.string.hero_speaker_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(if (state.isConnected) 0.28f else 0.16f)
            )

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                heroScrimColor.copy(alpha = 0.96f),
                                heroScrimColor.copy(alpha = 0.86f),
                                heroScrimColor.copy(alpha = 0.58f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .expressiveBreath(
                                        active = state.isConnected || isAudioPlaying,
                                        minScale = 0.85f,
                                        maxScale = 1.35f,
                                        durationMillis = 900
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        if (state.isConnected) statusColor.copy(alpha = pulseAlpha)
                                        else statusColor
                                    )
                            )
                            Text(
                                text = when {
                                    state.isConnected -> strings.bluetoothConnected
                                    state.isBluetoothEnabled -> strings.bluetoothDisconnected
                                    else -> strings.bluetoothOff
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveSpectrumBars(
                            isActive = isAudioPlaying,
                            energy = audioPulse.coerceAtLeast(0.55f),
                            color = if (state.isConnected) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.primary
                        )

                        val battery = state.batteryPercent
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        battery == null -> Icons.Rounded.BatteryStd
                                        battery >= 80 -> Icons.Rounded.BatteryFull
                                        else -> Icons.Rounded.BatteryChargingFull
                                    },
                                    contentDescription = strings.batteryLabel,
                                    tint = when {
                                        battery == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                        battery <= 20 -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.tertiary
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (battery != null) "$battery%" else strings.batteryUnsupported,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (battery != null) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val badgeCorner by animateDpAsState(
                        targetValue = if (state.isConnected) 28.dp else 18.dp,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
                        label = "btHeroBadgeCorner"
                    )
                    Box(
                        modifier = Modifier.size(66.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isConnected || state.isBluetoothEnabled) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val ringBaseColor = statusColor
                                val rings = if (state.isConnected) 2 else 1
                                for (r in 0 until rings) {
                                    val p = (haloProgress + r * 0.5f) % 1f
                                    val radius = (size.minDimension / 2f) * (0.72f + 0.34f * p)
                                    drawCircle(
                                        color = ringBaseColor.copy(alpha = (1f - p) * if (state.isConnected) 0.42f else 0.22f),
                                        radius = radius,
                                        style = Stroke(width = 1.8.dp.toPx())
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(badgeCorner),
                            color = if (state.isConnected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.25.dp,
                                if (state.isConnected) MaterialTheme.colorScheme.primary.copy(alpha = 0.58f)
                                else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .size(56.dp)
                                .expressiveBreath(
                                    active = state.isConnected || isAudioPlaying,
                                    minScale = 0.96f,
                                    maxScale = 1.04f,
                                    durationMillis = 1200
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        state.isConnected -> Icons.Rounded.BluetoothAudio
                                        state.isBluetoothEnabled -> Icons.Rounded.Speaker
                                        else -> Icons.Rounded.BluetoothDisabled
                                    },
                                    contentDescription = strings.bluetoothSpeakerType,
                                    tint = if (state.isConnected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.connectedDeviceName ?: strings.noSpeakerConnected,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = when {
                                state.isConnected && state.deviceTypeLabel.isNotBlank() -> state.deviceTypeLabel
                                state.isConnected -> strings.bluetoothSpeakerType
                                else -> strings.connectHint
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (state.pairedDevices.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.pairedDevicesTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.pairedDevices.forEach { dev ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (dev.isConnected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (dev.isConnected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier.clickable { onOpenBluetoothSettings() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Headphones,
                                            contentDescription = dev.name,
                                            tint = if (dev.isConnected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = buildString {
                                                append(dev.name)
                                                if (dev.batteryPercent != null) {
                                                    append(" · ${dev.batteryPercent}%")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (dev.isConnected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!state.hasBluetoothPermission) {
                        Button(
                            onClick = onRequestPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("grant_bt_permission_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.grantBtPermission,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (!state.isBluetoothEnabled) {
                        Button(
                            onClick = onEnableBluetooth,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("enable_bt_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bluetooth,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.turnOnBluetooth,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenBluetoothSettings,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("open_bt_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.openBtSettings,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FrequencyCurveCanvas(
    bands: List<EqBandInfo>,
    enabled: Boolean,
    bassStrength: Int,
    bassEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val lineColor by animateColorAsState(
        targetValue = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(250),
        label = "curveLineColor"
    )
    val bassGlowColor by animateColorAsState(
        targetValue = if (enabled && bassEnabled) MaterialTheme.colorScheme.secondary else Color.Transparent,
        animationSpec = tween(250),
        label = "curveBassColor"
    )
    val bassNodeColor = MaterialTheme.colorScheme.secondary
    val nodeInnerColor = MaterialTheme.colorScheme.surfaceContainer
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)

    // Smoothly spring-animate every band's normalized height so preset changes morph smoothly
    val animatedNormalizedBands = bands.mapIndexed { idx, band ->
        val extraBassLift = if (idx == 0 && bassEnabled) (bassStrength / 1000f) * 0.22f else 0f
        val target = if (enabled) (band.normalized + extraBassLift).coerceIn(-1f, 1f) else 0f
        animateFloatAsState(
            targetValue = target,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "bandAnim_$idx"
        ).value
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(138.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        val w = size.width
        val h = size.height
        val centerY = h / 2f

        drawLine(
            color = gridColor,
            start = Offset(0f, centerY),
            end = Offset(w, centerY),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = gridColor.copy(alpha = 0.35f),
            start = Offset(0f, h * 0.18f),
            end = Offset(w, h * 0.18f),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = gridColor.copy(alpha = 0.35f),
            start = Offset(0f, h * 0.82f),
            end = Offset(w, h * 0.82f),
            strokeWidth = 1.dp.toPx()
        )

        if (animatedNormalizedBands.isEmpty()) return@Canvas

        val points = animatedNormalizedBands.mapIndexed { idx, norm ->
            val x = if (animatedNormalizedBands.size == 1) w / 2f
            else (idx.toFloat() / (animatedNormalizedBands.size - 1)) * w
            val y = centerY - norm * (h * 0.42f)
            Offset(x, y)
        }

        val curvePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val controlX = (p0.x + p1.x) / 2f
                cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.26f),
                    bassGlowColor.copy(alpha = 0.14f),
                    Color.Transparent
                )
            )
        )

        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        points.forEachIndexed { idx, pt ->
            val nodeColor = if (idx == 0 && bassEnabled && enabled) bassNodeColor else lineColor
            drawCircle(
                color = nodeInnerColor,
                radius = 6.5.dp.toPx(),
                center = pt
            )
            drawCircle(
                color = nodeColor,
                radius = 4.dp.toPx(),
                center = pt
            )
        }
    }
}

@Composable
fun AcousticWaveOrb(
    isRunning: Boolean,
    frequencyHz: Int,
    remainingSeconds: Int,
    progress: Float,
    waveLevel: Float,
    startLabel: String,
    stopLabel: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val infiniteTransition = rememberInfiniteTransition(label = "waveOrb")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val petalRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "petalRotation"
    )

    val morphFactor by animateFloatAsState(
        targetValue = if (isRunning) 1f else 0f,
        animationSpec = ExpressiveMotion.SpatialDefault,
        label = "orbMorphFactor"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = if (isRunning) progress.coerceIn(0.02f, 1f) else 0f,
        animationSpec = ExpressiveMotion.EffectsDefault,
        label = "orbProgress"
    )

    val animatedEnergy by animateFloatAsState(
        targetValue = if (isRunning) waveLevel.coerceIn(0.35f, 1f) else 0f,
        animationSpec = ExpressiveMotion.SpatialFast,
        label = "orbEnergy"
    )

    val coreCornerRadius by animateDpAsState(
        targetValue = if (isRunning) 44.dp else 75.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "orbCoreCorner"
    )

    val primaryAccent = MaterialTheme.colorScheme.primary
    val secondaryAccent = MaterialTheme.colorScheme.secondary
    val trackRingColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val rippleColor = if (isRunning) secondaryAccent else primaryAccent

    Box(
        modifier = modifier
            .size(244.dp)
            .expressivePressScale(interactionSource, pressedScale = 0.93f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = rippleColor),
                onClick = onToggle
            )
            .testTag("cleaner_orb_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f

            // Material 3 Expressive organic multi-petal acoustic polygon morphing around the core
            val lobes = 10
            val steps = 120
            val baseR = maxRadius * (0.64f + 0.04f * morphFactor)
            val amp = maxRadius * (0.015f + (0.065f * morphFactor * (0.65f + 0.35f * animatedEnergy)))
            val rot = petalRotation * morphFactor
            val morphPath = Path()
            for (s in 0..steps) {
                val theta = (s.toFloat() / steps) * (2f * Math.PI.toFloat())
                val petal = cos((theta - rot) * lobes)
                val r = baseR + amp * petal
                val x = center.x + r * cos(theta)
                val y = center.y + r * sin(theta)
                if (s == 0) morphPath.moveTo(x, y) else morphPath.lineTo(x, y)
            }
            morphPath.close()

            drawPath(
                path = morphPath,
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isRunning) secondaryAccent else primaryAccent).copy(alpha = 0.16f + 0.08f * morphFactor),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * 0.92f
                )
            )
            drawPath(
                path = morphPath,
                color = (if (isRunning) secondaryAccent else primaryAccent).copy(alpha = 0.30f + 0.25f * morphFactor),
                style = Stroke(width = 2.dp.toPx())
            )

            if (isRunning) {
                for (ring in 0 until 3) {
                    val p = (wavePhase + ring / 3f) % 1f
                    val radius = maxRadius * (0.60f + (0.38f * p * (0.75f + 0.25f * animatedEnergy)))
                    drawCircle(
                        color = primaryAccent.copy(alpha = (1f - p) * 0.40f),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 2.2.dp.toPx())
                    )
                }
            }

            val ringRadius = maxRadius * 0.78f
            drawCircle(
                color = trackRingColor,
                radius = ringRadius,
                center = center,
                style = Stroke(width = 5.5.dp.toPx())
            )

            if (animatedProgress > 0.005f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(primaryAccent, secondaryAccent, primaryAccent)),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                    size = Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        val coreBorder by animateColorAsState(
            targetValue = if (isRunning) secondaryAccent else primaryAccent,
            animationSpec = spring(stiffness = 600f),
            label = "orbBorder"
        )
        val coreFill by animateColorAsState(
            targetValue = if (isRunning) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            },
            animationSpec = spring(stiffness = 600f),
            label = "orbFill"
        )

        Surface(
            shape = RoundedCornerShape(coreCornerRadius),
            color = coreFill,
            border = BorderStroke(1.8.dp, coreBorder),
            modifier = Modifier
                .size(146.dp)
                .graphicsLayer {
                    rotationZ = morphFactor * 8f * sin(wavePhase * 2f * Math.PI.toFloat())
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ExpressiveRollingText(
                    text = "$frequencyHz Hz",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = coreBorder
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isRunning) "${remainingSeconds}s · $stopLabel" else startLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
fun AutoAppliedProfileBanner(
    banner: AutoAppliedBanner,
    strings: AppStrings,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (banner.isRestoredProfile) MaterialTheme.colorScheme.tertiary
    else MaterialTheme.colorScheme.primary
    val container = if (banner.isRestoredProfile) {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("auto_applied_banner"),
        shape = RoundedCornerShape(16.dp),
        color = container,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (banner.isRestoredProfile) Icons.Rounded.AutoAwesome else Icons.Rounded.BluetoothAudio,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${banner.deviceName} · ${strings.presetName(banner.preset)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (banner.isRestoredProfile) strings.autoAppliedRestored else strings.autoAppliedDefault,
                    style = MaterialTheme.typography.bodyMedium,
                    color = accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun DeviceAutoEqCard(
    audioFxState: AudioFxState,
    strings: AppStrings,
    onToggleAutoEq: (Boolean) -> Unit,
    onToggleBackgroundService: (Boolean) -> Unit,
    onSaveNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBtDevice = audioFxState.activeDeviceId != AudioFxState.PHONE_SPEAKER_ID
    val displayDeviceName = if (isBtDevice && audioFxState.activeDeviceName.isNotBlank()) {
        audioFxState.activeDeviceName
    } else {
        strings.phoneAudioFallback
    }

    StudioCard(
        modifier = modifier,
        accentBorder = if (audioFxState.autoEqOnConnect && isBtDevice) MaterialTheme.colorScheme.tertiary else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = strings.autoEqTitle,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
                Column {
                    Text(
                        text = strings.autoEqTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.autoEqSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Switch(
                checked = audioFxState.autoEqOnConnect,
                onCheckedChange = onToggleAutoEq,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onTertiary,
                    checkedTrackColor = MaterialTheme.colorScheme.tertiary
                ),
                modifier = Modifier.testTag("auto_eq_connect_switch")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Active Profile Chip Row
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isBtDevice) Icons.Rounded.Headphones else Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = if (isBtDevice) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "${strings.activeProfilePrefix} $displayDeviceName",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${strings.presetName(audioFxState.selectedPreset)} · Bass ${audioFxState.bassStrength / 10}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (audioFxState.isCurrentDeviceSaved) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = strings.autoSavedBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onSaveNow)
                            .testTag("save_device_profile_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = strings.saveNowButton,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Background Auto-EQ Service Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = strings.backgroundAutoEqTitle,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = strings.backgroundAutoEqTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.backgroundAutoEqSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Switch(
                checked = audioFxState.backgroundAutoEqEnabled,
                onCheckedChange = onToggleBackgroundService,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("background_auto_eq_switch")
            )
        }
    }
}

@Composable
fun SavedDeviceProfilesCard(
    profiles: List<DeviceAudioProfile>,
    activeDeviceId: String,
    strings: AppStrings,
    onApplyProfile: (DeviceAudioProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    StudioCard(modifier = modifier) {
        Text(
            text = strings.savedProfilesTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (profiles.isEmpty()) {
            Text(
                text = strings.savedProfilesEmpty,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                profiles.forEach { profile ->
                    val isActive = profile.deviceId == activeDeviceId
                    val isPhone = profile.deviceId == AudioFxState.PHONE_SPEAKER_ID
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onApplyProfile(profile) }
                            .testTag("saved_profile_${profile.deviceId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isPhone) Icons.Rounded.PhoneAndroid else Icons.Rounded.Speaker,
                                contentDescription = profile.deviceName,
                                tint = if (isActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (isPhone) strings.phoneAudioFallback else profile.deviceName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isActive) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.tertiaryContainer
                                        ) {
                                            Text(
                                                text = strings.activeTag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(strings.presetName(profile.selectedPreset))
                                        append(" · Bass ${profile.bassStrength / 10}%")
                                        if (profile.loudnessEnabled && profile.loudnessGainMb > 0) {
                                            append(" · +${String.format("%.1f", profile.loudnessGainMb / 100f)}dB")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = { onDeleteProfile(profile.deviceId) },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("delete_profile_${profile.deviceId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.deleteProfileDesc,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SafeLimiterCard(
    audioFxState: AudioFxState,
    strings: AppStrings,
    onLimiterToggle: (Boolean) -> Unit,
    onLimiterThresholdChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val isActive = audioFxState.isLimiterSupported && audioFxState.limiterEnabled
    val accent = when {
        !audioFxState.isLimiterSupported -> MaterialTheme.colorScheme.onSurfaceVariant
        isActive -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }

    StudioCard(
        modifier = modifier,
        accentBorder = if (isActive) MaterialTheme.colorScheme.tertiary else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier
                        .size(44.dp)
                        .expressiveBreath(
                            active = isActive,
                            minScale = 0.95f,
                            maxScale = 1.07f,
                            durationMillis = 1200
                        )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = strings.safeLimiterTitle,
                            tint = accent
                        )
                    }
                }
                Column {
                    Text(
                        text = strings.safeLimiterTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.safeLimiterSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (compact) 2 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Switch(
                checked = audioFxState.limiterEnabled && audioFxState.isLimiterSupported,
                onCheckedChange = onLimiterToggle,
                enabled = audioFxState.isLimiterSupported,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onTertiary,
                    checkedTrackColor = MaterialTheme.colorScheme.tertiary
                ),
                modifier = Modifier.testTag("safe_limiter_switch")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Status pill with smooth AnimatedContent transition
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
        ) {
            val statusLabel = when {
                !audioFxState.isLimiterSupported -> strings.safeLimiterUnsupported
                isActive -> strings.safeLimiterActiveBadge
                else -> strings.safeLimiterStandbyBadge
            }
            AnimatedContent(
                targetState = statusLabel,
                transitionSpec = {
                    ContentTransform(
                        targetContentEnter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
                        initialContentExit = fadeOut(tween(130)) + scaleOut(targetScale = 0.94f),
                        sizeTransform = null
                    )
                },
                label = "limiterStatusBadge"
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = isActive,
            enter = fadeIn(tween(200)) + expandVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec),
            exit = fadeOut(tween(160)) + shrinkVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec)
        ) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.safeLimiterCeilingLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ExpressiveRollingText(
                            text = String.format("%.1f dB", audioFxState.limiterThresholdDb),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("safe_limiter_threshold_text")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val thresholds = listOf(-4.0f to "-4.0dB", -2.0f to "-2.0dB", -0.5f to "-0.5dB")
                        thresholds.forEachIndexed { idx, (dbVal, label) ->
                            val selected = kotlin.math.abs(audioFxState.limiterThresholdDb - dbVal) < 0.2f
                            ExpressiveSegmentButton(
                                label = label,
                                selected = selected,
                                onClick = { onLimiterThresholdChange(dbVal) },
                                index = idx,
                                totalCount = thresholds.size,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.testTag("limiter_chip_$dbVal")
                            )
                        }
                    }
                }

                if (!compact) {
                    Slider(
                        value = audioFxState.limiterThresholdDb,
                        onValueChange = onLimiterThresholdChange,
                        valueRange = -6.0f..-0.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.tertiary,
                            activeTrackColor = MaterialTheme.colorScheme.tertiary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("safe_limiter_threshold_slider")
                    )
                }
            }
        }
    }
}

@Composable
fun ColorfulAudioVisualizerCanvas(
    state: VisualizerUiState,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "colorVis")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "colorVisPhase"
    )
    val idleBreath by infiniteTransition.animateFloat(
        initialValue = 0.24f,
        targetValue = 0.44f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idleBreath"
    )

    val cPrimary = MaterialTheme.colorScheme.primary
    val cTertiary = MaterialTheme.colorScheme.tertiary
    val cSecondary = MaterialTheme.colorScheme.secondary
    val cError = MaterialTheme.colorScheme.error
    val palette = listOf(cPrimary, cTertiary, cSecondary, cError)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        if (state.style == VisualizerStyle.SPECTRUM_BARS) {
            val bars = state.bars
            val barCount = bars.size.coerceAtLeast(1)
            val spacing = if (compact) 2.5.dp.toPx() else 3.5.dp.toPx()
            val barWidth = ((w - spacing * (barCount - 1)) / barCount).coerceAtLeast(2f)
            val maxBarH = if (compact) h * 0.92f else h * 0.78f
            val baselineY = if (compact) h else h * 0.84f

            for (i in 0 until barCount) {
                val frac = if (barCount > 1) i.toFloat() / (barCount - 1) else 0f
                val scaled = frac * (palette.size - 1)
                val idx0 = scaled.toInt().coerceIn(0, palette.lastIndex)
                val idx1 = (idx0 + 1).coerceIn(0, palette.lastIndex)
                val barColor = lerp(palette[idx0], palette[idx1], scaled - idx0)

                val rawLevel = bars.getOrElse(i) { 0f }
                val level = if (state.isAudioActive) {
                    rawLevel.coerceIn(0.10f, 1f)
                } else {
                    idleBreath * (0.58f + 0.48f * ((sin(wavePhase + i * 0.55f) + 1f) * 0.5f))
                }
                val barHeight = (maxBarH * level).coerceAtLeast(3.dp.toPx())
                val x = i * (barWidth + spacing)
                val topY = baselineY - barHeight

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            barColor,
                            barColor.copy(alpha = 0.55f)
                        ),
                        startY = topY,
                        endY = baselineY
                    ),
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )

                // Soft mirror reflection & peak cap dot on full deck
                if (!compact) {
                    val reflectH = (barHeight * 0.22f).coerceAtMost(h - baselineY)
                    if (reflectH > 1f) {
                        drawRoundRect(
                            color = barColor.copy(alpha = 0.16f),
                            topLeft = Offset(x, baselineY + 2.dp.toPx()),
                            size = Size(barWidth, reflectH),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                    }
                    if (state.isAudioActive && level > 0.25f) {
                        drawCircle(
                            color = barColor.copy(alpha = 0.95f),
                            radius = (barWidth * 0.36f).coerceAtLeast(1.5.dp.toPx()),
                            center = Offset(x + barWidth / 2f, (topY - 3.dp.toPx()).coerceAtLeast(2f))
                        )
                    }
                }
            }
        } else if (state.style == VisualizerStyle.COLOR_WAVE) {
            val midY = h / 2f
            val waveSamples = state.waveform
            val energy = if (state.isAudioActive) state.peakEnergy.coerceIn(0.32f, 1f) else idleBreath * 1.15f

            // Draw 3 colorful harmonic ribbons driven by waveform samples
            val ribbons = listOf(
                Triple(cPrimary, 1.0f, 0f),
                Triple(cTertiary, 0.72f, 1.4f),
                Triple(cSecondary, 0.56f, 2.7f)
            )
            ribbons.forEachIndexed { layerIdx, (ribbonColor, ampScale, phaseOffset) ->
                val pointsCount = 32
                val path = Path()
                var prevX = 0f
                var prevY = midY

                for (p in 0 until pointsCount) {
                    val normX = p.toFloat() / (pointsCount - 1)
                    val x = normX * w
                    val sampleIdx = (normX * (waveSamples.size - 1)).toInt().coerceIn(0, waveSamples.lastIndex)
                    val pcmSample = if (state.isAudioActive) waveSamples.getOrElse(sampleIdx) { 0f } else 0f
                    val envelope = sin(normX * Math.PI).toFloat()
                    val harmonic = sin(normX * Math.PI * (3 + layerIdx) + wavePhase + phaseOffset).toFloat()
                    val displacement = (pcmSample * 0.55f + harmonic * energy * 0.65f) *
                        (h * 0.44f) * ampScale * envelope
                    val y = (midY - displacement).coerceIn(2f, h - 2f)

                    if (p == 0) {
                        path.moveTo(x, y)
                    } else {
                        val ctrlX = (prevX + x) / 2f
                        path.cubicTo(ctrlX, prevY, ctrlX, y, x, y)
                    }
                    prevX = x
                    prevY = y
                }

                if (layerIdx == 0 && !compact) {
                    val fillPath = Path().apply {
                        addPath(path)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                cPrimary.copy(alpha = 0.18f),
                                cTertiary.copy(alpha = 0.15f),
                                cSecondary.copy(alpha = 0.15f),
                                cError.copy(alpha = 0.12f)
                            )
                        )
                    )
                }

                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            ribbonColor.copy(alpha = if (layerIdx == 0) 0.95f else 0.72f),
                            palette[(layerIdx + 1) % palette.size].copy(alpha = 0.85f),
                            cError.copy(alpha = if (layerIdx == 0) 0.85f else 0.55f)
                        )
                    ),
                    style = Stroke(
                        width = if (compact) (if (layerIdx == 0) 2.2.dp.toPx() else 1.4.dp.toPx())
                        else (if (layerIdx == 0) 2.8.dp.toPx() else 1.8.dp.toPx()),
                        cap = StrokeCap.Round
                    )
                )
            }
        }
    }
}

@Composable
fun MediaAudioVisualizerDeck(
    state: VisualizerUiState,
    strings: AppStrings,
    onSelectStyle: (VisualizerStyle) -> Unit,
    onRequestAudioPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = strings.visualizerTitle,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = strings.visualizerTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            state.isHardwareFftActive && state.isAudioActive -> strings.visualizerLiveFftBadge
                            state.isAudioActive -> strings.visualizerReactiveBadge
                            else -> strings.visualizerStandbyBadge
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isAudioActive) MaterialTheme.colorScheme.tertiary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!state.hasAudioPermission && state.style != VisualizerStyle.OFF) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onRequestAudioPermission)
                        .testTag("enable_live_fft_button")
                ) {
                    Text(
                        text = strings.visualizerEnableLiveFft,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Connected Expressive Mode Group: Bars / Wave / Off
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val styles = listOf(
                Triple(VisualizerStyle.SPECTRUM_BARS, strings.visualizerBarsMode, Icons.Rounded.Equalizer),
                Triple(VisualizerStyle.COLOR_WAVE, strings.visualizerWaveMode, Icons.Rounded.Waves),
                Triple(VisualizerStyle.OFF, strings.visualizerOffMode, Icons.Rounded.Close)
            )
            styles.forEachIndexed { idx, (styleOption, label, icon) ->
                val selected = state.style == styleOption
                ExpressiveSegmentButton(
                    label = label,
                    selected = selected,
                    onClick = { onSelectStyle(styleOption) },
                    index = idx,
                    totalCount = styles.size,
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    modifier = Modifier.testTag("visualizer_mode_${styleOption.name.lowercase()}")
                )
            }
        }

        AnimatedVisibility(
            visible = state.style != VisualizerStyle.OFF,
            enter = fadeIn(tween(200)) + expandVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec),
            exit = fadeOut(tween(160)) + shrinkVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.40f),
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.40f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .testTag("media_visualizer_canvas")
            ) {
                ColorfulAudioVisualizerCanvas(
                    state = state,
                    compact = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
fun DockedBottomVisualizerStrip(
    state: VisualizerUiState,
    strings: AppStrings,
    onCycleStyle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "dockDot")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dockDotAlpha"
    )

    val toggleInteraction = remember { MutableInteractionSource() }
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        tonalElevation = 2.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = if (state.isAudioActive) 0.52f else 0.28f),
                    MaterialTheme.colorScheme.tertiary.copy(alpha = if (state.isAudioActive) 0.45f else 0.22f),
                    MaterialTheme.colorScheme.secondary.copy(alpha = if (state.isAudioActive) 0.52f else 0.28f)
                )
            )
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("docked_bottom_visualizer")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .expressiveBreath(
                            active = true,
                            minScale = 0.85f,
                            maxScale = if (state.isAudioActive) 1.35f else 1.15f,
                            durationMillis = if (state.isAudioActive) 750 else 1400
                        )
                        .graphicsLayer {
                            alpha = if (state.isAudioActive) dotAlpha else 0.85f
                        }
                        .clip(CircleShape)
                        .background(
                            if (state.isAudioActive) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                        )
                )
                Text(
                    text = if (state.isHardwareFftActive && state.isAudioActive) "FFT"
                    else strings.visualizerDockedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.isAudioActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            ColorfulAudioVisualizerCanvas(
                state = state,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.76f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .expressivePressScale(toggleInteraction, pressedScale = 0.92f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = toggleInteraction,
                        indication = ripple(color = MaterialTheme.colorScheme.primary),
                        onClick = onCycleStyle
                    )
                    .testTag("docked_visualizer_toggle")
            ) {
                AnimatedContent(
                    targetState = state.style,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = fadeIn(tween(180)) + scaleIn(initialScale = 0.88f),
                            initialContentExit = fadeOut(tween(130)) + scaleOut(targetScale = 0.92f),
                            sizeTransform = null
                        )
                    },
                    label = "dockModeChip"
                ) { style ->
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (style == VisualizerStyle.SPECTRUM_BARS) {
                                Icons.Rounded.Equalizer
                            } else {
                                Icons.Rounded.Waves
                            },
                            contentDescription = strings.visualizerTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (style == VisualizerStyle.SPECTRUM_BARS) {
                                strings.visualizerBarsMode
                            } else {
                                strings.visualizerWaveMode
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

