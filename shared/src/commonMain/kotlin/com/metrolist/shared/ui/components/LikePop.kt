package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

private const val LIKE_POP_PEAK_SCALE = 1.35f
private const val LIKE_POP_GROW_MS = 110

/** Pops the icon when [isLiked] turns on; composing an already-liked icon and unliking stay still. */
@Composable
fun Modifier.likePop(isLiked: Boolean): Modifier {
    val scale = remember { Animatable(1f) }
    val previous = remember { booleanArrayOf(isLiked) }
    LaunchedEffect(isLiked) {
        val wasLiked = previous[0]
        previous[0] = isLiked
        if (!isLiked || wasLiked) {
            scale.snapTo(1f)
            return@LaunchedEffect
        }
        scale.animateTo(LIKE_POP_PEAK_SCALE, tween(LIKE_POP_GROW_MS))
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
