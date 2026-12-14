package com.metrolist.shared.friends

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.quiz_best
import com.metrolist.shared.generated.resources.quiz_close
import com.metrolist.shared.generated.resources.quiz_correct
import com.metrolist.shared.generated.resources.quiz_done
import com.metrolist.shared.generated.resources.quiz_intro
import com.metrolist.shared.generated.resources.quiz_new_best
import com.metrolist.shared.generated.resources.quiz_not_enough
import com.metrolist.shared.generated.resources.quiz_play_again
import com.metrolist.shared.generated.resources.quiz_right_count
import com.metrolist.shared.generated.resources.quiz_round
import com.metrolist.shared.generated.resources.quiz_score
import com.metrolist.shared.generated.resources.quiz_start
import com.metrolist.shared.generated.resources.quiz_title
import com.metrolist.shared.generated.resources.quiz_wrong
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.pressBounce
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.PlaybackController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

private const val QUIZ_ROUNDS = 8
private const val QUIZ_OPTIONS = 4
private const val QUIZ_POOL_SIZE = 60
private const val QUIZ_FAST_WINDOW_MS = 12_000L
private const val QUIZ_CLIP_START = 0.35f

private class QuizRound(
    val answer: SongItem,
    val options: List<SongItem>,
)

private fun buildRounds(pool: List<SongItem>): List<QuizRound> {
    val answers = pool.shuffled().take(QUIZ_ROUNDS)
    return answers.map { answer ->
        val others =
            pool
                .filter { it.id != answer.id && !it.title.equals(answer.title, ignoreCase = true) }
                .distinctBy { it.title.lowercase() }
                .shuffled()
                .take(QUIZ_OPTIONS - 1)
        QuizRound(answer, (others + answer).shuffled())
    }
}

/** Full-screen so the mini player, which shows the title, stays hidden while a clip plays. */
@Composable
fun GuessTheSongQuiz(
    database: MusicDatabase,
    playbackController: PlaybackController,
    onDismiss: () -> Unit,
) {
    var pool by remember { mutableStateOf<List<SongItem>?>(null) }
    var rounds by remember { mutableStateOf<List<QuizRound>>(emptyList()) }
    var roundIndex by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var rightCount by remember { mutableIntStateOf(0) }
    var previousBest by remember { mutableIntStateOf(Settings.shared.quizBestScore) }

    LaunchedEffect(Unit) {
        val since = Clock.System.now().minus(365.days).toEpochMilliseconds()
        pool =
            database
                .dao()
                .mostPlayedSongs(since, QUIZ_POOL_SIZE)
                .first()
                .map { it.toSongItem() }
                .distinctBy { it.title.lowercase() }
    }
    DisposableEffect(Unit) {
        onDispose { if (playbackController.state.value.isPlaying) playbackController.togglePlayPause() }
    }

    fun start() {
        rounds = buildRounds(pool.orEmpty())
        score = 0
        rightCount = 0
        previousBest = Settings.shared.quizBestScore
        roundIndex = 0
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                Icon(MetrolistIcons.Filled.Close, contentDescription = stringResource(Res.string.quiz_close), tint = Color.White)
            }
            val stage =
                when {
                    pool == null -> -2
                    roundIndex >= rounds.size && rounds.isNotEmpty() -> Int.MAX_VALUE
                    else -> roundIndex
                }
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    (slideInHorizontally(spring(dampingRatio = 0.8f, stiffness = 300f)) { it / 3 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(160)))
                },
                label = "quizStage",
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 56.dp),
            ) { current ->
                when {
                    current == -2 -> Unit
                    current == -1 ->
                        QuizIntro(
                            enoughSongs = (pool?.size ?: 0) >= QUIZ_ROUNDS,
                            best = previousBest,
                            onStart = ::start,
                        )

                    current == Int.MAX_VALUE ->
                        QuizResult(
                            score = score,
                            rightCount = rightCount,
                            isNewBest = score > previousBest,
                            onAgain = ::start,
                            onClose = onDismiss,
                        )

                    else ->
                        QuizRoundContent(
                            round = rounds[current],
                            number = current + 1,
                            score = score,
                            playbackController = playbackController,
                            onAnswered = { points ->
                                if (points > 0) rightCount++
                                score += points
                                if (current + 1 >= rounds.size && score > Settings.shared.quizBestScore) {
                                    Settings.shared.quizBestScore = score
                                }
                                roundIndex = current + 1
                            },
                        )
                }
            }
        }
    }
}

