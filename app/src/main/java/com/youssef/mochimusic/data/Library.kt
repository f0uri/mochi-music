package com.youssef.mochimusic.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Everything the user keeps: likes, reposts, followed artists, saved playlists. */
internal data class LibrarySnapshot(
    val liked: Set<String> = emptySet(),
    val reposted: Set<String> = emptySet(),
    val followedArtists: Set<String> = emptySet(),
    val savedPlaylists: Set<String> = emptySet(),
    /**
     * The account's profile travels in the same document as the library, so the handle and the
     * name come back after a reinstall the way the likes do. They are null until first sign-in.
     */
    val handle: String? = null,
    val displayName: String? = null,
)

/**
 * The single place the library is read and written. The screens never touch
 * storage: the local store and a signed-in remote store are interchangeable
 * behind this interface.
 */
internal interface LibraryRepository {
    val snapshot: StateFlow<LibrarySnapshot>
    suspend fun toggleLike(trackId: String)

    /**
     * Reposting is the same kind of fact as liking: something this account did to a track, kept
     * with the account. It lives here for the same reason the likes do, and because a repost that
     * disappears when the profile page leaves composition is a button that lies.
     */
    suspend fun toggleRepost(trackId: String)

    suspend fun toggleFollowArtist(name: String)
    suspend fun savePlaylist(id: String)

    /** Writes the account's profile: the handle once, and the name when it is edited. */
    suspend fun updateProfile(handle: String? = null, displayName: String? = null)

    /** Forgets the handle, the name and the likes. Signing out leaves nothing of this account. */
    suspend fun forgetAccount()

    /** Adds anything a signed-in account has that this device does not. */
    suspend fun merge(other: LibrarySnapshot)

    suspend fun refresh()
}

/**
 * A signed-in backend. Implement this with Cloudflare or Firebase; nothing else
 * in the app changes. There is deliberately no implementation here: the backend
 * has not been chosen.
 */
internal interface LibraryRemoteSource {
    suspend fun pull(): LibrarySnapshot
    suspend fun push(snapshot: LibrarySnapshot)
}

/** Used while signed out, and as the base store under a remote one. */
internal class LocalLibraryRepository(context: Context) : LibraryRepository {

    private val prefs = context.applicationContext.getSharedPreferences("library", Context.MODE_PRIVATE)

    private val state = MutableStateFlow(
        LibrarySnapshot(
            liked = prefs.getStringSet("liked", emptySet())?.toSet() ?: emptySet(),
            reposted = prefs.getStringSet("reposted", emptySet())?.toSet() ?: emptySet(),
            followedArtists = prefs.getStringSet("artists", emptySet())?.toSet() ?: emptySet(),
            savedPlaylists = prefs.getStringSet("playlists", emptySet())?.toSet() ?: emptySet(),
            handle = prefs.getString("handle", null),
            displayName = prefs.getString("display_name", null),
        ),
    )

    override val snapshot: StateFlow<LibrarySnapshot> = state.asStateFlow()

    override suspend fun toggleLike(trackId: String) {
        state.value = state.value.let {
            it.copy(liked = if (trackId in it.liked) it.liked - trackId else it.liked + trackId)
        }
        persist()
    }

    override suspend fun toggleRepost(trackId: String) {
        state.value = state.value.let {
            it.copy(reposted = if (trackId in it.reposted) it.reposted - trackId else it.reposted + trackId)
        }
        persist()
    }

    override suspend fun toggleFollowArtist(name: String) {
        state.value = state.value.let {
            it.copy(
                followedArtists = if (name in it.followedArtists) {
                    it.followedArtists - name
                } else {
                    it.followedArtists + name
                },
            )
        }
        persist()
    }

    override suspend fun savePlaylist(id: String) {
        state.value = state.value.let { it.copy(savedPlaylists = it.savedPlaylists + id) }
        persist()
    }

    override suspend fun updateProfile(handle: String?, displayName: String?) {
        state.value = state.value.copy(
            handle = handle ?: state.value.handle,
            displayName = displayName ?: state.value.displayName,
        )
        persist()
    }

    override suspend fun forgetAccount() {
        prefs.edit().clear().apply()
        state.value = LibrarySnapshot()
    }

    override suspend fun merge(other: LibrarySnapshot) {
        val current = state.value
        state.value = current.copy(
            liked = current.liked + other.liked,
            reposted = current.reposted + other.reposted,
            followedArtists = current.followedArtists + other.followedArtists,
            savedPlaylists = current.savedPlaylists + other.savedPlaylists,
            // A handle is owned once and never swapped; a name is adopted only if this device
            // has none, so an old document can never overwrite what was just edited here.
            handle = current.handle ?: other.handle,
            displayName = current.displayName ?: other.displayName,
        )
        persist()
    }

    override suspend fun refresh() = Unit

    private fun persist() {
        val current = state.value
        prefs.edit()
            .putStringSet("liked", current.liked)
            .putStringSet("reposted", current.reposted)
            .putStringSet("artists", current.followedArtists)
            .putStringSet("playlists", current.savedPlaylists)
            .putString("handle", current.handle)
            .putString("display_name", current.displayName)
            .apply()
    }
}

/**
 * Local store plus a signed-in backend. Writes land locally first, then push.
 * Refresh pulls the account's library and merges it in, so what someone follows
 * and saves comes back with their account.
 */
internal class SyncedLibraryRepository(
    private val local: LibraryRepository,
    private val remote: LibraryRemoteSource,
) : LibraryRepository {

    override val snapshot: StateFlow<LibrarySnapshot> = local.snapshot

    override suspend fun toggleLike(trackId: String) {
        local.toggleLike(trackId)
        push()
    }

    override suspend fun toggleRepost(trackId: String) {
        local.toggleRepost(trackId)
        push()
    }

    override suspend fun toggleFollowArtist(name: String) {
        local.toggleFollowArtist(name)
        push()
    }

    override suspend fun savePlaylist(id: String) {
        local.savePlaylist(id)
        push()
    }

    override suspend fun updateProfile(handle: String?, displayName: String?) {
        local.updateProfile(handle, displayName)
        push()
    }

    override suspend fun forgetAccount() {
        // Local only: the cloud copy belongs to the account that is leaving, and clearing it
        // here would delete their data from their own Drive.
        local.forgetAccount()
    }

    override suspend fun merge(other: LibrarySnapshot) {
        local.merge(other)
        push()
    }

    override suspend fun refresh() {
        val pulled = runCatching { remote.pull() }.getOrNull() ?: return
        local.merge(pulled)
        push()
    }

    private suspend fun push() {
        runCatching { remote.push(local.snapshot.value) }
    }
}
