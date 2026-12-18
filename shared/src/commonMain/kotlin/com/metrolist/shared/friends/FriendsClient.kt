package com.metrolist.shared.friends

import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlin.random.Random

@Serializable
data class SharedSong(
    val title: String,
    val artist: String,
    val songId: String? = null,
    val albumId: String? = null,
    val album: String? = null,
    val thumbnail: String? = null,
    val listenTogetherRoom: String? = null,
)

@Serializable
data class FriendCrate(
    val albums: List<SharedSong> = emptyList(),
    val badges: List<String> = emptyList(),
    val updatedAt: Long? = null,
)

@Serializable
data class FriendMember(
    val id: String,
    val name: String,
    val crate: FriendCrate? = null,
    val nowPlaying: SharedSong? = null,
    val nowPlayingAt: Long? = null,
    val live: Boolean = false,
)

@Serializable
data class SongTake(
    val id: String,
    val memberId: String,
    val song: SharedSong,
    val rating: Int,
    val tags: List<String> = emptyList(),
    val text: String? = null,
    val createdAt: Long,
    val agree: Int = 0,
    val disagree: Int = 0,
    val myVote: String? = null,
)

@Serializable
data class FriendsFeed(
    val me: String,
    val members: List<FriendMember> = emptyList(),
    val takes: List<SongTake> = emptyList(),
)

@Serializable
data class SuggestedTrack(
    val title: String,
    val artist: String,
)

@Serializable
data class SuggestedPlaylist(
    val name: String? = null,
    val tracks: List<SuggestedTrack> = emptyList(),
    val remainingToday: Int? = null,
)

@Serializable
private data class Membership(
    val groupId: String,
    val memberId: String,
    val token: String,
    val invite: String? = null,
)

@Serializable
private data class ServerError(
    val error: String = "",
)

@Serializable
private data class InviteResponse(
    val invite: String = "",
)

@Serializable
private data class NameBody(
    val name: String,
    val invite: String? = null,
)

@Serializable
private data class CrateBody(
    val albums: List<SharedSong>,
    val badges: List<String>,
)

@Serializable
private data class TakeBody(
    val song: SharedSong,
    val rating: Int,
    val tags: List<String>,
    val text: String?,
)

@Serializable
private data class VoteBody(
    val vote: String?,
)

@Serializable
private data class PromptBody(
    val prompt: String,
    val topArtists: List<String>,
)

@Serializable
private data class PublicPromptBody(
    val prompt: String,
    val topArtists: List<String>,
    val device: String,
)

/** A failed server call; [code] is the server's error code, or "network" when it was not reached. */
class FriendsException(
    val code: String,
    val status: Int? = null,
) : Exception(code)

enum class TakeVote(
    val wire: String,
) {
    AGREE("agree"),
    DISAGREE("disagree"),
}

/**
 * Talks to the Midnight server (see server/ in this repository). Membership is kept in
 * secure settings, so it survives restarts and is never part of a backup.
 */
object FriendsClient {
    private val http: HttpClient by lazy { createHttpClient() }

    val isConfigured: Boolean
        get() = Settings.shared.friendsServerUrl.isNotBlank()

    val isMember: Boolean
        get() = isConfigured && Settings.shared.friendsToken.isNotBlank() && Settings.shared.friendsGroupId.isNotBlank()

    private fun base(): String = Settings.shared.friendsServerUrl.trim().trimEnd('/')

    private fun group(path: String): String = "${base()}/v1/g/${Settings.shared.friendsGroupId}/$path"

    private suspend inline fun <reified T> call(block: () -> HttpResponse): T {
        val response =
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw FriendsException("network")
            }
        if (!response.status.isSuccess()) {
            val code = runCatching { response.body<ServerError>().error }.getOrNull().orEmpty()
            throw FriendsException(code.ifBlank { "http_${response.status.value}" }, response.status.value)
        }
        return response.body()
    }

    private fun HttpRequestBuilder.authorized() {
        bearerAuth(Settings.shared.friendsToken)
    }

    private inline fun <reified B : Any> HttpRequestBuilder.jsonBody(body: B) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private fun remember(
        membership: Membership,
        name: String,
    ) {
        Settings.shared.friendsGroupId = membership.groupId
        Settings.shared.friendsMemberId = membership.memberId
        Settings.shared.friendsToken = membership.token
        Settings.shared.friendsName = name
        membership.invite?.let { Settings.shared.friendsInvite = it }
    }

    suspend fun createGroup(name: String) {
        val membership: Membership = call { http.post("${base()}/v1/groups") { jsonBody(NameBody(name)) } }
        remember(membership, name)
    }

    suspend fun join(
        invite: String,
        name: String,
    ) {
        val membership: Membership = call { http.post("${base()}/v1/join") { jsonBody(NameBody(name, invite.trim())) } }
        remember(membership.copy(invite = invite.trim()), name)
    }

    suspend fun feed(): FriendsFeed = call { http.get(group("feed")) { authorized() } }

    suspend fun invite(): String {
        val invite = call<InviteResponse> { http.get(group("invite")) { authorized() } }.invite
        if (invite.isNotBlank()) Settings.shared.friendsInvite = invite
        return invite
    }

    suspend fun setNowPlaying(song: SharedSong) {
        call<JsonObject> { http.put(group("presence")) { authorized(); jsonBody(song) } }
    }

    suspend fun clearNowPlaying() {
        call<JsonObject> { http.delete(group("presence")) { authorized() } }
    }

    suspend fun setCrate(
        albums: List<SharedSong>,
        badges: List<String>,
    ) {
        call<JsonObject> { http.put(group("crate")) { authorized(); jsonBody(CrateBody(albums, badges)) } }
    }

    suspend fun postTake(
        song: SharedSong,
        rating: Int,
        tags: List<String>,
        text: String?,
    ) {
        call<JsonObject> { http.post(group("takes")) { authorized(); jsonBody(TakeBody(song, rating, tags, text)) } }
    }

    suspend fun deleteTake(id: String) {
        call<JsonObject> { http.delete(group("takes/$id")) { authorized() } }
    }

    suspend fun vote(
        takeId: String,
        vote: TakeVote?,
    ) {
        call<JsonObject> { http.put(group("takes/$takeId/vote")) { authorized(); jsonBody(VoteBody(vote?.wire)) } }
    }

    suspend fun suggestPlaylist(
        prompt: String,
        topArtists: List<String>,
    ): SuggestedPlaylist =
        if (isMember) {
            call { http.post(group("ai/playlist")) { authorized(); jsonBody(PromptBody(prompt, topArtists)) } }
        } else {
            call { http.post("${base()}/v1/ai/playlist") { jsonBody(PublicPromptBody(prompt, topArtists, deviceId())) } }
        }

    /** A random id the server counts the public daily playlist allowance against; it identifies nothing else. */
    private fun deviceId(): String =
        Settings.shared.promptPlaylistDeviceId.ifBlank {
            val alphabet = ('a'..'z') + ('A'..'Z') + ('0'..'9')
            List(32) { alphabet[Random.nextInt(alphabet.size)] }.joinToString("").also { Settings.shared.promptPlaylistDeviceId = it }
        }

    /** Leaves the group on the server, deleting everything this member posted, then forgets it here. */
    suspend fun leave() {
        call<JsonObject> { http.delete(group("me")) { authorized() } }
        forget()
    }

    fun forget() {
        Settings.shared.friendsGroupId = ""
        Settings.shared.friendsMemberId = ""
        Settings.shared.friendsToken = ""
        Settings.shared.friendsInvite = ""
    }
}