@Composable
private fun QuizIntro(
    enoughSongs: Boolean,
    best: Int,
    onStart: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(MetrolistIcons.Filled.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(72.dp))
        Text(stringResource(Res.string.quiz_title), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text(
            stringResource(if (enoughSongs) Res.string.quiz_intro else Res.string.quiz_not_enough),
            color = Color.White.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
        )
        if (best > 0) Text(stringResource(Res.string.quiz_best, best), color = Color.White.copy(alpha = 0.7f))
        if (enoughSongs) {
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text(stringResource(Res.string.quiz_start), fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun QuizRoundContent(
    round: QuizRound,
    number: Int,
    score: Int,
    playbackController: PlaybackController,
    onAnswered: (points: Int) -> Unit,
) {
    val playback by playbackController.state.collectAsState()
    var picked by remember { mutableStateOf<SongItem?>(null) }
    var clipStartedAt by remember { mutableLongStateOf(0L) }
    var seeked by remember { mutableStateOf(false) }

    LaunchedEffect(round) { playbackController.play(round.answer, songsOnly = true) }
    // Jump into the song once it has loaded, then start the answer clock.
    LaunchedEffect(playback.currentSong?.id, playback.durationMs) {
        if (!seeked && playback.currentSong?.id == round.answer.id && playback.durationMs > 0) {
            playbackController.seekTo((playback.durationMs * QUIZ_CLIP_START).toLong())
            seeked = true
            clipStartedAt = Clock.System.now().toEpochMilliseconds()
        }
    }
    LaunchedEffect(picked) {
        if (picked == null) return@LaunchedEffect
        delay(1400)
        val elapsed = if (clipStartedAt == 0L) QUIZ_FAST_WINDOW_MS else Clock.System.now().toEpochMilliseconds() - clipStartedAt
        val points =
            if (picked?.id == round.answer.id) {
                100 + (100 * (QUIZ_FAST_WINDOW_MS - elapsed).coerceIn(0L, QUIZ_FAST_WINDOW_MS) / QUIZ_FAST_WINDOW_MS).toInt()
            } else {
                0
            }
        onAnswered(points)
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.quiz_round, number, QUIZ_ROUNDS),
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f),
            )
            Text(stringResource(Res.string.quiz_score, score), color = Color.White, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { number / QUIZ_ROUNDS.toFloat() },
            color = Color.White,
            trackColor = Color.White.copy(alpha = 0.15f),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.weight(1f))
        QuizEqualizer(active = seeked && picked == null)
        Spacer(Modifier.weight(1f))
        picked?.let { choice ->
            Text(
                if (choice.id == round.answer.id) {
                    stringResource(Res.string.quiz_correct)
                } else {
                    stringResource(Res.string.quiz_wrong, round.answer.title)
                },
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        round.options.forEach { option ->
            QuizOption(
                song = option,
                isAnswer = option.id == round.answer.id,
                picked = picked,
                onClick = { if (picked == null) picked = option },
            )
        }
    }
}

@Composable
private fun QuizOption(
    song: SongItem,
    isAnswer: Boolean,
    picked: SongItem?,
    onClick: () -> Unit,
) {
    val revealed = picked != null
    val wrongPick = revealed && picked?.id == song.id && !isAnswer
    val container by animateColorAsState(
        when {
            revealed && isAnswer -> Color.White
            wrongPick -> Color(0xFF3A1416)
            else -> Color(0xFF161618)
        },
        label = "quizOptionColor",
    )
    val content = if (revealed && isAnswer) Color.Black else Color.White
    val dim by animateFloatAsState(if (revealed && !isAnswer && !wrongPick) 0.45f else 1f, label = "quizOptionDim")
    val interaction = remember { MutableInteractionSource() }
    Surface(
        color = container,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier =
            Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = dim }
                .pressBounce(interaction)
                .clip(RoundedCornerShape(20.dp))
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(song.title, color = content, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                song.artists.joinToString { it.name },
                color = content.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuizEqualizer(active: Boolean) {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(active) {
        while (active) {
            delay(140)
            tick++
        }
    }
    Row(
        Modifier.fillMaxWidth().height(96.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(7) { bar ->
            val target = if (active) 0.25f + ((tick * 7 + bar * 13) % 10) / 13f else 0.2f
            val height by animateFloatAsState(target, spring(dampingRatio = 0.6f, stiffness = 250f), label = "quizBar")
            Box(
                Modifier
                    .size(width = 12.dp, height = 96.dp * height)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun QuizResult(
    score: Int,
    rightCount: Int,
    isNewBest: Boolean,
    onAgain: () -> Unit,
    onClose: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val pop by animateFloatAsState(if (shown) 1f else 0.6f, spring(dampingRatio = 0.45f, stiffness = 220f), label = "quizScorePop")
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(Res.string.quiz_done), color = Color.White.copy(alpha = 0.7f), fontSize = 20.sp)
        Text(
            score.toString(),
            color = Color.White,
            fontSize = 88.sp,
            fontWeight = FontWeight.Black,
            modifier =
                Modifier.graphicsLayer {
                    scaleX = pop
                    scaleY = pop
                },
        )
        Text(stringResource(Res.string.quiz_right_count, rightCount, QUIZ_ROUNDS), color = Color.White)
        if (isNewBest) Text(stringResource(Res.string.quiz_new_best), color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onAgain, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(stringResource(Res.string.quiz_play_again), fontWeight = FontWeight.SemiBold)
        }
        TextButton(onClick = onClose) { Text(stringResource(Res.string.quiz_close), color = Color.White) }
    }
}
