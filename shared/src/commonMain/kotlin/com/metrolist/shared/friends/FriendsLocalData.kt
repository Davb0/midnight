package com.metrolist.shared.friends

import com.metrolist.shared.db.MusicDatabase
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** Badges earned from the last 30 days of listening; each is computed on the device. */
enum class ListeningBadge {
    SUPERFAN,
    NIGHT_OWL,
    EXPLORER,
    ON_A_STREAK,
}

private const val CRATE_SIZE = 6
private const val TOP_ARTISTS_FOR_AI = 20
private const val BADGE_WINDOW_DAYS = 30
private const val SUPERFAN_PLAYS = 50
private const val EXPLORER_ARTISTS = 40
private const val NIGHT_OWL_MIN_PLAYS = 20
private const val NIGHT_OWL_SHARE = 0.25
private const val NIGHT_OWL_LAST_HOUR = 4
private const val STREAK_DAYS = 7

/** The albums played the most, as they appear in a crate. */
suspend fun MusicDatabase.crateAlbums(): List<SharedSong> =
    dao()
        .topAlbumsByPlayTime(CRATE_SIZE * 2)
        .mapNotNull { row ->
            val title = row.title?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            SharedSong(
                title = title,
                artist = row.artist?.takeIf(String::isNotBlank) ?: return@mapNotNull null,
                albumId = row.albumId,
                thumbnail = row.thumbnail,
            )
        }.take(CRATE_SIZE)

/** Names of the most played artists, sent with a prompt so suggestions match the listener. */
suspend fun MusicDatabase.topArtistNames(): List<String> {
    val since = Clock.System.now().minus(90.days).toEpochMilliseconds()
    return dao().topArtistPlaysSince(since, TOP_ARTISTS_FOR_AI).map { it.name }
}

suspend fun MusicDatabase.listeningBadges(
    now: Instant = Clock.System.now(),
    zone: TimeZone = TimeZone.currentSystemDefault(),
): List<ListeningBadge> {
    val since = now.minus(BADGE_WINDOW_DAYS.days).toEpochMilliseconds()
    val badges = mutableListOf<ListeningBadge>()
    val topArtistPlays = dao().topArtistPlaysSince(since, 1).firstOrNull()?.plays ?: 0
    if (topArtistPlays >= SUPERFAN_PLAYS) badges += ListeningBadge.SUPERFAN

    val timestamps = dao().playTimestampsSince(since)
    val localTimes = timestamps.map { Instant.fromEpochMilliseconds(it).toLocalDateTime(zone) }
    if (localTimes.size >= NIGHT_OWL_MIN_PLAYS) {
        val night = localTimes.count { it.hour <= NIGHT_OWL_LAST_HOUR }
        if (night.toDouble() / localTimes.size >= NIGHT_OWL_SHARE) badges += ListeningBadge.NIGHT_OWL
    }

    if (dao().distinctArtistsSince(since) >= EXPLORER_ARTISTS) badges += ListeningBadge.EXPLORER

    val today = now.toLocalDateTime(zone).date
    val streakStart = today.minus(DatePeriod(days = STREAK_DAYS - 1))
    val playedDays = localTimes.mapTo(hashSetOf()) { it.date }
    if ((0 until STREAK_DAYS).all { streakStart.plus(DatePeriod(days = it)) in playedDays }) {
        badges += ListeningBadge.ON_A_STREAK
    }
    return badges
}
