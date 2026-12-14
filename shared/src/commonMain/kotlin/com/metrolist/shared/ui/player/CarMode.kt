package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.car_mode
import com.metrolist.shared.generated.resources.car_mode_swipe_hint
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.LocalPlayerSession
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.pressBounce
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/** Whether the full-screen Car mode player is open; any screen can open it, the app root shows it. */
object CarMode {
    private val open = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = open.asStateFlow()

    fun open() {
        open.value = true
    }

    fun close() {
        open.value = false
    }
}

private val SwipeToSkipDistance = 96.dp

/** Shows Car mode above everything while it is open. Place once near the app root. */
@Composable
fun CarModeHost() {
    val isOpen by CarMode.isOpen.collectAsState()
    if (!isOpen) return
    Dialog(
        onDismissRequest = CarMode::close,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        CarModeScreen(onClose = CarMode::close)
    }
}

@Composable
private fun CarModeScreen(onClose: () -> Unit) {
    val session = LocalPlayerSession.current
    val song by (session?.currentSong ?: remember { MutableStateFlow<SongItem?>(null) }).collectAsState()
    val isPlaying by (session?.isPlaying ?: remember { MutableStateFlow(false) }).collectAsState()
    val swipeDistancePx = with(LocalDensity.current) { SwipeToSkipDistance.toPx() }
    var dragX by remember { mutableFloatStateOf(0f) }
    val shownDragX by animateFloatAsState(
        targetValue = dragX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "carModeDrag",
    )

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .keepScreenOn()
                .pointerInput(session) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            when {
                                dragX <= -swipeDistancePx -> session?.skipToNext()
                                dragX >= swipeDistancePx -> session?.skipToPrevious()
                            }
                            dragX = 0f
                        },
                        onDragCancel = { dragX = 0f },
                    ) { change, amount ->
                        change.consume()
                        dragX += amount
                    }
                },
    ) {
        song?.thumbnail?.let { artwork ->
            AsyncImage(
                url = artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.22f },
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Black))),
        )

        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.car_mode),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                )
                FilledTonalIconButton(
                    onClick = onClose,
                    modifier = Modifier.size(64.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.12f),
                            contentColor = Color.White,
                        ),
                ) {
                    Icon(MetrolistIcons.Filled.Close, contentDescription = stringResource(Res.string.close), Modifier.size(32.dp))
                }
            }

            Spacer(Modifier.weight(1f))

            AnimatedContent(
                targetState = song,
                contentKey = { it?.id },
                transitionSpec = {
                    (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                },
                label = "carModeSong",
                modifier = Modifier.graphicsLayer { translationX = shownDragX / 3f },
            ) { current ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = current?.title.orEmpty(),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = current?.artists?.joinToString { it.name }.orEmpty(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CarModeButton(
                    onClick = { session?.skipToPrevious() },
                    size = 96,
                    primary = false,
                ) {
                    Icon(MetrolistIcons.Rounded.SkipPrevious, stringResource(Res.string.previous), Modifier.size(48.dp))
                }
                CarModeButton(
                    onClick = { session?.togglePlayPause() },
                    size = 132,
                    primary = true,
                ) {
                    Icon(
                        if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                        stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                        Modifier.size(64.dp),
                    )
                }
                CarModeButton(
                    onClick = { session?.skipToNext() },
                    size = 96,
                    primary = false,
                ) {
                    Icon(MetrolistIcons.Rounded.SkipNext, stringResource(Res.string.next), Modifier.size(48.dp))
                }
            }

            Spacer(Modifier.height(28.dp))
            Text(
                text = stringResource(Res.string.car_mode_swipe_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = if (abs(dragX) > 0f) 0.9f else 0.5f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CarModeButton(
    onClick: () -> Unit,
    size: Int,
    primary: Boolean,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val modifier = Modifier.size(size.dp).pressBounce(interactionSource, pressedScale = 0.9f)
    if (primary) {
        FilledIconButton(
            onClick = onClick,
            modifier = modifier,
            shape = CircleShape,
            interactionSource = interactionSource,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color.Black),
            content = content,
        )
    } else {
        FilledTonalIconButton(
            onClick = onClick,
            modifier = modifier,
            shape = CircleShape,
            interactionSource = interactionSource,
            colors =
                IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = Color.White.copy(alpha = 0.12f),
                    contentColor = Color.White,
                ),
            content = content,
        )
    }
}
