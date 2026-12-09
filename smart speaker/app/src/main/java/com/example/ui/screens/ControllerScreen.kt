package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioFxState
import com.example.model.BluetoothDeviceUiState
import com.example.model.MediaPlaybackState
import com.example.model.VisualizerStyle
import com.example.model.VisualizerUiState
import com.example.ui.components.ArcGaugeDial
import com.example.ui.components.BluetoothHeroCard
import com.example.ui.components.ExpressiveSegmentButton
import com.example.ui.components.LiveSpectrumBars
import com.example.ui.components.MediaAudioVisualizerDeck
import com.example.ui.components.SafeLimiterCard
import com.example.ui.components.StudioCard
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.ExpressiveRollingText
import com.example.ui.theme.expressiveBreath
import com.example.ui.theme.expressiveEntrance
import com.example.ui.theme.expressiveFloatBob
import com.example.ui.theme.expressivePressScale
import kotlin.math.roundToInt

@Composable
fun ControllerScreen(
    bluetoothState: BluetoothDeviceUiState,
    audioFxState: AudioFxState,
    mediaState: MediaPlaybackState,
    visualizerState: VisualizerUiState,
    strings: AppStrings,
    onRequestPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onVolumeStep: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onLoudnessToggle: (Boolean) -> Unit,
    onLoudnessGainChange: (Int) -> Unit,
    onLimiterToggle: (Boolean) -> Unit,
    onLimiterThresholdChange: (Float) -> Unit,
    onSelectVisualizerStyle: (VisualizerStyle) -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onToggleSoundcheck: () -> Unit,
    onOpenCleanerTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val anyAudioActive = mediaState.isMusicActive || mediaState.isSoundcheckPlaying

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Bluetooth Speaker Status Hero Card
        item {
            BluetoothHeroCard(
                state = bluetoothState,
                isAudioPlaying = anyAudioActive,
                audioPulse = if (mediaState.isSoundcheckPlaying) mediaState.soundcheckPulse else 0.72f,
                strings = strings,
                onRequestPermission = onRequestPermission,
                onEnableBluetooth = onEnableBluetooth,
                onOpenBluetoothSettings = onOpenBluetoothSettings,
                modifier = Modifier.expressiveEntrance(index = 0)
            )
        }

        // 2. Master Volume Console with Arc Gauge Dial
        item {
            val volAccent by animateColorAsState(
                targetValue = if (audioFxState.isMuted) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
                animationSpec = spring(stiffness = 600f),
                label = "volAccent"
            )
            val stepCorner by animateDpAsState(
                targetValue = if (audioFxState.isMuted) 14.dp else 24.dp,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 520f),
                label = "stepCorner"
            )
            StudioCard(
                modifier = Modifier.expressiveEntrance(index = 1),
                accentBorder = if (audioFxState.isMuted) MaterialTheme.colorScheme.error else null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ArcGaugeDial(
                            progress = audioFxState.volumePercent / 100f,
                            accentColor = volAccent,
                            size = 84.dp,
                            strokeWidth = 7.dp
                        ) {
                            ExpressiveRollingText(
                                text = "${audioFxState.volumePercent}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = volAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Column {
                            Text(
                                text = strings.masterVolumeTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            ExpressiveRollingText(
                                text = "${audioFxState.masterVolume} / ${audioFxState.maxVolume}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val muteInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (audioFxState.isMuted) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            if (audioFxState.isMuted) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .expressivePressScale(muteInteraction, pressedScale = 0.92f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = muteInteraction,
                                indication = ripple(color = MaterialTheme.colorScheme.primary),
                                onClick = onToggleMute
                            )
                            .testTag("mute_toggle_button")
                    ) {
                        AnimatedContent(
                            targetState = audioFxState.isMuted,
                            transitionSpec = {
                                ContentTransform(
                                    targetContentEnter = fadeIn(tween(180)) + scaleIn(initialScale = 0.88f),
                                    initialContentExit = fadeOut(tween(130)) + scaleOut(targetScale = 0.92f),
                                    sizeTransform = null
                                )
                            },
                            label = "muteChipContent"
                        ) { muted ->
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff
                                    else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = if (muted) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (muted) strings.unmuteLabel else strings.muteLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (muted) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val downInteraction = remember { MutableInteractionSource() }
                    val upInteraction = remember { MutableInteractionSource() }

                    FilledTonalIconButton(
                        onClick = { onVolumeStep(-1) },
                        interactionSource = downInteraction,
                        shape = RoundedCornerShape(stepCorner),
                        modifier = Modifier
                            .size(48.dp)
                            .expressivePressScale(downInteraction, pressedScale = 0.86f)
                            .testTag("volume_down_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Volume Down"
                        )
                    }

                    Slider(
                        value = audioFxState.masterVolume.toFloat(),
                        onValueChange = { onVolumeChange(it.roundToInt()) },
                        valueRange = 0f..audioFxState.maxVolume.toFloat().coerceAtLeast(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = volAccent,
                            activeTrackColor = volAccent,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("master_volume_slider")
                    )

                    FilledTonalIconButton(
                        onClick = { onVolumeStep(1) },
                        interactionSource = upInteraction,
                        shape = RoundedCornerShape(stepCorner),
                        modifier = Modifier
                            .size(48.dp)
                            .expressivePressScale(upInteraction, pressedScale = 0.86f)
                            .testTag("volume_up_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Volume Up"
                        )
                    }
                }
            }
        }

        // 3. Loudness Enhancer (Sound Booster) Card
        item {
            val isHighBoost = audioFxState.loudnessBoosterEnabled && audioFxState.loudnessGainMb > 1000
            val boostFraction by animateFloatAsState(
                targetValue = if (audioFxState.loudnessBoosterEnabled) {
                    (audioFxState.loudnessGainMb / 1500f).coerceIn(0.05f, 1f)
                } else {
                    0f
                },
                animationSpec = ExpressiveMotion.SpatialDefault,
                label = "boostIntensityBar"
            )

            StudioCard(
                modifier = Modifier.expressiveEntrance(index = 2),
                accentBorder = if (audioFxState.loudnessBoosterEnabled) MaterialTheme.colorScheme.secondary else null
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
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                            modifier = Modifier
                                .size(44.dp)
                                .expressiveBreath(
                                    active = audioFxState.loudnessBoosterEnabled,
                                    minScale = 0.95f,
                                    maxScale = 1.07f,
                                    durationMillis = 1050
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Campaign,
                                    contentDescription = strings.soundBoosterTitle,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        Column {
                            Text(
                                text = strings.soundBoosterTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.soundBoosterSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = audioFxState.loudnessBoosterEnabled,
                        onCheckedChange = onLoudnessToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                            checkedTrackColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.testTag("loudness_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExpressiveRollingText(
                        text = "+${String.format("%.1f", audioFxState.boostDb)} dB",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (audioFxState.loudnessBoosterEnabled) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val boostSteps = listOf(500 to "+5dB", 1000 to "+10dB", 1500 to "+15dB")
                        boostSteps.forEachIndexed { idx, (gainVal, label) ->
                            val selected = audioFxState.loudnessBoosterEnabled &&
                                kotlin.math.abs(audioFxState.loudnessGainMb - gainVal) < 80
                            ExpressiveSegmentButton(
                                label = label,
                                selected = selected,
                                onClick = { onLoudnessGainChange(gainVal) },
                                index = idx,
                                totalCount = boostSteps.size,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.testTag("boost_chip_$gainVal")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Smooth boost intensity meter track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (boostFraction > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(boostFraction)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary
                                        )
                                    )
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Slider(
                    value = audioFxState.loudnessGainMb.toFloat(),
                    onValueChange = { onLoudnessGainChange(it.roundToInt()) },
                    valueRange = 0f..1500f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loudness_gain_slider")
                )

                AnimatedVisibility(
                    visible = isHighBoost,
                    enter = fadeIn(tween(180)) + expandVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec),
                    exit = fadeOut(tween(160)) + shrinkVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec)
                ) {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = strings.boosterHighWarning,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        // 4. Safe Audio Limiter (DynamicsProcessing Anti-Clipping)
        item {
            SafeLimiterCard(
                audioFxState = audioFxState,
                strings = strings,
                onLimiterToggle = onLimiterToggle,
                onLimiterThresholdChange = onLimiterThresholdChange,
                modifier = Modifier.expressiveEntrance(index = 3)
            )
        }

        // 5. Media Playback Control Deck + Visualizer + Instant Soundcheck Groove
        item {
            StudioCard(
                modifier = Modifier.expressiveEntrance(index = 4),
                accentBorder = if (mediaState.isSoundcheckPlaying) MaterialTheme.colorScheme.primary else null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.mediaControlTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Surface(
                        shape = CircleShape,
                        color = if (anyAudioActive) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f)
                        else MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (anyAudioActive) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(14.dp)
                                    .expressiveBreath(
                                        active = anyAudioActive,
                                        minScale = 0.90f,
                                        maxScale = 1.16f,
                                        durationMillis = 800
                                    )
                            )
                            Text(
                                text = if (anyAudioActive) strings.mediaPlaying else strings.mediaStandby,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (anyAudioActive) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val prevInteraction = remember { MutableInteractionSource() }
                    val playInteraction = remember { MutableInteractionSource() }
                    val nextInteraction = remember { MutableInteractionSource() }
                    val playCorner by animateDpAsState(
                        targetValue = if (mediaState.isMusicActive) 22.dp else 36.dp,
                        animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f),
                        label = "playButtonShape"
                    )
                    val haloTransition = rememberInfiniteTransition(label = "playHalo")
                    val haloPulse by haloTransition.animateFloat(
                        initialValue = 1.0f,
                        targetValue = 1.16f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1050, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "playHaloScale"
                    )
                    val outerRingPulse by haloTransition.animateFloat(
                        initialValue = 1.04f,
                        targetValue = 1.28f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1350, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "playOuterRing"
                    )

                    FilledTonalIconButton(
                        onClick = onMediaPrevious,
                        interactionSource = prevInteraction,
                        modifier = Modifier
                            .size(56.dp)
                            .expressivePressScale(prevInteraction, pressedScale = 0.86f)
                            .testTag("media_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = strings.previousTrack,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Box(contentAlignment = Alignment.Center) {
                        if (anyAudioActive) {
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .graphicsLayer {
                                        scaleX = outerRingPulse
                                        scaleY = outerRingPulse
                                        alpha = 0.12f
                                    }
                                    .clip(RoundedCornerShape(playCorner + 8.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .graphicsLayer {
                                        scaleX = haloPulse
                                        scaleY = haloPulse
                                        alpha = 0.22f
                                    }
                                    .clip(RoundedCornerShape(playCorner + 4.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        FilledIconButton(
                            onClick = onMediaPlayPause,
                            interactionSource = playInteraction,
                            shape = RoundedCornerShape(playCorner),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .size(74.dp)
                                .expressivePressScale(playInteraction, pressedScale = 0.90f)
                                .testTag("media_play_pause_button")
                        ) {
                            AnimatedContent(
                                targetState = mediaState.isMusicActive,
                                transitionSpec = {
                                    ContentTransform(
                                        targetContentEnter = fadeIn(tween(180)) + scaleIn(
                                            initialScale = 0.72f,
                                            animationSpec = ExpressiveMotion.SpatialFast
                                        ),
                                        initialContentExit = fadeOut(tween(120)) + scaleOut(targetScale = 0.78f),
                                        sizeTransform = null
                                    )
                                },
                                label = "playPauseIconMorph"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = strings.playPauseTrack,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }

                    FilledTonalIconButton(
                        onClick = onMediaNext,
                        interactionSource = nextInteraction,
                        modifier = Modifier
                            .size(56.dp)
                            .expressivePressScale(nextInteraction, pressedScale = 0.86f)
                            .testTag("media_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = strings.nextTrack,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = mediaState.lastCommand != null) {
                    mediaState.lastCommand?.let { cmd ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${strings.commandSentPrefix} $cmd",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                MediaAudioVisualizerDeck(
                    state = visualizerState,
                    strings = strings,
                    onSelectStyle = onSelectVisualizerStyle,
                    onRequestAudioPermission = onRequestAudioPermission
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Instant Built-In Soundcheck Groove Row
                val soundcheckInteraction = remember { MutableInteractionSource() }
                val soundcheckCorner by animateDpAsState(
                    targetValue = if (mediaState.isSoundcheckPlaying) 24.dp else 16.dp,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 520f),
                    label = "soundcheckCorner"
                )
                Surface(
                    shape = RoundedCornerShape(soundcheckCorner),
                    color = if (mediaState.isSoundcheckPlaying) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        if (mediaState.isSoundcheckPlaying) 1.35.dp else 1.dp,
                        if (mediaState.isSoundcheckPlaying) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .expressivePressScale(soundcheckInteraction, pressedScale = 0.96f)
                        .clip(RoundedCornerShape(soundcheckCorner))
                        .clickable(
                            interactionSource = soundcheckInteraction,
                            indication = ripple(color = MaterialTheme.colorScheme.primary),
                            onClick = onToggleSoundcheck
                        )
                        .testTag("soundcheck_toggle_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (mediaState.isSoundcheckPlaying) {
                            LiveSpectrumBars(
                                isActive = true,
                                energy = mediaState.soundcheckPulse,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .expressiveFloatBob(active = true, amplitudeDp = 2.2f, durationMillis = 1700)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.soundcheckTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.soundcheckSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        AnimatedContent(
                            targetState = mediaState.isSoundcheckPlaying,
                            transitionSpec = {
                                ContentTransform(
                                    targetContentEnter = fadeIn(tween(160)) + scaleIn(initialScale = 0.75f),
                                    initialContentExit = fadeOut(tween(120)) + scaleOut(targetScale = 0.80f),
                                    sizeTransform = null
                                )
                            },
                            label = "soundcheckActionIcon"
                        ) { playing ->
                            Icon(
                                imageVector = if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = if (playing) strings.soundcheckStop else strings.soundcheckStart,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // 6. Quick 165Hz Speaker Cleaner Banner
        item {
            val quickCleanInteraction = remember { MutableInteractionSource() }
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.56f),
                shadowElevation = 2.dp,
                border = BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .expressiveEntrance(index = 5)
                    .expressivePressScale(quickCleanInteraction, pressedScale = 0.96f)
                    .clip(MaterialTheme.shapes.large)
                    .clickable(
                        interactionSource = quickCleanInteraction,
                        indication = ripple(color = MaterialTheme.colorScheme.primary),
                        onClick = onOpenCleanerTab
                    )
                    .testTag("quick_clean_shortcut_card")
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .expressiveFloatBob(active = true, amplitudeDp = 3.0f, durationMillis = 1900)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WaterDrop,
                            contentDescription = strings.quickCleanBannerTitle,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.quickCleanBannerTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.quickCleanBannerSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.expressiveBreath(
                            active = true,
                            minScale = 0.97f,
                            maxScale = 1.04f,
                            durationMillis = 1500
                        )
                    ) {
                        Text(
                            text = "165Hz",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}
