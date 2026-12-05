package com.phonoodlesramen.actioncenter.home

import com.phonoodlesramen.actioncenter.plex.cache.PlexSnapshot

/** A title [profileId] marked watched here (Up Next › Mark as watched), at [atMillis]. */
data class WatchedMark(val profileId: String, val ratingKey: String, val atMillis: Long)

/**
 * Up Next drops a title marked watched at once, though the cache lists it until the next
 * sync. Each mark holds until a sync that started after it has finished, the kids' part
 * included: the cache is Plex's word from then on, so a title watched partway again later
 * comes back as it should.
 */
internal object WatchedMarks {
    /**
     * [snapshot] without the titles [profileId] marked that the cache can't yet know about.
     * [lastSyncMillis] is when the last good sync started; [syncing] is true while a sync,
     * or the work after it, runs.
     */
    fun hide(snapshot: PlexSnapshot?, marks: List<WatchedMark>, profileId: String, lastSyncMillis: Long?, syncing: Boolean): PlexSnapshot? {
        if (snapshot == null) return null
        val hidden = marks.filterTo(HashSet()) { mark -> mark.profileId == profileId && holds(mark, lastSyncMillis, syncing) }
            .mapTo(HashSet()) { it.ratingKey }
        if (hidden.isEmpty()) return snapshot
        return snapshot.copy(continueWatching = snapshot.continueWatching.filter { it.ratingKey !in hidden })
    }

    /** True while [mark] still says more than the cache: no sync that started after it has finished. */
    fun holds(mark: WatchedMark, lastSyncMillis: Long?, syncing: Boolean): Boolean =
        syncing || lastSyncMillis == null || lastSyncMillis < mark.atMillis

    /** [marks] without the ones a sync has settled. */
    fun prune(marks: List<WatchedMark>, lastSyncMillis: Long?, syncing: Boolean): List<WatchedMark> =
        marks.filter { holds(it, lastSyncMillis, syncing) }
}
