package com.metrolist.shared.friends

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.friends_post_take
import com.metrolist.shared.generated.resources.friends_rating
import com.metrolist.shared.generated.resources.friends_tag_chill
import com.metrolist.shared.generated.resources.friends_tag_hype
import com.metrolist.shared.generated.resources.friends_tag_on_repeat
import com.metrolist.shared.generated.resources.friends_tag_overrated
import com.metrolist.shared.generated.resources.friends_tag_sad
import com.metrolist.shared.generated.resources.friends_tag_underrated
import com.metrolist.shared.generated.resources.friends_take_hint
import com.metrolist.shared.generated.resources.friends_take_posted
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.PlayerSession
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.likePop
import com.metrolist.shared.ui.components.pressBounce
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val MAX_TAKE_TEXT = 140
private const val MAX_RATING = 5

// The server shows a member as listening for 10 minutes after the last update.
private val PRESENCE_HEARTBEAT = 4.minutes
private val PRESENCE_SETTLE = 4.seconds
private val PRESENCE_PAUSE_GRACE = 45.seconds

/** Opens the sheet for posting a take on a song from anywhere in the app. */
object FriendsTake {
    private val song = MutableStateFlow<SongItem?>(null)
    val pending: StateFlow<SongItem?> = song.asStateFlow()

    val isAvailable: Boolean
        get() = FriendsClient.isMember

    fun open(item: SongItem) {
        song.value = item
    }

    fun close() {
        song.value = null
    }
}

fun SongItem.toSharedSong(): SharedSong? {
    if (isLocal || isUploaded) return null
    return SharedSong(
        title = title,
        artist = artists.joinToString(", ") { it.name },
        songId = id,
        albumId = album?.id,
        album = album?.name,
        thumbnail = thumbnail,
    )
}

/** Shares now playing with the group and hosts the take sheet; place it once inside the app's player providers. */
@Composable
fun FriendsHost(playerSession: PlayerSession?) {
    if (playerSession != null) {
        LaunchedEffect(playerSession) {
            combine(playerSession.currentSong, playerSession.isPlaying) { song, playing -> song.takeIf { playing } }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collectLatest { song -> syncPresence(song) }
        }
    }
    val pending by FriendsTake.pending.collectAsState()
    pending?.let { TakeDialog(it, onDismiss = FriendsTake::close) }
}

private suspend fun syncPresence(song: SongItem?) {
    if (!FriendsClient.isMember || !Settings.shared.friendsShareListening) return
    val shared = song?.toSharedSong()
    try {
        if (shared == null) {
            delay(PRESENCE_PAUSE_GRACE)
            FriendsClient.clearNowPlaying()
            return
        }
        delay(PRESENCE_SETTLE)
        while (Settings.shared.friendsShareListening && FriendsClient.isMember) {
            FriendsClient.setNowPlaying(shared)
            delay(PRESENCE_HEARTBEAT)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: FriendsException) {
        // Presence is best effort; the next song change tries again.
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TakeDialog(
    song: SongItem,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var rating by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var selectedTags by remember { mutableStateOf(emptySet<String>()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<FriendsException?>(null) }
    var posted by remember { mutableStateOf(false) }
    val tags =
        listOf(
            stringResource(Res.string.friends_tag_on_repeat),
            stringResource(Res.string.friends_tag_underrated),
            stringResource(Res.string.friends_tag_overrated),
            stringResource(Res.string.friends_tag_hype),
            stringResource(Res.string.friends_tag_chill),
            stringResource(Res.string.friends_tag_sad),
        )
    val shared = song.toSharedSong()

    LaunchedEffect(posted) {
        if (posted) {
            delay(900)
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(song.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.friends_rating), style = MaterialTheme.typography.labelLarge)
                Row {
                    for (star in 1..MAX_RATING) {
                        val interaction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = { rating = star },
                            interactionSource = interaction,
                            modifier = Modifier.pressBounce(interaction, pressedScale = 0.85f),
                        ) {
                            Icon(
                                if (star <= rating) MetrolistIcons.Filled.Star else MetrolistIcons.Outlined.Star,
                                contentDescription = null,
                                tint = if (star <= rating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(30.dp).likePop(star <= rating),
                            )
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tags.forEach { tag ->
                        FilterChip(
                            selected = tag in selectedTags,
                            onClick = { selectedTags = if (tag in selectedTags) selectedTags - tag else selectedTags + tag },
                            label = { Text(tag) },
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_TAKE_TEXT) },
                    placeholder = { Text(stringResource(Res.string.friends_take_hint)) },
                    supportingText = { Text("${text.length}/$MAX_TAKE_TEXT") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (posted) {
                    Text(stringResource(Res.string.friends_take_posted), color = MaterialTheme.colorScheme.primary)
                }
                friendsErrorText(error)?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp)) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = shared != null && rating > 0 && !busy && !posted,
                onClick = {
                    val take = shared ?: return@TextButton
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            FriendsClient.postTake(take, rating, tags.filter { it in selectedTags }, text.trim().ifBlank { null })
                            posted = true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: FriendsException) {
                            error = e
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text(stringResource(Res.string.friends_post_take)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}
