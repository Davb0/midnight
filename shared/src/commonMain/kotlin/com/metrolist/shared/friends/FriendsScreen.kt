package com.metrolist.shared.friends

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.friends
import com.metrolist.shared.generated.resources.friends_agree
import com.metrolist.shared.generated.resources.friends_artists_in_common
import com.metrolist.shared.generated.resources.friends_badge_explorer
import com.metrolist.shared.generated.resources.friends_badge_night_owl
import com.metrolist.shared.generated.resources.friends_badge_on_a_streak
import com.metrolist.shared.generated.resources.friends_badge_superfan
import com.metrolist.shared.generated.resources.friends_copy_invite
import com.metrolist.shared.generated.resources.friends_crate_hint
import com.metrolist.shared.generated.resources.friends_crates
import com.metrolist.shared.generated.resources.friends_disagree
import com.metrolist.shared.generated.resources.friends_error
import com.metrolist.shared.generated.resources.friends_error_full
import com.metrolist.shared.generated.resources.friends_error_invite
import com.metrolist.shared.generated.resources.friends_error_network
import com.metrolist.shared.generated.resources.friends_intro
import com.metrolist.shared.generated.resources.friends_invite_body
import com.metrolist.shared.generated.resources.friends_invite_code
import com.metrolist.shared.generated.resources.friends_invite_copied
import com.metrolist.shared.generated.resources.friends_join_group
import com.metrolist.shared.generated.resources.friends_leave
import com.metrolist.shared.generated.resources.friends_leave_body
import com.metrolist.shared.generated.resources.friends_listening_now
import com.metrolist.shared.generated.resources.friends_no_takes
import com.metrolist.shared.generated.resources.friends_not_playing
import com.metrolist.shared.generated.resources.friends_custom_server
import com.metrolist.shared.generated.resources.friends_server_address
import com.metrolist.shared.generated.resources.friends_server_hint
import com.metrolist.shared.generated.resources.friends_share_crate
import com.metrolist.shared.generated.resources.friends_share_listening
import com.metrolist.shared.generated.resources.friends_start_group
import com.metrolist.shared.generated.resources.friends_takes
import com.metrolist.shared.generated.resources.friends_taste_match
import com.metrolist.shared.generated.resources.friends_you
import com.metrolist.shared.generated.resources.friends_your_name
import com.metrolist.shared.generated.resources.quiz_title
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.pressBounce
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.PlaybackController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.seconds

private val FEED_REFRESH_INTERVAL = 20.seconds
private val AvatarColors =
    listOf(Color(0xFFFF8FB1), Color(0xFFFFB45E), Color(0xFF7FB2FF), Color(0xFF5EE0B5), Color(0xFFC49BFF), Color(0xFFFFE07A))

@Composable
internal fun friendsErrorText(error: FriendsException?): String? =
    when (error?.code) {
        null -> null
        "network" -> stringResource(Res.string.friends_error_network)
        "bad_invite" -> stringResource(Res.string.friends_error_invite)
        "group_full" -> stringResource(Res.string.friends_error_full)
        else -> stringResource(Res.string.friends_error, error.code)
    }

private fun avatarColor(memberId: String): Color = AvatarColors[(memberId.hashCode() and Int.MAX_VALUE) % AvatarColors.size]

/** Share of artists two crates have in common, from 0 to 1. */
internal fun tasteMatch(
    a: FriendCrate?,
    b: FriendCrate?,
): Pair<Float, Int>? {
    val mine = a?.albums?.map { it.artist.lowercase() }?.toSet().orEmpty()
    val theirs = b?.albums?.map { it.artist.lowercase() }?.toSet().orEmpty()
    if (mine.isEmpty() || theirs.isEmpty()) return null
    val shared = mine.intersect(theirs).size
    return shared.toFloat() / mine.union(theirs).size to shared
}

internal fun SharedSong.toSongItem(): SongItem? =
    songId?.let { id ->
        SongItem(
            id = id,
            title = title,
            thumbnail = thumbnail,
            artists = listOf(ArtistTiny(null, artist)),
            album = null,
        )
    }

