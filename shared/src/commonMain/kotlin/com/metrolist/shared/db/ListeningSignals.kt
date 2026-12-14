/*
 * Midnight (fork of Metrolist) — GPL-3.0
 */

package com.metrolist.shared.db

import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.model.SongItem
import kotlin.math.pow
import kotlin.random.Random

/** Per-song listening history used by smart shuffle and the skipped-songs cleanup. */
data class SongListeningSignal(
    val songId: String,
    val plays: Int,
    val skips: Int,
    val lastPlayedAt: Long?,
)

/** A play shorter than this, of a song longer than [SKIP_MIN_SONG_SECONDS], counts as a skip. */
const val SKIP_THRESHOLD_MS = 30_000L
const val SKIP_MIN_SONG_SECONDS = 60

private const val RECENT_WINDOW_MS = 2L * 60 * 60 * 1000
private const val MIN_PLAYS_FOR_SKIP_RATE = 2
private const val MIN_WEIGHT = 0.02

/**
 * Weight of a song in smart shuffle: songs that are usually skipped and songs heard in the
 * last two hours are pushed towards the end of the queue instead of being removed.
 */
fun smartShuffleWeight(
    signal: SongListeningSignal?,
    nowMs: Long,
): Double {
    if (signal == null) return 1.0
    var weight = 1.0
    if (signal.plays >= MIN_PLAYS_FOR_SKIP_RATE) {
        val skipRate = signal.skips.toDouble() / signal.plays
        weight *= 1.0 - 0.85 * skipRate
    }
    val last = signal.lastPlayedAt
    if (last != null && nowMs - last in 0..RECENT_WINDOW_MS) weight *= 0.15
    return weight.coerceAtLeast(MIN_WEIGHT)
}

/**
 * Returns a permutation of `0 until songIds.size`: a weighted random order (Efraimidis–Spirakis)
 * where heavier songs tend to come first. Every song is kept.
 */
fun smartShuffleOrder(
    songIds: List<String>,
    signals: Map<String, SongListeningSignal>,
    nowMs: Long,
    random: Random = Random.Default,
): List<Int> =
    songIds.indices
        .map { index ->
            val weight = smartShuffleWeight(signals[songIds[index]], nowMs)
            val u = random.nextDouble().coerceAtLeast(Double.MIN_VALUE)
            index to u.pow(1.0 / weight)
        }.sortedByDescending { it.second }
        .map { it.first }

/** Songs skipped most of the time, worst first. */
fun frequentlySkipped(
    signals: Collection<SongListeningSignal>,
    minPlays: Int = 3,
    minSkipRate: Double = 0.6,
): List<SongListeningSignal> =
    signals
        .filter { it.plays >= minPlays && it.skips.toDouble() / it.plays >= minSkipRate }
        .sortedWith(compareByDescending<SongListeningSignal> { it.skips.toDouble() / it.plays }.thenByDescending { it.plays })

/** Library songs that are skipped most of the time, worst first. */
suspend fun MusicDatabase.alwaysSkippedSongs(): List<SongItem> {
    val skipped = frequentlySkipped(dao().allSongListeningSignals(minPlays = 3))
    if (skipped.isEmpty()) return emptyList()
    val songs = dao().getSongsByIds(skipped.map { it.songId }).associateBy { it.id }
    return skipped.mapNotNull { songs[it.songId]?.toSongItem() }
}

/** An artist and how often their songs were played in a period. */
data class ArtistPlays(
    val name: String,
    val plays: Int,
)

/** An album ranked by total listening time, as used for a friends crate. */
data class TopAlbumRow(
    val albumId: String,
    val title: String?,
    val thumbnail: String?,
    val artist: String?,
    val playTime: Long,
)
