package com.example.vani.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vani.commands.ReplyOption
import com.example.vani.components.VaniVoiceWave
import com.example.vani.theme.VaniTheme
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

// ---------- State (unchanged, OverlayManager still uses these) ----------

enum class ListeningPhase {
    Greeting,
    Listening,
    Processing,
    Success,
    Error,
    Asking
}

data class ListeningUiState(
    val phase: ListeningPhase = ListeningPhase.Listening,
    val transcript: String = "",
    val message: String = "",
    val prompt: String = "",
    val options: List<ReplyOption> = emptyList(),
)

private val SuccessGreen = Color(0xFF22C58B)
private val ErrorRed = Color(0xFFFF4D5E)

// ---------- Compact floating card ----------

/**
 * Small floating card at the bottom of the screen:
 *  [ pulsing orb ]  status + main text        [ X ]
 *  ~~~~~~~~~~~ voice waves (while listening) ~~~~~~~~~~~
 *  ( answer chips, only when VANI asks something )
 */
@Composable
fun ListeningOverlay(
    state: ListeningUiState,
    onClose: () -> Unit,
    onRetry: () -> Unit = {},
    onOption: (ReplyOption) -> Unit = {},
) {
    val c = VaniTheme.colors
    val shape = RoundedCornerShape(24.dp)

    // Slide up + fade in. Uses graphicsLayer only, so the window never re-measures.
    val enter = remember { Animatable(0f) }
    var wavesReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        wavesReady = true // start the wave only after the card has arrived
    }

    val isGreeting = state.phase == ListeningPhase.Greeting
    val hasQuestion = state.prompt.isNotBlank() &&
            (state.phase == ListeningPhase.Listening || state.phase == ListeningPhase.Asking)
    // The wave strip is always there (fixed height) so the card never changes size;
    // only its level changes with the phase.
    val waveLevel = when (state.phase) {
        ListeningPhase.Listening -> if (hasQuestion) 0.55f else 1f
        ListeningPhase.Greeting -> 0.45f
        ListeningPhase.Asking -> 0.3f
        ListeningPhase.Processing -> 0.25f
        ListeningPhase.Success, ListeningPhase.Error -> 0f
    }

    val accent by animateColorAsState(
        when (state.phase) {
            ListeningPhase.Success -> SuccessGreen
            ListeningPhase.Error -> ErrorRed
            else -> c.primary
        },
        label = "accent",
    )

    val mainText = when {
        isGreeting -> state.message.ifBlank { "Yes boss, how can I help you?" }
        hasQuestion -> state.prompt
        state.phase == ListeningPhase.Listening -> "Listening…"
        state.phase == ListeningPhase.Processing -> "Working on it…"
        state.phase == ListeningPhase.Success -> state.message.ifBlank { "Done" }
        state.phase == ListeningPhase.Asking -> state.prompt
        else -> state.message.ifBlank { "Didn't catch that" }
    }

    val subText = when {
        isGreeting -> "One moment…"
        state.transcript.isNotBlank() -> "“${state.transcript}”"
        state.phase == ListeningPhase.Asking -> "One moment…"
        hasQuestion -> "Listening for your answer…"
        state.phase == ListeningPhase.Error -> "Tap the mic to try again"
        else -> "Try saying “Open YouTube”"
    }

    val statusLabel = when (state.phase) {
        ListeningPhase.Greeting -> "VANI"
        ListeningPhase.Listening -> if (hasQuestion) "Waiting for answer" else "Listening"
        ListeningPhase.Processing -> "Processing"
        ListeningPhase.Success -> "Done"
        ListeningPhase.Error -> "Try again"
        ListeningPhase.Asking -> "Question"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 60.dp.toPx()
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(10.dp, shape)
                .clip(shape)
                // same purple card look as the app screens
                .background(Brush.verticalGradient(listOf(c.bgTop, c.card)))
                .border(1.dp, c.cardBorder, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniOrb(state.phase, onRetry)

                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    // small status line with a colored dot
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .background(accent, CircleShape)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            statusLabel.uppercase(),
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = mainText,
                        color = c.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subText,
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(c.textSecondary.copy(alpha = 0.12f))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Close, "Close", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(44.dp)
            ) {
                if (wavesReady) {
                    VaniVoiceWave(
                        level = waveLevel,
                        speed = 1.3f,
                        layers = 3, // a bit lighter for the overlay window
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }

            if (hasQuestion && state.options.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                AnswerChips(state.options, onOption)
            }
        }
    }
}

