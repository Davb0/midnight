package com.metrolist.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.browse
import com.metrolist.shared.generated.resources.charts
import com.metrolist.shared.generated.resources.mood_and_genres
import com.metrolist.shared.generated.resources.new_releases
import com.metrolist.shared.generated.resources.prompt_playlist_title
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Where a Browse tile on the Search page leads. */
sealed interface BrowseDestination {
    data class YouTube(
        val browseId: String,
        val title: String,
    ) : BrowseDestination

    data object PromptPlaylist : BrowseDestination
}

private class BrowseTile(
    val label: StringResource,
    val icon: ImageVector,
    val background: Color,
    val accent: Color,
    val browseId: String?,
)

// Decorative tile colours from the Midnight search design; the text on them is always white.
private val BrowseTiles =
    listOf(
        BrowseTile(Res.string.charts, MetrolistIcons.Outlined.BarChart4Bars, Color(0xFF2B1B4A), Color(0xFFB07CFF), "FEmusic_charts"),
        BrowseTile(Res.string.new_releases, MetrolistIcons.Outlined.NewReleases, Color(0xFF4A2A0E), Color(0xFFFFB45E), "FEmusic_new_releases"),
        BrowseTile(Res.string.mood_and_genres, MetrolistIcons.Outlined.Palette, Color(0xFF13294B), Color(0xFF7FB2FF), "FEmusic_moods_and_genres"),
        BrowseTile(Res.string.prompt_playlist_title, MetrolistIcons.Outlined.AutoAwesome, Color(0xFF10332A), Color(0xFF62D59B), null),
    )

/** The "Browse" section of the Midnight search page: a two-column grid of colour tiles. */
@Composable
fun BrowseGrid(
    onOpen: (BrowseDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Text(
            text = stringResource(Res.string.browse),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BrowseTiles.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { tile ->
                        val label = stringResource(tile.label)
                        BrowseTileCard(
                            tile = tile,
                            label = label,
                            onClick = {
                                onOpen(tile.browseId?.let { BrowseDestination.YouTube(it, label) } ?: BrowseDestination.PromptPlaylist)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseTileCard(
    tile: BrowseTile,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            modifier
                .height(92.dp)
                .pressBounce(interactionSource)
                .clip(RoundedCornerShape(16.dp))
                .background(tile.background)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp).padding(end = 28.dp),
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 14.dp, y = 14.dp)
                .rotate(22f)
                .size(70.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(tile.accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = tile.icon,
                contentDescription = null,
                tint = tile.background,
                modifier = Modifier.size(28.dp).rotate(-22f).offset(x = (-8).dp, y = (-8).dp),
            )
        }
    }
}
