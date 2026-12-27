package com.rakshith.mypersonalos.ui.shell

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rakshith.mypersonalos.ui.readlisten.playback.PlaybackManager
import com.rakshith.mypersonalos.ui.readlisten.playback.PlaybackState
import com.rakshith.mypersonalos.ui.theme.heroBrush
import com.rakshith.mypersonalos.ui.theme.heroTextColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * A floating audio bar that belongs to the whole app, not to one screen.
 * It sits above the system gesture area and never acts as navigation.
 */
@Composable
fun MiniPlayerBar(
    state: PlaybackState,
    onTogglePlay: () -> Unit,
    onClose: () -> Unit,
    onOpen: () -> Unit,
    respectNavigationInset: Boolean = true,
    darkChrome: Boolean = false
) {
    var positionMillis by remember { mutableLongStateOf(state.positionMillis) }
    var durationMillis by remember { mutableLongStateOf(state.durationMillis) }

    LaunchedEffect(state.mediaId, state.isPlaying) {
        while (isActive) {
            positionMillis = PlaybackManager.currentPositionMillis()
            durationMillis = PlaybackManager.currentDurationMillis()
            delay(700)
        }
    }

    val progress = if (durationMillis > 0L) {
        (positionMillis.toFloat() / durationMillis.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val containerColor = if (darkChrome) Color(0xFF1E1F20) else MaterialTheme.colorScheme.surfaceContainerHigh
    val borderColor = if (darkChrome) Color(0x33FFFFFF) else MaterialTheme.colorScheme.outlineVariant
    val contentColor = if (darkChrome) Color(0xFFF1F3F4) else MaterialTheme.colorScheme.onSurface
    val mutedColor = if (darkChrome) Color(0xB39AA0A6) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = if (darkChrome) Color(0xFF8AB4F8) else MaterialTheme.colorScheme.primary
    val trackColor = if (darkChrome) Color(0x24FFFFFF) else MaterialTheme.colorScheme.surfaceVariant
    val artBrush = if (darkChrome) {
        Brush.linearGradient(listOf(Color(0xFF282A2C), Color(0xFF1E1F20)))
    } else {
        heroBrush()
    }
    val artTint = if (darkChrome) Color(0xFF8AB4F8) else heroTextColor()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (respectNavigationInset) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 8.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen)
                    .padding(start = 10.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(artBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = artTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        state.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        state.source.ifBlank { "Podcast" },
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onTogglePlay) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = accentColor
                        )
                    } else {
                        Icon(
                            if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = accentColor
                        )
                    }
                }
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close player",
                        tint = mutedColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Box(Modifier.height(9.dp))
        }
    }
}
