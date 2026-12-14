@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.wrapped

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.metrolist.shared.db.HistoryStatisticsSnapshot
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.statistics_share_failed
import com.metrolist.shared.generated.resources.wrapped_share_story
import com.metrolist.shared.generated.resources.wrapped_story_artists_tab
import com.metrolist.shared.generated.resources.wrapped_story_brand
import com.metrolist.shared.generated.resources.wrapped_story_days
import com.metrolist.shared.generated.resources.wrapped_story_footer
import com.metrolist.shared.generated.resources.wrapped_story_hint
import com.metrolist.shared.generated.resources.wrapped_story_listened
import com.metrolist.shared.generated.resources.wrapped_story_minutes_tab
import com.metrolist.shared.generated.resources.wrapped_story_minutes_unit
import com.metrolist.shared.generated.resources.wrapped_story_songs_tab
import com.metrolist.shared.generated.resources.wrapped_story_top_artists
import com.metrolist.shared.generated.resources.wrapped_story_top_songs
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.screens.StatisticsItem
import com.metrolist.shared.ui.screens.statisticsDuration
import com.metrolist.shared.ui.statistics.rememberStatisticsFormatter
import com.metrolist.shared.ui.utils.configurePreparedArtwork
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val PhotocardPaper = Color(0xFFF5F5F7)
private val PhotocardInk = Color(0xFF0A0A0A)
private val PhotocardMuted = Color(0xFF5A5A60)
private val PhotocardPlaceholder = Color(0xFF2A2A2E)
private val StoryInk = Color(0xFFF5F5F7)

// The story is drawn on a 360 x 640 grid and scaled up to the 1080 x 1920 size stories use.
private const val STORY_SCALE = 3f
private const val STORY_WIDTH = 360f
private const val STORY_HEIGHT = 640f
private const val STORY_TOP_ARTISTS = 5
private const val STORY_TOP_SONGS = 5
private const val STORY_ARTWORK_PIXELS = 600

internal enum class WrappedStoryCard {
    MINUTES,
    ARTISTS,
    SONGS,
}

internal fun WrappedChapter.storyCard(): WrappedStoryCard =
    when (this) {
        WrappedChapter.ARTISTS, WrappedChapter.MIX -> WrappedStoryCard.ARTISTS
        WrappedChapter.TRACKS, WrappedChapter.ALBUMS -> WrappedStoryCard.SONGS
        else -> WrappedStoryCard.MINUTES
    }

internal data class WrappedStoryEntry(
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
)

internal data class WrappedStoryText(
    val brand: String,
    val year: String,
    val footer: String,
    val listened: String,
    val minutes: String,
    val minutesUnit: String,
    val days: String,
    val topArtists: String,
    val topSongs: String,
    val artists: List<WrappedStoryEntry>,
    val songs: List<WrappedStoryEntry>,
)

