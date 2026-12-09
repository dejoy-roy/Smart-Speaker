package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.CleanerMode
import com.example.model.StereoChannel
import com.example.model.TesterCleanerState
import com.example.ui.components.AcousticWaveOrb
import com.example.ui.components.ExpressiveSegmentButton
import com.example.ui.components.StudioCard
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.expressiveBreath
import com.example.ui.theme.expressiveEntrance
import com.example.ui.theme.expressiveFloatBob
import com.example.ui.theme.expressivePressScale

@Composable
fun CleanerTesterScreen(
    state: TesterCleanerState,
    currentVolumePercent: Int,
    strings: AppStrings,
    onOptimizeVolume: () -> Unit,
    onSelectCleanerMode: (CleanerMode) -> Unit,
    onToggleCleaner: () -> Unit,
    onStartStereoTest: (StereoChannel) -> Unit,
    onStopAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 165Hz Speaker Dust & Water Cleaner Console
        item {
            StudioCard(
                modifier = Modifier.expressiveEntrance(index = 0),
                accentBorder = if (state.isCleanerRunning) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.primary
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
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f),
                            modifier = Modifier
                                .size(44.dp)
                                .expressiveFloatBob(
                                    active = !state.isCleanerRunning,
                                    amplitudeDp = 2.6f,
                                    durationMillis = 1900
                                )
                                .expressiveBreath(
                                    active = state.isCleanerRunning,
                                    minScale = 0.94f,
                                    maxScale = 1.08f,
                                    durationMillis = 900
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = strings.cleanerSectionTitle,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column {
                            Text(
                                text = strings.cleanerSectionTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.cleanerSectionSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Volume helper pill if volume < 75%
                AnimatedVisibility(visible = currentVolumePercent < 75) {
                    val optInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.76f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .expressivePressScale(optInteraction, pressedScale = 0.96f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = optInteraction,
                                indication = ripple(color = MaterialTheme.colorScheme.secondary),
                                onClick = onOptimizeVolume
                            )
                            .testTag("optimize_cleaner_volume_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${strings.masterVolumeTitle}: $currentVolumePercent%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = strings.optimizeVolForClean,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CleanerMode.entries.forEachIndexed { idx, mode ->
                        ExpressiveSegmentButton(
                            label = strings.cleanerModeName(mode),
                            selected = state.cleanerMode == mode,
                            onClick = { onSelectCleanerMode(mode) },
                            index = idx,
                            totalCount = CleanerMode.entries.size,
                            modifier = Modifier.testTag("cleaner_mode_${mode.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    AcousticWaveOrb(
                        isRunning = state.isCleanerRunning,
                        frequencyHz = state.activeFrequencyHz,
                        remainingSeconds = state.cleanerRemainingSeconds,
                        progress = state.cleanerProgress,
                        waveLevel = state.cleanerWaveLevel,
                        startLabel = "START",
                        stopLabel = strings.stopCleaning,
                        onToggle = onToggleCleaner
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val cleanBtnInteraction = remember { MutableInteractionSource() }
                val cleanBtnCorner by animateDpAsState(
                    targetValue = if (state.isCleanerRunning) 18.dp else 28.dp,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
                    label = "cleanerBtnCorner"
                )
                Button(
                    onClick = onToggleCleaner,
                    interactionSource = cleanBtnInteraction,
                    shape = RoundedCornerShape(cleanBtnCorner),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isCleanerRunning) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.primary,
                        contentColor = if (state.isCleanerRunning) MaterialTheme.colorScheme.onSecondary
                        else MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .expressivePressScale(cleanBtnInteraction, pressedScale = 0.96f)
                        .expressiveBreath(
                            active = state.isCleanerRunning,
                            minScale = 0.985f,
                            maxScale = 1.02f,
                            durationMillis = 950
                        )
                        .testTag("cleaner_primary_button")
                ) {
                    AnimatedContent(
                        targetState = state.isCleanerRunning,
                        transitionSpec = {
                            ContentTransform(
                                targetContentEnter = fadeIn(tween(180)) + scaleIn(initialScale = 0.90f),
                                initialContentExit = fadeOut(tween(130)) + scaleOut(targetScale = 0.92f),
                                sizeTransform = null
                            )
                        },
                        label = "cleanerPrimaryBtnContent"
                    ) { running ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (running) Icons.Rounded.Stop else Icons.Rounded.WaterDrop,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (running) {
                                    "${strings.stopCleaning} (${state.cleanerRemainingSeconds}s)"
                                } else {
                                    strings.start165HzClean
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = strings.cleanerTipTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = strings.cleanerTipTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.cleanerTipBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 2. Left / Right / Pan Stereo Channel Tester
        item {
            val isLeftActive = state.isStereoTestRunning && state.leftMeterLevel > 0.03f
            val isRightActive = state.isStereoTestRunning && state.rightMeterLevel > 0.03f

            StudioCard(modifier = Modifier.expressiveEntrance(index = 1)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = strings.stereoTesterTitle,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Column {
                        Text(
                            text = strings.stereoTesterTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.stereoTesterSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ChannelMeterBar(
                        label = "L",
                        active = isLeftActive,
                        level = state.leftMeterLevel,
                        modifier = Modifier.weight(1f)
                    )
                    ChannelMeterBar(
                        label = "R",
                        active = isRightActive,
                        level = state.rightMeterLevel,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StereoChannelPad(
                        label = strings.testLeft,
                        isActive = state.isStereoTestRunning && state.activeStereoChannel == StereoChannel.LEFT,
                        onClick = { onStartStereoTest(StereoChannel.LEFT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stereo_left_button")
                    )

                    StereoChannelPad(
                        label = strings.testStereo,
                        isActive = state.isStereoTestRunning && state.activeStereoChannel == StereoChannel.BOTH,
                        onClick = { onStartStereoTest(StereoChannel.BOTH) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stereo_both_button")
                    )

                    StereoChannelPad(
                        label = strings.testPan,
                        isPan = true,
                        isActive = state.isStereoTestRunning && state.activeStereoChannel == StereoChannel.PAN_LR,
                        onClick = { onStartStereoTest(StereoChannel.PAN_LR) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stereo_pan_button")
                    )

                    StereoChannelPad(
                        label = strings.testRight,
                        isActive = state.isStereoTestRunning && state.activeStereoChannel == StereoChannel.RIGHT,
                        onClick = { onStartStereoTest(StereoChannel.RIGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stereo_right_button")
                    )
                }

                AnimatedVisibility(
                    visible = state.isStereoTestRunning,
                    enter = fadeIn(tween(180)) + expandVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec),
                    exit = fadeOut(tween(150)) + shrinkVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec)
                ) {
                    OutlinedButton(
                        onClick = onStopAll,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("stereo_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = strings.stopTest, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelMeterBar(
    label: String,
    active: Boolean,
    level: Float,
    modifier: Modifier = Modifier
) {
    val animatedLevel by animateFloatAsState(
        targetValue = if (active) level.coerceIn(0.12f, 1f) else 0.06f,
        animationSpec = ExpressiveMotion.SpatialFast,
        label = "channelMeter_$label"
    )
    val activeColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
        animationSpec = spring(stiffness = 700f),
        label = "channelColor_$label"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedLevel)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(activeColor)
                )
            }
        }
    }
}

@Composable
private fun StereoChannelPad(
    label: String,
    isActive: Boolean,
    isPan: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
        animationSpec = spring(stiffness = 650f),
        label = "padBorder"
    )
    val padCorner by animateDpAsState(
        targetValue = if (isActive) 26.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "padCorner"
    )

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .expressivePressScale(interactionSource, pressedScale = 0.91f)
            .clip(RoundedCornerShape(padCorner))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = MaterialTheme.colorScheme.tertiary),
                onClick = onClick
            ),
        shape = RoundedCornerShape(padCorner),
        color = if (isActive) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
        else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(width = if (isActive) 1.5.dp else 1.dp, color = borderColor)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isPan) Icons.Rounded.SwapHoriz else Icons.Rounded.Speaker,
                contentDescription = label,
                tint = if (isActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .expressiveBreath(
                        active = isActive,
                        minScale = 0.94f,
                        maxScale = 1.14f,
                        durationMillis = 800
                    )
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