// ---------- Small pulsing orb ----------

@Composable
private fun MiniOrb(phase: ListeningPhase, onRetry: () -> Unit) {
    val c = VaniTheme.colors
    val anim = rememberInfiniteTransition(label = "orb")

    val ripple by anim.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(1600, easing = LinearEasing)),
        label = "ripple",
    )
    val breathe by anim.animateFloat(
        1f, 1.08f,
        infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )

    val pulsing = phase == ListeningPhase.Listening || phase == ListeningPhase.Greeting

    val brush = when (phase) {
        ListeningPhase.Success -> Brush.linearGradient(listOf(Color(0xFF34D399), Color(0xFF059669)))
        ListeningPhase.Error -> Brush.linearGradient(listOf(Color(0xFFFB7185), Color(0xFFE11D48)))
        else -> Brush.linearGradient(listOf(c.primaryLight, c.primary, c.primaryDark))
    }

    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {

        if (pulsing) {
            val ring = c.primaryLight
            Canvas(Modifier.size(64.dp)) {
                val startR = 23.dp.toPx()
                val endR = size.minDimension / 2f
                repeat(2) { i ->
                    val p = (ripple + i * 0.5f) % 1f
                    val r = startR + (endR - startR) * p
                    drawCircle(ring.copy(alpha = 0.22f * (1f - p)), radius = r)
                    drawCircle(
                        ring.copy(alpha = 0.8f * (1f - p)),
                        radius = r,
                        style = Stroke(1.5.dp.toPx()),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .size(46.dp)
                .scale(if (pulsing) breathe else 1f)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(brush)
                .border(1.5.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                .clickable(enabled = phase == ListeningPhase.Error, onClick = onRetry),
            contentAlignment = Alignment.Center,
        ) {
            when (phase) {
                ListeningPhase.Processing -> CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(22.dp),
                )
                ListeningPhase.Success -> Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(24.dp))
                ListeningPhase.Error -> Icon(Icons.Filled.Refresh, "Try again", tint = Color.White, modifier = Modifier.size(22.dp))
                else -> Icon(Icons.Filled.Mic, "Microphone", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}

// ---------- Answer chips ----------

@Composable
private fun AnswerChips(options: List<ReplyOption>, onOption: (ReplyOption) -> Unit) {
    val c = VaniTheme.colors
    val chipShape = RoundedCornerShape(50)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        options.forEach { option ->
            val isCancel = option.command.equals("cancel", ignoreCase = true)
            Box(
                modifier = Modifier
                    .clip(chipShape)
                    .then(
                        if (isCancel) Modifier.border(1.dp, c.cardBorder, chipShape)
                        else Modifier.background(Brush.linearGradient(listOf(c.primaryLight, c.primaryDark)))
                    )
                    .clickable { onOption(option) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option.label,
                    color = if (isCancel) c.textSecondary else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---------- Previews ----------

@Preview(showBackground = true, backgroundColor = 0xFF0A0919, widthDp = 393)
@Composable
private fun ListeningDarkPreview() {
    VaniTheme(darkTheme = true) {
        ListeningOverlay(ListeningUiState(phase = ListeningPhase.Listening), onClose = {})
    }
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun ListeningLightPreview() {
    VaniTheme(darkTheme = false) {
        ListeningOverlay(
            ListeningUiState(phase = ListeningPhase.Listening, transcript = "Open YouTube"),
            onClose = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0A0919, widthDp = 393)
@Composable
private fun QuestionPreview() {
    VaniTheme(darkTheme = true) {
        ListeningOverlay(
            ListeningUiState(
                phase = ListeningPhase.Listening,
                prompt = "Do you want me to call Brother?",
                options = listOf(ReplyOption("Call", "yes"), ReplyOption("Cancel", "cancel")),
            ),
            onClose = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun SuccessPreview() {
    VaniTheme(darkTheme = false) {
        ListeningOverlay(
            ListeningUiState(phase = ListeningPhase.Success, transcript = "Turn on torch", message = "Torch is on"),
            onClose = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 393)
@Composable
private fun ErrorPreview() {
    VaniTheme(darkTheme = false) {
        ListeningOverlay(ListeningUiState(phase = ListeningPhase.Error), onClose = {})
    }
}