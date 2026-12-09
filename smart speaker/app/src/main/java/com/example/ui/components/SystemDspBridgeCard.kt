package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioFxState
import com.example.model.DspEngineMode
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.expressivePressScale
import kotlinx.coroutines.delay

@Composable
fun SystemDspBridgeCard(
    audioFxState: AudioFxState,
    strings: AppStrings,
    onSelectDspEngineMode: (DspEngineMode) -> Unit,
    onResyncGlobalDsp: () -> Unit,
    modifier: Modifier = Modifier
) {
    var lastSyncClickMs by remember { mutableLongStateOf(0L) }
    var showSyncedFeedback by remember { mutableStateOf(false) }
    val resyncInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(lastSyncClickMs) {
        if (lastSyncClickMs > 0L) {
            showSyncedFeedback = true
            delay(2200L)
            showSyncedFeedback = false
        }
    }

    val statusAccent by animateColorAsState(
        targetValue = if (audioFxState.hasGlobalControl) {
            MaterialTheme.colorScheme.tertiary
        } else {
            MaterialTheme.colorScheme.secondary
        },
        animationSpec = spring(stiffness = 600f),
        label = "dspStatusAccent"
    )
    val pulseTransition = rememberInfiniteTransition(label = "dspDot")
    val dotPulse by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dspDotPulse"
    )
    val engineSuffix = audioFxState.activeGlobalEngineName
        .takeIf { it.isNotBlank() }
        ?.let { " · $it" }
        .orEmpty()

    StudioCard(
        modifier = modifier,
        accentBorder = if (audioFxState.hasGlobalControl) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.secondary
        }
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
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = strings.youtubeDspStatusTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = strings.youtubeDspStatusTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .graphicsLayer {
                                    alpha = dotPulse
                                    val s = 0.85f + 0.25f * dotPulse
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(CircleShape)
                                .background(statusAccent)
                        )
                        Text(
                            text = if (audioFxState.hasGlobalControl) {
                                "${strings.dspControlReadyBadge}$engineSuffix"
                            } else {
                                strings.dspControlReconnectingBadge
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = statusAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .expressivePressScale(resyncInteraction, pressedScale = 0.92f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = resyncInteraction,
                        indication = ripple(color = MaterialTheme.colorScheme.primary)
                    ) {
                        onResyncGlobalDsp()
                        lastSyncClickMs = System.currentTimeMillis()
                    }
                    .testTag("resync_youtube_dsp_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = strings.resyncYouTubeDsp,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = strings.resyncYouTubeDsp,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = strings.youtubeDspSwitchHint,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DspEngineMode.entries.forEachIndexed { idx, mode ->
                ExpressiveSegmentButton(
                    label = strings.dspEngineModeName(mode),
                    selected = audioFxState.dspEngineMode == mode,
                    onClick = { onSelectDspEngineMode(mode) },
                    index = idx,
                    totalCount = DspEngineMode.entries.size,
                    modifier = Modifier.testTag("ctrl_dsp_mode_${mode.name.lowercase()}")
                )
            }
        }

        AnimatedVisibility(
            visible = showSyncedFeedback,
            enter = fadeIn(tween(180)) + expandVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec),
            exit = fadeOut(tween(160)) + shrinkVertically(animationSpec = ExpressiveMotion.SizeSpatialSpec)
        ) {
            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = strings.resyncedDspLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}
