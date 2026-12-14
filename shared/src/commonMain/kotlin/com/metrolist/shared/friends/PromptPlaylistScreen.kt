package com.metrolist.shared.friends

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.prompt_playlist_again
import com.metrolist.shared.generated.resources.prompt_playlist_ai_unavailable
import com.metrolist.shared.generated.resources.prompt_playlist_daily_limit
import com.metrolist.shared.generated.resources.prompt_playlist_default_name
import com.metrolist.shared.generated.resources.prompt_playlist_example_drive
import com.metrolist.shared.generated.resources.prompt_playlist_example_gym
import com.metrolist.shared.generated.resources.prompt_playlist_example_newer
import com.metrolist.shared.generated.resources.prompt_playlist_example_rain
import com.metrolist.shared.generated.resources.prompt_playlist_field
import com.metrolist.shared.generated.resources.prompt_playlist_intro
import com.metrolist.shared.generated.resources.prompt_playlist_make
import com.metrolist.shared.generated.resources.prompt_playlist_matching
import com.metrolist.shared.generated.resources.prompt_playlist_missing
import com.metrolist.shared.generated.resources.prompt_playlist_needs_group
import com.metrolist.shared.generated.resources.prompt_playlist_none_found
import com.metrolist.shared.generated.resources.prompt_playlist_open
import com.metrolist.shared.generated.resources.prompt_playlist_open_friends
import com.metrolist.shared.generated.resources.prompt_playlist_remaining
import com.metrolist.shared.generated.resources.prompt_playlist_save
import com.metrolist.shared.generated.resources.prompt_playlist_thinking
import com.metrolist.shared.generated.resources.prompt_playlist_title
import com.metrolist.shared.generated.resources.prompt_playlist_use_taste
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.playlistimport.PlaylistImportManager.CsvTrack
import com.metrolist.shared.playlistimport.PlaylistImportManager.Destination
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.pressBounce
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.PlaybackController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private sealed interface PromptPhase {
    data object Writing : PromptPhase

    data object Thinking : PromptPhase

    data class Matching(
        val done: Int,
        val total: Int,
    ) : PromptPhase

    data class Ready(
        val name: String,
        val matches: List<Pair<CsvTrack, SongItem>>,
        val missing: Int,
        val remainingToday: Int?,
        val savedPlaylistId: String? = null,
    ) : PromptPhase {
        val songs: List<SongItem> get() = matches.map { it.second }
    }
}

private const val PROMPT_MAX_LENGTH = 300

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromptPlaylistScreen(
    database: MusicDatabase,
    playbackController: PlaybackController?,
    onBack: () -> Unit,
    onOpenFriends: () -> Unit,
    onOpenPlaylist: (id: String, name: String) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 0.dp,
) {
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(Res.string.prompt_playlist_title)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
        if (FriendsClient.isMember) {
            PromptPlaylistContent(database, playbackController, onOpenPlaylist, bottomContentPadding)
        } else {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(stringResource(Res.string.prompt_playlist_needs_group), style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onOpenFriends, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(stringResource(Res.string.prompt_playlist_open_friends))
                }
            }
        }
    }
}

