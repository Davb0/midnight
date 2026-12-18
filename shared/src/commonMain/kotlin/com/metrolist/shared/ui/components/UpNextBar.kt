package com.metrolist.shared.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.up_next
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

/** Height the Midnight "Up next" bar takes under the classic player controls, margins included. */
val UpNextBarSpace = 76.dp

/**
 * The frosted "Up next" bar at the bottom of the Midnight player: the next song in the queue,
 * opening the queue when tapped. Draws nothing when the queue has no next song.
 */
@Composable
fun UpNextBar(
    title: String?,
    artists: String?,
    thumbnail: String?,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (title == null) return
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .padding(bottom = 8.dp)
                .height(UpNextBarSpace - 8.dp)
                .clip(shape)
                .background(contentColor.copy(alpha = 0.08f))
                .border(BorderStroke(1.dp, contentColor.copy(alpha = 0.1f)), shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .padding(top = 6.dp, bottom = 6.dp)
                .size(width = 36.dp, height = 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(contentColor.copy(alpha = 0.3f)),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AsyncImage(
                url = thumbnail,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(40.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.up_next),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                    color = contentColor.copy(alpha = 0.6f),
                    maxLines = 1,
                )
                Text(
                    text = if (artists.isNullOrBlank()) title else "$title · $artists",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = MetrolistIcons.Outlined.KeyboardArrowUp,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.6f),
                modifier = Modifier.width(22.dp),
            )
        }
    }
}