private fun playShared(
    playbackController: PlaybackController,
    song: SharedSong,
) {
    song.toSongItem()?.let { playbackController.play(it) }
}

@Composable
private fun listeningBadgeNames(): Map<ListeningBadge, String> =
    mapOf(
        ListeningBadge.SUPERFAN to stringResource(Res.string.friends_badge_superfan),
        ListeningBadge.NIGHT_OWL to stringResource(Res.string.friends_badge_night_owl),
        ListeningBadge.EXPLORER to stringResource(Res.string.friends_badge_explorer),
        ListeningBadge.ON_A_STREAK to stringResource(Res.string.friends_badge_on_a_streak),
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsScreen(
    database: MusicDatabase,
    playbackController: PlaybackController?,
    onBack: () -> Unit,
    onOpenAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 0.dp,
) {
    var member by remember { mutableStateOf(FriendsClient.isMember) }
    var quizOpen by remember { mutableStateOf(false) }
    if (quizOpen && playbackController != null) {
        GuessTheSongQuiz(database, playbackController, onDismiss = { quizOpen = false })
    }
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(Res.string.friends)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
                }
            },
            actions = {
                if (playbackController != null) {
                    IconButton(onClick = { quizOpen = true }) {
                        Icon(MetrolistIcons.Filled.MusicNote, contentDescription = stringResource(Res.string.quiz_title))
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
        AnimatedContent(member, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "friendsState") { isMember ->
            if (isMember) {
                FriendsFeedContent(
                    database = database,
                    playbackController = playbackController,
                    bottomContentPadding = bottomContentPadding,
                    onOpenAlbum = onOpenAlbum,
                    onLeft = { member = false },
                )
            } else {
                FriendsSetup(bottomContentPadding = bottomContentPadding, onJoined = { member = true })
            }
        }
    }
}

@Composable
private fun FriendsSetup(
    bottomContentPadding: Dp,
    onJoined: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var server by remember { mutableStateOf(Settings.shared.friendsServerUrl.ifBlank { Settings.DEFAULT_FRIENDS_SERVER_URL }) }
    var showServer by remember { mutableStateOf(server.trimEnd('/') != Settings.DEFAULT_FRIENDS_SERVER_URL) }
    var name by remember { mutableStateOf(Settings.shared.friendsName) }
    var invite by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<FriendsException?>(null) }

    fun run(block: suspend () -> Unit) {
        Settings.shared.friendsServerUrl = server.trim()
        busy = true
        error = null
        scope.launch {
            try {
                block()
                onJoined()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FriendsException) {
                error = e
            } finally {
                busy = false
            }
        }
    }

    val ready = server.isNotBlank() && name.isNotBlank() && !busy
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomContentPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text(stringResource(Res.string.friends_intro), style = MaterialTheme.typography.bodyLarge) }
        item {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40) },
                label = { Text(stringResource(Res.string.friends_your_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Button(
                onClick = { run { FriendsClient.createGroup(name.trim()) } },
                enabled = ready,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(stringResource(Res.string.friends_start_group)) }
        }
        item {
            OutlinedTextField(
                value = invite,
                onValueChange = { invite = it.trim() },
                label = { Text(stringResource(Res.string.friends_invite_code)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            FilledTonalButton(
                onClick = { run { FriendsClient.join(invite, name.trim()) } },
                enabled = ready && invite.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text(stringResource(Res.string.friends_join_group)) }
        }
        item {
            if (showServer) {
                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    label = { Text(stringResource(Res.string.friends_server_address)) },
                    supportingText = { Text(stringResource(Res.string.friends_server_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                TextButton(onClick = { showServer = true }) { Text(stringResource(Res.string.friends_custom_server)) }
            }
        }
        item {
            if (busy) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            friendsErrorText(error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun FriendsFeedContent(
    database: MusicDatabase,
    playbackController: PlaybackController?,
    bottomContentPadding: Dp,
    onOpenAlbum: (String) -> Unit,
    onLeft: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var feed by remember { mutableStateOf<FriendsFeed?>(null) }
    var error by remember { mutableStateOf<FriendsException?>(null) }
    var refreshKey by remember { mutableStateOf(0) }
    var shareListening by remember { mutableStateOf(Settings.shared.friendsShareListening) }
    var inviteCopied by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var sharingCrate by remember { mutableStateOf(false) }

    suspend fun load() {
        try {
            feed = FriendsClient.feed()
            error = null
        } catch (e: FriendsException) {
            if (e.status == 401) {
                FriendsClient.forget()
                onLeft()
            } else {
                error = e
            }
        }
    }

    LaunchedEffect(refreshKey) {
        while (true) {
            load()
            delay(FEED_REFRESH_INTERVAL)
        }
    }

    fun act(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FriendsException) {
                error = e
            }
        }
    }

    val current = feed
    val me = current?.members?.firstOrNull { it.id == current.me }
    val others = current?.members?.filter { it.id != current.me }.orEmpty()
    val names = current?.members?.associate { it.id to it.name }.orEmpty()
    val errorText = friendsErrorText(error)
    val badgeNames = listeningBadgeNames()

    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomContentPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        errorText?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp)) }
        }

        item {
            GlassCard(Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(Res.string.friends_invite_body), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Settings.shared.friendsInvite,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(Settings.shared.friendsInvite))
                        inviteCopied = true
                    }) {
                        Text(stringResource(if (inviteCopied) Res.string.friends_invite_copied else Res.string.friends_copy_invite))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.friends_share_listening), modifier = Modifier.weight(1f))
                    Switch(
                        checked = shareListening,
                        onCheckedChange = {
                            shareListening = it
                            Settings.shared.friendsShareListening = it
                            if (!it) act { FriendsClient.clearNowPlaying() }
                        },
                    )
                }
            }
        }

        item { SectionTitle(stringResource(Res.string.friends_listening_now)) }
        if (current == null) {
            item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        }
        items(current?.members.orEmpty(), key = { "now_${it.id}" }) { friend ->
            NowPlayingRow(
                friend = friend,
                isMe = friend.id == current?.me,
                onPlay = { song -> playbackController?.let { playShared(it, song) } },
            )
        }

        item { SectionTitle(stringResource(Res.string.friends_takes)) }
        if (current != null && current.takes.isEmpty()) {
            item {
                Text(
                    stringResource(Res.string.friends_no_takes),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        items(current?.takes.orEmpty(), key = { "take_${it.id}" }) { take ->
            TakeCard(
                take = take,
                author = names[take.memberId].orEmpty(),
                onVote = { vote -> act { FriendsClient.vote(take.id, vote) } },
                onPlay = { playbackController?.let { playShared(it, take.song) } },
            )
        }

        if (others.isNotEmpty()) {
            item { SectionTitle(stringResource(Res.string.friends_taste_match)) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(others, key = { "match_${it.id}" }) { friend ->
                        tasteMatch(me?.crate, friend.crate)?.let { (share, shared) ->
                            GlassCard(Modifier.width(156.dp)) {
                                Text("${(share * 100).toInt()}%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text(friend.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    pluralStringResource(Res.plurals.friends_artists_in_common, shared, shared),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        item { SectionTitle(stringResource(Res.string.friends_crates)) }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(stringResource(Res.string.friends_crate_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    enabled = !sharingCrate,
                    onClick = {
                        sharingCrate = true
                        act {
                            try {
                                val badges = database.listeningBadges().map { badgeNames.getValue(it) }
                                FriendsClient.setCrate(database.crateAlbums(), badges)
                            } finally {
                                sharingCrate = false
                            }
                        }
                    },
                ) { Text(stringResource(Res.string.friends_share_crate)) }
            }
        }
        items(current?.members?.filter { it.crate != null }.orEmpty(), key = { "crate_${it.id}" }) { friend ->
            CrateShelf(friend = friend, isMe = friend.id == current?.me, onOpenAlbum = onOpenAlbum)
        }

        item {
            TextButton(onClick = { confirmLeave = true }, modifier = Modifier.padding(horizontal = 12.dp, vertical = 16.dp)) {
                Text(stringResource(Res.string.friends_leave), color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(stringResource(Res.string.friends_leave)) },
            text = { Text(stringResource(Res.string.friends_leave_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    scope.launch {
                        try {
                            FriendsClient.leave()
                            onLeft()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: FriendsException) {
                            error = e
                        }
                    }
                }) { Text(stringResource(Res.string.friends_leave), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 2.dp),
    )
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
    ) {
        Column(Modifier.padding(14.dp)) { content() }
    }
}

@Composable
private fun Avatar(
    id: String,
    name: String,
    live: Boolean,
    size: Int,
) {
    Box {
        Box(
            Modifier.size(size.dp).clip(CircleShape).background(avatarColor(id)),
            contentAlignment = Alignment.Center,
        ) {
            Text(name.take(1).uppercase(), color = Color.Black, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
        if (live) {
            val pulse by rememberInfiniteTransition(label = "livePulse").animateFloat(
                initialValue = 1f,
                targetValue = 1.35f,
                animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
                label = "livePulseScale",
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(13.dp)
                    .graphicsLayer {
                        scaleX = pulse
                        scaleY = pulse
                    }.clip(CircleShape)
                    .background(Color(0xFF5EE0B5)),
            )
        }
    }
}

@Composable
private fun NowPlayingRow(
    friend: FriendMember,
    isMe: Boolean,
    onPlay: (SharedSong) -> Unit,
) {
    val song = friend.nowPlaying?.takeIf { friend.live }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = song?.songId != null) { song?.let(onPlay) }
                .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(friend.id, friend.name, live = song != null, size = 46)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (isMe) stringResource(Res.string.friends_you, friend.name) else friend.name,
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                song?.let { "${it.title} · ${it.artist}" } ?: stringResource(Res.string.friends_not_playing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (song?.thumbnail != null) {
            AsyncImage(
                url = song.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
            )
        }
    }
}

@Composable
private fun TakeCard(
    take: SongTake,
    author: String,
    onVote: (TakeVote?) -> Unit,
    onPlay: () -> Unit,
) {
    GlassCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(enabled = take.song.songId != null, onClick = onPlay)) {
            Avatar(take.memberId, author, live = false, size = 28)
            Spacer(Modifier.width(10.dp))
            Text(
                "$author · ${take.song.title} — ${take.song.artist}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("★".repeat(take.rating), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
        if (take.tags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(take.tags.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        take.text?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VoteChip(
                label = "${stringResource(Res.string.friends_agree)} ${take.agree}",
                selected = take.myVote == TakeVote.AGREE.wire,
                onClick = { onVote(if (take.myVote == TakeVote.AGREE.wire) null else TakeVote.AGREE) },
            )
            VoteChip(
                label = "${stringResource(Res.string.friends_disagree)} ${take.disagree}",
                selected = take.myVote == TakeVote.DISAGREE.wire,
                onClick = { onVote(if (take.myVote == TakeVote.DISAGREE.wire) null else TakeVote.DISAGREE) },
            )
        }
    }
}

@Composable
private fun VoteChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
        interactionSource = interaction,
        modifier = Modifier.pressBounce(interaction, pressedScale = 0.92f),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
    }
}

@Composable
private fun CrateShelf(
    friend: FriendMember,
    isMe: Boolean,
    onOpenAlbum: (String) -> Unit,
) {
    val crate = friend.crate ?: return
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(
            if (isMe) stringResource(Res.string.friends_you, friend.name) else friend.name,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        if (crate.badges.isNotEmpty()) {
            Text(
                crate.badges.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(crate.albums) { album ->
                Column(Modifier.width(112.dp).clickable(enabled = album.albumId != null) { album.albumId?.let(onOpenAlbum) }) {
                    AsyncImage(
                        url = album.thumbnail,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(112.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    )
                    Text(album.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        album.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