@Composable
private fun PromptPlaylistContent(
    database: MusicDatabase,
    playbackController: PlaybackController?,
    onOpenPlaylist: (id: String, name: String) -> Unit,
    bottomContentPadding: Dp,
) {
    val scope = rememberCoroutineScope()
    val manager = remember(database) { PlaylistImportManager(database, GlobalYouTubeRepository.instance) }
    var prompt by remember { mutableStateOf("") }
    var useTaste by remember { mutableStateOf(true) }
    var phase by remember { mutableStateOf<PromptPhase>(PromptPhase.Writing) }
    var error by remember { mutableStateOf<String?>(null) }
    var serverError by remember { mutableStateOf<FriendsException?>(null) }
    var saving by remember { mutableStateOf(false) }

    val dailyLimit = stringResource(Res.string.prompt_playlist_daily_limit)
    val aiUnavailable = stringResource(Res.string.prompt_playlist_ai_unavailable)
    val noneFound = stringResource(Res.string.prompt_playlist_none_found)

    fun make() {
        val request = prompt.trim()
        if (request.isEmpty()) return
        error = null
        serverError = null
        phase = PromptPhase.Thinking
        scope.launch {
            try {
                val artists = if (useTaste) database.topArtistNames() else emptyList()
                val suggestion = FriendsClient.suggestPlaylist(request, artists)
                val tracks = suggestion.tracks.map { CsvTrack(title = it.title, artist = it.artist, videoId = null) }
                phase = PromptPhase.Matching(0, tracks.size)
                val matches =
                    manager
                        .resolveImportTracks(tracks, destination = null, provider = null) { done, total, _ ->
                            phase = PromptPhase.Matching(done, total)
                        }.distinctBy { it.second.id }
                if (matches.isEmpty()) {
                    error = noneFound
                    phase = PromptPhase.Writing
                    return@launch
                }
                phase =
                    PromptPhase.Ready(
                        name = suggestion.name?.takeIf(String::isNotBlank) ?: getString(Res.string.prompt_playlist_default_name),
                        matches = matches,
                        missing = tracks.size - matches.size,
                        remainingToday = suggestion.remainingToday,
                    )
            } catch (e: CancellationException) {
                throw e
            } catch (e: FriendsException) {
                error =
                    when (e.code) {
                        "daily_limit" -> dailyLimit
                        "ai_unavailable" -> aiUnavailable
                        else -> null
                    }
                if (error == null) serverError = e
                phase = PromptPhase.Writing
            } catch (e: Exception) {
                error = noneFound
                phase = PromptPhase.Writing
            }
        }
    }

    fun save(ready: PromptPhase.Ready) {
        saving = true
        scope.launch {
            try {
                manager
                    .importResolvedTracks(ready.name, ready.matches, Destination.NewLocal, provider = null)
                    .onSuccess { phase = ready.copy(savedPlaylistId = it.playlist.id) }
            } finally {
                saving = false
            }
        }
    }

    AnimatedContent(
        targetState = phase,
        contentKey = { it::class },
        transitionSpec = { (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f)) togetherWith fadeOut(tween(160)) },
        label = "promptPhase",
    ) { current ->
        when (current) {
            PromptPhase.Writing ->
                PromptForm(
                    prompt = prompt,
                    onPromptChange = { prompt = it.take(PROMPT_MAX_LENGTH) },
                    useTaste = useTaste,
                    onUseTasteChange = { useTaste = it },
                    error = error ?: friendsErrorText(serverError),
                    onMake = ::make,
                    bottomContentPadding = bottomContentPadding,
                )

            PromptPhase.Thinking, is PromptPhase.Matching -> PromptProgress(current)

            is PromptPhase.Ready ->
                PromptResult(
                    ready = current,
                    saving = saving,
                    bottomContentPadding = bottomContentPadding,
                    onPlay = { playbackController?.playQueue(current.songs, 0, current.name) },
                    onShuffle = { playbackController?.shuffleQueue(current.songs, current.name) },
                    onPlaySong = { index -> playbackController?.playQueue(current.songs, index, current.name) },
                    onSave = { save(current) },
                    onOpen = { current.savedPlaylistId?.let { onOpenPlaylist(it, current.name) } },
                    onAgain = { phase = PromptPhase.Writing },
                )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptForm(
    prompt: String,
    onPromptChange: (String) -> Unit,
    useTaste: Boolean,
    onUseTasteChange: (Boolean) -> Unit,
    error: String?,
    onMake: () -> Unit,
    bottomContentPadding: Dp,
) {
    val examples =
        listOf(
            stringResource(Res.string.prompt_playlist_example_drive),
            stringResource(Res.string.prompt_playlist_example_rain),
            stringResource(Res.string.prompt_playlist_example_gym),
            stringResource(Res.string.prompt_playlist_example_newer),
        )
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomContentPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                stringResource(Res.string.prompt_playlist_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(
                value = prompt,
                onValueChange = onPromptChange,
                label = { Text(stringResource(Res.string.prompt_playlist_field)) },
                minLines = 3,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                examples.forEach { example ->
                    val interaction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier =
                            Modifier
                                .pressBounce(interaction)
                                .clip(RoundedCornerShape(50))
                                .clickable(interactionSource = interaction, indication = null) { onPromptChange(example) },
                    ) {
                        Text(
                            example,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.prompt_playlist_use_taste), modifier = Modifier.weight(1f))
                Switch(checked = useTaste, onCheckedChange = onUseTasteChange)
            }
        }
        item {
            Button(
                onClick = onMake,
                enabled = prompt.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Icon(MetrolistIcons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.prompt_playlist_make), fontWeight = FontWeight.SemiBold)
            }
        }
        error?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun PromptProgress(phase: PromptPhase) {
    val pulse = rememberInfiniteTransition(label = "promptPulse")
    val scale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "promptPulseScale",
    )
    val turn by pulse.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "promptPulseTurn",
    )
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Icon(
            MetrolistIcons.Outlined.AutoAwesome,
            contentDescription = null,
            modifier =
                Modifier.size(64.dp).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = turn
                },
        )
        when (phase) {
            is PromptPhase.Matching -> {
                Text(
                    stringResource(Res.string.prompt_playlist_matching, phase.done, phase.total),
                    style = MaterialTheme.typography.titleMedium,
                )
                LinearProgressIndicator(
                    progress = { if (phase.total == 0) 0f else phase.done.toFloat() / phase.total },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            else -> Text(stringResource(Res.string.prompt_playlist_thinking), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun PromptResult(
    ready: PromptPhase.Ready,
    saving: Boolean,
    bottomContentPadding: Dp,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onPlaySong: (Int) -> Unit,
    onSave: () -> Unit,
    onOpen: () -> Unit,
    onAgain: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomContentPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(ready.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                if (ready.missing > 0) {
                    Text(
                        pluralStringResource(Res.plurals.prompt_playlist_missing, ready.missing, ready.missing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ready.remainingToday?.let { remaining ->
                    Text(
                        pluralStringResource(Res.plurals.prompt_playlist_remaining, remaining, remaining),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onPlay, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(MetrolistIcons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(Res.string.play))
                }
                FilledTonalButton(onClick = onShuffle, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(MetrolistIcons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(Res.string.shuffle))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (ready.savedPlaylistId == null) {
                    OutlinedButton(onClick = onSave, enabled = !saving, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(stringResource(Res.string.prompt_playlist_save))
                    }
                } else {
                    OutlinedButton(onClick = onOpen, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(stringResource(Res.string.prompt_playlist_open))
                    }
                }
                OutlinedButton(onClick = onAgain, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text(stringResource(Res.string.prompt_playlist_again))
                }
            }
        }
        itemsIndexed(ready.songs, key = { _, song -> song.id }) { index, song ->
            PromptSongRow(index = index, song = song, onClick = { onPlaySong(index) })
        }
    }
}

@Composable
private fun PromptSongRow(
    index: Int,
    song: SongItem,
    onClick: () -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Deal the rows in one after another instead of all at once.
        delay(40L * index.coerceAtMost(12))
        shown = true
    }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(220)) + slideInVertically(spring(dampingRatio = 0.75f, stiffness = 400f)) { it / 2 },
    ) {
        val interaction = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .pressBounce(interaction)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                    .padding(vertical = 4.dp),
        ) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))) {
                AsyncImage(
                    url = song.thumbnail,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    song.artists.joinToString { it.name },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
