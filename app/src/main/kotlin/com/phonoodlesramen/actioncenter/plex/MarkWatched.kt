package com.phonoodlesramen.actioncenter.plex

import com.phonoodlesramen.actioncenter.profiles.PlexViewers
import com.phonoodlesramen.actioncenter.safety.summary
import kotlin.coroutines.cancellation.CancellationException

/** How Up Next › Mark as watched went. */
enum class MarkOutcome {
    /** Plex took it. */
    MARKED,

    /** Plex isn't linked, or a kid has no Plex user: nobody to mark it for, and nothing sent. */
    NO_PLEX_USER,

    /** Plex no longer takes the token: link Plex again. */
    SIGNED_OUT,

    /** The server couldn't be reached, or said no. */
    FAILED,
}

/** Up Next › Mark as watched, as something tests can stand in for. */
fun interface WatchedMarker {
    /** Marks [ratingKey] watched in Plex for the profile on now. Never throws. */
    suspend fun mark(ratingKey: String): MarkOutcome

    companion object {
        /** Previews and tests that don't care: nobody to mark it for. */
        val None = WatchedMarker { MarkOutcome.NO_PLEX_USER }
    }
}

/**
 * Up Next › Mark as watched: Plex's own watched mark (`PUT /:/scrobble`, [PlexWatchApi])
 * for the profile on now's Plex user (K3), as the guide's watched count is. The title
 * leaves Continue Watching in every Plex app, and its show moves on to the next episode.
 * Settings › Plex › Count guide viewing in Plex doesn't apply: this is the viewer's own
 * choice, as a branch into Plezy is. Nothing logged carries a token.
 */
class MarkWatched(
    private val viewers: PlexViewers,
    private val api: PlexWatchApi,
    private val log: (String) -> Unit = {},
) : WatchedMarker {
    override suspend fun mark(ratingKey: String): MarkOutcome {
        val viewer = try {
            viewers.current()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("up next: who's watching: ${e.summary()}")
            null
        } ?: return MarkOutcome.NO_PLEX_USER
        return try {
            api.markWatched(viewer.access, ratingKey)
            log("up next: $ratingKey marked watched in Plex")
            MarkOutcome.MARKED
        } catch (e: CancellationException) {
            throw e
        } catch (e: PlexException.Unauthorized) {
            log("up next: mark watched: ${e.summary()}")
            MarkOutcome.SIGNED_OUT
        } catch (e: Exception) {
            log("up next: mark watched: ${e.summary()}")
            MarkOutcome.FAILED
        }
    }
}