/** A photocard: the artist's photo in a white frame, with the rank on the photo and the name underneath. */
@Composable
internal fun WrappedPhotocard(
    entry: WrappedStoryEntry,
    rank: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .shadow(18.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(PhotocardPaper)
            .padding(start = 6.dp, top = 6.dp, end = 6.dp),
    ) {
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(11.dp)).background(PhotocardPlaceholder)) {
            AsyncImage(entry.imageUrl, Modifier.fillMaxSize(), contentDescription = null, contentScale = ContentScale.Crop)
            Text(
                "#$rank",
                color = StoryInk,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier =
                    Modifier
                        .padding(7.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
            Text(
                entry.title,
                color = PhotocardInk,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                entry.subtitle,
                color = PhotocardMuted,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The top three artists as a fanned hand of photocards that deal themselves in when the chapter appears. */
@Composable
internal fun BoxScope.WrappedPhotocardFan(
    entries: List<WrappedStoryEntry>,
    visible: Boolean,
    motionEnabled: Boolean,
    side: Dp,
) {
    val lead = side * 0.5f
    val sideWidth = side * 0.36f
    val deal = remember { Animatable(if (motionEnabled) 0f else 1f) }
    LaunchedEffect(visible, motionEnabled) {
        if (!motionEnabled) {
            deal.snapTo(1f)
        } else if (visible) {
            deal.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
        } else {
            deal.snapTo(0f)
        }
    }
    // Back to front: the second and third cards sit behind the first.
    listOf(1 to -1, 2 to 1, 0 to 0).forEach { (index, direction) ->
        val entry = entries.getOrNull(index) ?: return@forEach
        val width = if (index == 0) lead else sideWidth
        WrappedPhotocard(
            entry,
            index + 1,
            Modifier
                .align(Alignment.Center)
                .offset(x = side * 0.27f * direction, y = if (index == 0) 0.dp else side * 0.06f)
                .width(width)
                .aspectRatio(0.68f)
                .graphicsLayer {
                    val progress = deal.value
                    rotationZ = 10f * direction * progress
                    translationY = (1f - progress) * size.height * 0.6f
                    alpha = progress.coerceIn(0f, 1f)
                },
        )
    }
}

@Composable
internal fun wrappedStoryArtists(snapshot: HistoryStatisticsSnapshot): List<WrappedStoryEntry> =
    snapshot.artists.take(STORY_TOP_ARTISTS).map {
        WrappedStoryEntry(it.name, statisticsDuration(it.playTimeMs), it.thumbnailUrl)
    }

@Composable
private fun wrappedStorySongs(snapshot: HistoryStatisticsSnapshot): List<WrappedStoryEntry> =
    snapshot.songs.take(STORY_TOP_SONGS).map { WrappedStoryEntry(it.title, it.artists, it.thumbnailUrl) }

/** Full-screen sheet that turns a Wrapped card into a 1080 x 1920 story image and shares it. */
@Composable
internal fun WrappedStorySheet(
    snapshot: HistoryStatisticsSnapshot,
    year: Int,
    initialCard: WrappedStoryCard,
    onExport: suspend (ImageBitmap) -> Boolean,
    onDismiss: () -> Unit,
) {
    val formatter = rememberStatisticsFormatter()
    val minutes = snapshot.totals.playTimeMs / 60_000
    val days = (minutes / (60 * 24)).toInt()
    val appName = stringResource(Res.string.app_name)
    val artists = wrappedStoryArtists(snapshot)
    val songs = wrappedStorySongs(snapshot)
    val text =
        WrappedStoryText(
            brand = stringResource(Res.string.wrapped_story_brand, appName).uppercase(),
            year = year.toString(),
            footer = stringResource(Res.string.wrapped_story_footer, appName),
            listened = stringResource(Res.string.wrapped_story_listened),
            minutes = formatter.number(minutes),
            minutesUnit = pluralStringResource(Res.plurals.wrapped_story_minutes_unit, minutes.toInt(), minutes.toInt()),
            days = pluralStringResource(Res.plurals.wrapped_story_days, days, days),
            topArtists = stringResource(Res.string.wrapped_story_top_artists),
            topSongs = stringResource(Res.string.wrapped_story_top_songs),
            artists = artists,
            songs = songs,
        )
    val cards =
        buildList {
            add(WrappedStoryCard.MINUTES to stringResource(Res.string.wrapped_story_minutes_tab))
            if (artists.isNotEmpty()) add(WrappedStoryCard.ARTISTS to stringResource(Res.string.wrapped_story_artists_tab))
            if (songs.isNotEmpty()) add(WrappedStoryCard.SONGS to stringResource(Res.string.wrapped_story_songs_tab))
        }
    var card by remember { mutableStateOf(cards.firstOrNull { it.first == initialCard }?.first ?: WrappedStoryCard.MINUTES) }
    val typography = MaterialTheme.typography
    val headlineStyle = wrappedTitleStyle()
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val direction = LocalLayoutDirection.current
    val context = LocalPlatformContext.current
    var artwork by remember { mutableStateOf<Map<String, ImageBitmap>?>(null) }
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val urls = (artists + songs).mapNotNull { it.imageUrl }.distinct()
        artwork =
            coroutineScope {
                urls
                    .map { url ->
                        async {
                            try {
                                withTimeoutOrNull(10_000) {
                                    SingletonImageLoader
                                        .get(context)
                                        .execute(
                                            ImageRequest
                                                .Builder(context)
                                                .data(url)
                                                .size(STORY_ARTWORK_PIXELS)
                                                .configurePreparedArtwork()
                                                .build(),
                                        ).image
                                        ?.toImageBitmap()
                                }?.let { url to it }
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }.awaitAll()
                    .filterNotNull()
                    .toMap()
            }
    }
    LaunchedEffect(card, artwork) {
        val loaded = artwork ?: return@LaunchedEffect
        image = null
        image =
            withContext(Dispatchers.Default) {
                renderWrappedStory(card, text, loaded, measurer, typography.bodyLarge, headlineStyle, direction)
            }
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = StoryInk) {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(Res.string.wrapped_share_story),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss, enabled = !busy) {
                        Icon(MetrolistIcons.Filled.Close, contentDescription = stringResource(Res.string.close))
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(STORY_WIDTH / STORY_HEIGHT, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(24.dp))
                        .background(PhotocardPlaceholder),
                    contentAlignment = Alignment.Center,
                ) {
                    val current = image
                    if (current == null) {
                        ContainedLoadingIndicator()
                    } else {
                        Image(current, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cards.forEach { (value, label) ->
                        val selected = value == card
                        Surface(
                            onClick = { card = value },
                            shape = CircleShape,
                            color = if (selected) StoryInk else Color.Transparent,
                            contentColor = if (selected) Color.Black else StoryInk,
                            border = if (selected) null else BorderStroke(1.dp, StoryInk.copy(alpha = 0.25f)),
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
                if (failed) {
                    Text(stringResource(Res.string.statistics_share_failed), color = MaterialTheme.colorScheme.error)
                }
                Button(
                    onClick = {
                        val current = image ?: return@Button
                        busy = true
                        failed = false
                        scope.launch {
                            try {
                                failed = !onExport(current)
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                failed = true
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = image != null && !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(containerColor = StoryInk, contentColor = Color.Black),
                ) {
                    Icon(MetrolistIcons.Outlined.Share, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(Res.string.wrapped_share_story), fontWeight = FontWeight.Bold)
                }
                Text(
                    stringResource(Res.string.wrapped_story_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = StoryInk.copy(alpha = 0.6f),
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

internal fun renderWrappedStory(
    card: WrappedStoryCard,
    text: WrappedStoryText,
    artwork: Map<String, ImageBitmap>,
    measurer: TextMeasurer,
    body: TextStyle,
    headline: TextStyle,
    layoutDirection: LayoutDirection,
): ImageBitmap {
    val width = (STORY_WIDTH * STORY_SCALE).toInt()
    val height = (STORY_HEIGHT * STORY_SCALE).toInt()
    // One density unit is one point of the 360 x 640 design grid, so sizes below read as design points.
    val density = Density(STORY_SCALE)
    val bitmap = ImageBitmap(width, height)

    fun measure(
        value: String,
        style: TextStyle,
        maxWidth: Float,
        lines: Int = 1,
    ): TextLayoutResult =
        measurer.measure(
            value,
            style = style,
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
            constraints = Constraints(maxWidth = (maxWidth * STORY_SCALE).toInt().coerceAtLeast(1)),
            density = density,
            layoutDirection = layoutDirection,
        )

    fun style(
        size: Int,
        weight: FontWeight,
        color: Color = StoryInk,
        base: TextStyle = body,
    ) = base.copy(color = color, fontSize = size.sp, lineHeight = (size * 1.08f).sp, fontWeight = weight, letterSpacing = 0.sp)

    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(width.toFloat(), height.toFloat())) {
        fun p(value: Float) = value * STORY_SCALE

        fun DrawScope.textAt(
            layout: TextLayoutResult,
            x: Float,
            y: Float,
        ) = drawText(layout, topLeft = Offset(p(x), p(y)))

        drawRect(Color.Black)
        val glowCenter = Offset(p(70f), p(110f))
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.13f), Color.Transparent), glowCenter, p(300f)),
            p(300f),
            glowCenter,
        )

        val brand = measure(text.brand, style(12, FontWeight.Bold).copy(letterSpacing = 1.6.sp), 240f)
        textAt(brand, 28f, 28f)
        val year = measure(text.year, style(12, FontWeight.Bold), 80f)
        drawText(year, topLeft = Offset(p(STORY_WIDTH - 28f) - year.size.width, p(28f)))

        val footer = measure(text.footer, style(13, FontWeight.SemiBold, StoryInk.copy(alpha = 0.7f)), 260f)
        drawCircle(StoryInk.copy(alpha = 0.7f), p(9f), Offset(p(37f), p(STORY_HEIGHT - 37f)))
        drawText(footer, topLeft = Offset(p(54f), p(STORY_HEIGHT - 37f) - footer.size.height / 2f))

        when (card) {
            WrappedStoryCard.MINUTES -> {
                var y = 150f
                val listened = measure(text.listened, style(20, FontWeight.SemiBold, StoryInk.copy(alpha = 0.75f)), 304f)
                textAt(listened, 28f, y)
                y += listened.size.height / STORY_SCALE + 4f
                val number = measure(text.minutes, style(84, FontWeight.Black, base = headline), 304f)
                textAt(number, 28f, y)
                y += number.size.height / STORY_SCALE
                val unit = measure(text.minutesUnit, style(36, FontWeight.Bold, base = headline), 304f)
                textAt(unit, 28f, y)
                y += unit.size.height / STORY_SCALE + 14f
                textAt(measure(text.days, style(15, FontWeight.Medium, StoryInk.copy(alpha = 0.7f)), 304f), 28f, y)
                val row = text.artists.take(3)
                if (row.isNotEmpty()) {
                    // Back to front, like a hand of cards: second left, third right, first on top in the middle.
                    listOf(1 to -1, 2 to 1, 0 to 0).forEach { (index, direction) ->
                        val entry = row.getOrNull(index) ?: return@forEach
                        val (w, h) = if (index == 0) 118f to 170f else 104f to 150f
                        val x = STORY_WIDTH / 2f - w / 2f + direction * 106f
                        // Side cards sit lower than the first so their names show below it.
                        val top = STORY_HEIGHT - 86f - 170f + if (index == 0) 0f else 32f
                        drawPhotocard(entry, index + 1, x, top, w, h, 8f * direction, artwork, ::measure, ::style, body)
                    }
                }
            }

            WrappedStoryCard.ARTISTS -> {
                textAt(measure(text.topArtists, style(20, FontWeight.SemiBold, StoryInk.copy(alpha = 0.75f)), 304f), 28f, 84f)
                listOf(1 to -1, 2 to 1, 0 to 0).forEach { (index, direction) ->
                    val entry = text.artists.getOrNull(index) ?: return@forEach
                    val (w, h) = if (index == 0) 150f to 220f else 112f to 164f
                    val x = STORY_WIDTH / 2f - w / 2f + direction * 112f
                    val top = 124f + if (index == 0) 0f else 98f
                    drawPhotocard(entry, index + 1, x, top, w, h, 10f * direction, artwork, ::measure, ::style, body)
                }
                var y = 436f
                text.artists.drop(3).forEachIndexed { offset, entry ->
                    val rank = measure((offset + 4).toString(), style(15, FontWeight.Bold, StoryInk.copy(alpha = 0.5f)), 30f)
                    val name = measure(entry.title, style(15, FontWeight.SemiBold), 200f)
                    val hours = measure(entry.subtitle, style(15, FontWeight.Medium, StoryInk.copy(alpha = 0.6f)), 90f)
                    textAt(rank, 28f, y)
                    textAt(name, 52f, y)
                    drawText(hours, topLeft = Offset(p(STORY_WIDTH - 28f) - hours.size.width, p(y)))
                    y += 30f
                }
            }

            WrappedStoryCard.SONGS -> {
                textAt(measure(text.topSongs, style(20, FontWeight.SemiBold, StoryInk.copy(alpha = 0.75f)), 304f), 24f, 120f)
                var y = 160f
                text.songs.forEachIndexed { index, entry ->
                    val rank = measure((index + 1).toString(), style(24, FontWeight.Black, base = headline), 24f)
                    textAt(rank, 24f, y + 29f - rank.size.height / STORY_SCALE / 2f)
                    drawArtwork(artwork[entry.imageUrl], 56f, y, 58f, 58f, 12f)
                    val title = measure(entry.title, style(17, FontWeight.Bold), 220f)
                    val artist = measure(entry.subtitle, style(13, FontWeight.Medium, StoryInk.copy(alpha = 0.65f)), 220f)
                    val block = (title.size.height + artist.size.height) / STORY_SCALE
                    textAt(title, 126f, y + 29f - block / 2f)
                    textAt(artist, 126f, y + 29f - block / 2f + title.size.height / STORY_SCALE)
                    y += 70f
                }
            }
        }
    }
    return bitmap
}

/** Draws [image] center-cropped into a rounded box given in design points. */
private fun DrawScope.drawArtwork(
    image: ImageBitmap?,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    radius: Float,
) {
    val s = STORY_SCALE
    val path =
        Path().apply {
            addRoundRect(RoundRect(x * s, y * s, (x + w) * s, (y + h) * s, CornerRadius(radius * s)))
        }
    clipPath(path) {
        drawRect(PhotocardPlaceholder, Offset(x * s, y * s), Size(w * s, h * s))
        if (image != null) {
            val target = w / h
            val source = image.width.toFloat() / image.height
            val cropWidth = if (source > target) (image.height * target).toInt() else image.width
            val cropHeight = if (source > target) image.height else (image.width / target).toInt()
            drawImage(
                image,
                srcOffset = IntOffset((image.width - cropWidth) / 2, (image.height - cropHeight) / 2),
                srcSize = IntSize(cropWidth, cropHeight),
                dstOffset = IntOffset((x * s).toInt(), (y * s).toInt()),
                dstSize = IntSize((w * s).toInt(), (h * s).toInt()),
            )
        }
    }
}

private fun DrawScope.drawPhotocard(
    entry: WrappedStoryEntry,
    rank: Int,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    degrees: Float,
    artwork: Map<String, ImageBitmap>,
    measure: (String, TextStyle, Float, Int) -> TextLayoutResult,
    style: (Int, FontWeight, Color, TextStyle) -> TextStyle,
    font: TextStyle,
) {
    val s = STORY_SCALE
    val frame = 7f
    val caption = 44f
    rotate(degrees, Offset((x + w / 2f) * s, (y + h / 2f) * s)) {
        // A soft shadow under the card, then the white frame.
        drawRoundRect(
            Color.Black.copy(alpha = 0.3f),
            Offset(x * s, (y + 6f) * s),
            Size(w * s, h * s),
            CornerRadius(18f * s),
        )
        drawRoundRect(PhotocardPaper, Offset(x * s, y * s), Size(w * s, h * s), CornerRadius(18f * s))
        val photoHeight = h - frame - caption
        drawArtwork(artwork[entry.imageUrl], x + frame, y + frame, w - frame * 2, photoHeight, 12f)
        val badgeStyle = style(11, FontWeight.Bold, StoryInk, font)
        val badge = measure("#$rank", badgeStyle, 60f, 1)
        val badgeWidth = badge.size.width / s + 16f
        drawRoundRect(
            Color.Black.copy(alpha = 0.55f),
            Offset((x + frame + 8f) * s, (y + frame + 8f) * s),
            Size(badgeWidth * s, 22f * s),
            CornerRadius(11f * s),
        )
        drawText(
            badge,
            topLeft = Offset((x + frame + 16f) * s, (y + frame + 8f + 11f) * s - badge.size.height / 2f),
        )
        val name = measure(entry.title, style(15, FontWeight.Black, PhotocardInk, font), w - 22f, 1)
        val detail = measure(entry.subtitle, style(10, FontWeight.SemiBold, PhotocardMuted, font), w - 22f, 1)
        val textTop = y + h - caption + (caption - (name.size.height + detail.size.height) / s) / 2f
        drawText(name, topLeft = Offset((x + 11f) * s, textTop * s))
        drawText(detail, topLeft = Offset((x + 11f) * s, textTop * s + name.size.height))
    }
}
