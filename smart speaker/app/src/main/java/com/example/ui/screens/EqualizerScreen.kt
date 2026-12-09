package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.model.AudioFxState
import com.example.model.DeviceAudioProfile
import com.example.model.EqBandInfo
import com.example.model.EqPreset
import com.example.model.MediaPlaybackState
import com.example.ui.components.ArcGaugeDial
import com.example.ui.components.ExpressiveSegmentButton
import com.example.ui.components.FrequencyCurveCanvas
import com.example.ui.components.LiveSpectrumBars
import com.example.ui.components.SafeLimiterCard
import com.example.ui.components.SavedDeviceProfilesCard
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
fun EqualizerScreen(
    audioFxState: AudioFxState,
    mediaState: MediaPlaybackState,
    strings: AppStrings,
    onEqEnabledChange: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBassToggle: (Boolean) -> Unit,
    onBassStrengthChange: (Int) -> Unit,
    onTrebleChange: (Float) -> Unit,
    onBandLevelChange: (Int, Short) -> Unit,
    onLimiterToggle: (Boolean) -> Unit,
    onLimiterThresholdChange: (Float) -> Unit,
    onToggleSoundcheck: () -> Unit,
    onApplySavedProfile: (DeviceAudioProfile) -> Unit,
    onDeleteSavedProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Live Soundcheck Audition Bar
        item {
            val soundcheckInteraction = remember { MutableInteractionSource() }
            val barCorner by animateDpAsState(
                targetValue = if (mediaState.isSoundcheckPlaying) 30.dp else 22.dp,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 500f),
                label = "eqSoundcheckCorner"
            )
            Surface(
                shape = RoundedCornerShape(barCorner),
                color = if (mediaState.isSoundcheckPlaying) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                shadowElevation = 1.5.dp,
                border = BorderStroke(
                    1.dp,
                    if (mediaState.isSoundcheckPlaying) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .expressiveEntrance(index = 0)
                    .expressivePressScale(soundcheckInteraction, pressedScale = 0.96f)
                    .clip(RoundedCornerShape(barCorner))
                    .clickable(
                        interactionSource = soundcheckInteraction,
                        indication = ripple(color = MaterialTheme.colorScheme.primary),
                        onClick = onToggleSoundcheck
                    )
                    .testTag("eq_soundcheck_bar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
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
                            modifier = Modifier.expressiveFloatBob(active = true, amplitudeDp = 2.2f, durationMillis = 1700)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.soundcheckTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.soundcheckSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (mediaState.isSoundcheckPlaying) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.expressiveBreath(
                            active = mediaState.isSoundcheckPlaying,
                            minScale = 0.96f,
                            maxScale = 1.05f,
                            durationMillis = 900
                        )
                    ) {
                        AnimatedContent(
                            targetState = mediaState.isSoundcheckPlaying,
                            transitionSpec = {
                                ContentTransform(
                                    targetContentEnter = fadeIn(tween(180)) + scaleIn(
                                        initialScale = 0.85f,
                                        animationSpec = ExpressiveMotion.SpatialFast
                                    ),
                                    initialContentExit = fadeOut(tween(130)) + scaleOut(targetScale = 0.90f),
                                    sizeTransform = null
                                )
                            },
                            label = "eqSoundcheckAction"
                        ) { playing ->
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val badgeFg = if (playing) MaterialTheme.colorScheme.onSecondary
                                else MaterialTheme.colorScheme.onPrimary
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = badgeFg,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (playing) strings.soundcheckStop else strings.soundcheckStart,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Header + Morphed Frequency Curve Visualization
        item {
            StudioCard(
                modifier = Modifier.expressiveEntrance(index = 1),
                accentBorder = if (audioFxState.equalizerEnabled) MaterialTheme.colorScheme.primary else null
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
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = strings.eqTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.expressiveBreath(
                                active = audioFxState.equalizerEnabled,
                                minScale = 0.94f,
                                maxScale = 1.08f,
                                durationMillis = 1200
                            )
                        )
                        Column {
                            Text(
                                text = strings.eqTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.eqSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = audioFxState.equalizerEnabled,
                        onCheckedChange = onEqEnabledChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("eq_master_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (audioFxState.isHardwareFxActive) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(
                        1.dp,
                        if (audioFxState.isHardwareFxActive) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outline
                    )
                ) {
                    val engineSuffix = audioFxState.activeGlobalEngineName
                        .takeIf { it.isNotBlank() }
                        ?.let { " · $it" }
                        .orEmpty()
                    Text(
                        text = when {
                            mediaState.isSoundcheckPlaying -> "${strings.fxSoundcheckBadge}$engineSuffix"
                            audioFxState.hasGlobalControl -> "${strings.fxActiveBadge}$engineSuffix"
                            audioFxState.isHardwareFxActive -> "${strings.fxActiveBadge}$engineSuffix"
                            else -> strings.fxSoundcheckBadge
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (audioFxState.isHardwareFxActive || mediaState.isSoundcheckPlaying) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                FrequencyCurveCanvas(
                    bands = audioFxState.bands,
                    enabled = audioFxState.equalizerEnabled,
                    bassStrength = audioFxState.bassStrength,
                    bassEnabled = audioFxState.bassBoostEnabled
                )
            }
        }

        // 3. Sound Mode Presets
        item {
            StudioCard(modifier = Modifier.expressiveEntrance(index = 2)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.eqPresetsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EqPreset.entries.forEachIndexed { idx, preset ->
                        ExpressiveSegmentButton(
                            label = strings.presetName(preset),
                            selected = audioFxState.selectedPreset == preset,
                            onClick = { onSelectPreset(preset) },
                            index = idx,
                            totalCount = EqPreset.entries.size,
                            modifier = Modifier.testTag("preset_chip_${preset.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // 4. Bass Boost & Treble Arc Studio Cards
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .expressiveEntrance(index = 3),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StudioCard(
                    modifier = Modifier.weight(1f),
                    accentBorder = if (audioFxState.bassBoostEnabled) MaterialTheme.colorScheme.secondary else null
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SurroundSound,
                            contentDescription = strings.bassBoostLabel,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.expressiveBreath(
                                active = audioFxState.bassBoostEnabled,
                                minScale = 0.94f,
                                maxScale = 1.10f,
                                durationMillis = 1000
                            )
                        )
                        Switch(
                            checked = audioFxState.bassBoostEnabled,
                            onCheckedChange = onBassToggle,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                                checkedTrackColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("bass_boost_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ArcGaugeDial(
                            progress = if (audioFxState.bassBoostEnabled) audioFxState.bassStrength / 1000f else 0f,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            size = 88.dp,
                            strokeWidth = 7.dp
                        ) {
                            ExpressiveRollingText(
                                text = "${(audioFxState.bassStrength / 10)}%",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (audioFxState.bassBoostEnabled) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.bassBoostLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Slider(
                        value = audioFxState.bassStrength.toFloat(),
                        onValueChange = { onBassStrengthChange(it.roundToInt()) },
                        valueRange = 0f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.secondary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.testTag("bass_boost_slider")
                    )
                }

                StudioCard(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = strings.trebleLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.expressiveBreath(
                                active = kotlin.math.abs(audioFxState.trebleNormalized) > 0.05f,
                                minScale = 0.94f,
                                maxScale = 1.10f,
                                durationMillis = 1000
                            )
                        )
                        val treblePercent = (audioFxState.trebleNormalized * 100).roundToInt()
                        ExpressiveRollingText(
                            text = if (treblePercent >= 0) "+$treblePercent%" else "$treblePercent%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ArcGaugeDial(
                            progress = (audioFxState.trebleNormalized + 1f) / 2f,
                            accentColor = MaterialTheme.colorScheme.primary,
                            size = 88.dp,
                            strokeWidth = 7.dp
                        ) {
                            val trebleDb = audioFxState.trebleNormalized * 12f
                            ExpressiveRollingText(
                                text = String.format("%+.0fdB", trebleDb),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.trebleLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Slider(
                        value = audioFxState.trebleNormalized,
                        onValueChange = onTrebleChange,
                        valueRange = -1f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.testTag("treble_slider")
                    )
                }
            }
        }

        // 4b. Safe Audio Limiter Guard (Anti-Clip while boosting Bass/EQ)
        item {
            SafeLimiterCard(
                audioFxState = audioFxState,
                strings = strings,
                onLimiterToggle = onLimiterToggle,
                onLimiterThresholdChange = onLimiterThresholdChange,
                compact = true,
                modifier = Modifier.expressiveEntrance(index = 4)
            )
        }

        // 5. 5-Band Vertical Equalizer Fader Deck
        item {
            StudioCard(modifier = Modifier.expressiveEntrance(index = 5)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    audioFxState.bands.forEach { band ->
                        EqBandFader(
                            band = band,
                            enabled = audioFxState.equalizerEnabled,
                            onValueChange = { newMb -> onBandLevelChange(band.index, newMb) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 6. Saved Per-Device Bluetooth Profiles
        item {
            SavedDeviceProfilesCard(
                profiles = audioFxState.savedProfiles,
                activeDeviceId = audioFxState.activeDeviceId,
                strings = strings,
                onApplyProfile = onApplySavedProfile,
                onDeleteProfile = onDeleteSavedProfile,
                modifier = Modifier.expressiveEntrance(index = 6)
            )
        }
    }
}

@Composable
private fun EqBandFader(
    band: EqBandInfo,
    enabled: Boolean,
    onValueChange: (Short) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = String.format("%+.0f dB", band.dbValue),
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Box(
            modifier = Modifier
                .width(48.dp)
                .height(172.dp),
            contentAlignment = Alignment.Center
        ) {
            Slider(
                value = band.levelMb.toFloat(),
                onValueChange = { onValueChange(it.roundToInt().toShort()) },
                valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier
                    .graphicsLayer {
                        rotationZ = 270f
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            Constraints(
                                minWidth = constraints.minHeight,
                                maxWidth = constraints.maxHeight,
                                minHeight = constraints.minWidth,
                                maxHeight = constraints.maxHeight
                            )
                        )
                        layout(placeable.height, placeable.width) {
                            placeable.place(0, placeable.width)
                        }
                    }
                    .testTag("eq_band_slider_${band.index}")
            )
        }

        Text(
            text = band.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
