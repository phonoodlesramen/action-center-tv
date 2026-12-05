package com.phonoodlesramen.actioncenter.plex

import com.phonoodlesramen.actioncenter.profiles.PlexViewer
import com.phonoodlesramen.actioncenter.profiles.PlexViewers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Up Next › Mark as watched in Plex: for the profile's Plex user, and never a throw. */
class MarkWatchedTest {
    private val yours = ServerAccess("https://192.168.1.20:32400", "owner-token")
    private val kids = ServerAccess("https://192.168.1.20:32400", "kid-token")

    /** What reached Plex, by whose token. */
    private class FakeApi(private val fail: Exception? = null) : PlexWatchApi {
        val marked = mutableListOf<Pair<String, String>>()

        override suspend fun setPosition(access: ServerAccess, ratingKey: String, positionMs: Long) = error("not this one")

        override suspend fun markWatched(access: ServerAccess, ratingKey: String) {
            fail?.let { throw it }
            marked += access.token to ratingKey
        }
    }

    @Test
    fun `it marks the title watched with the profile on now's token`() = runTest {
        val api = FakeApi()
        val logged = mutableListOf<String>()

        assertEquals(MarkOutcome.MARKED, MarkWatched({ PlexViewer(kids, "kid-uuid") }, api, logged::add).mark("7303"))
        assertEquals(MarkOutcome.MARKED, MarkWatched({ PlexViewer(yours, null) }, api).mark("7304"))

        assertEquals(listOf("kid-token" to "7303", "owner-token" to "7304"), api.marked)
        assertTrue("no token in the log", logged.none { "token" in it })
    }

    @Test
    fun `with nobody to mark it for, nothing is sent`() = runTest {
        val api = FakeApi()

        assertEquals(MarkOutcome.NO_PLEX_USER, MarkWatched(PlexViewers.None, api).mark("7303"))
        assertEquals("who's watching failing is nobody", MarkOutcome.NO_PLEX_USER, MarkWatched({ error("no store") }, api).mark("7303"))

        assertTrue(api.marked.isEmpty())
    }

    @Test
    fun `a token Plex no longer takes asks for a new link, and anything else is a failure, never a throw`() = runTest {
        val viewer = PlexViewers { PlexViewer(yours, null) }

        assertEquals(MarkOutcome.SIGNED_OUT, MarkWatched(viewer, FakeApi(PlexException.Unauthorized())).mark("7303"))
        assertEquals(MarkOutcome.FAILED, MarkWatched(viewer, FakeApi(PlexException.Failed(500, "/:/scrobble answered 500"))).mark("7303"))
        assertEquals(MarkOutcome.FAILED, MarkWatched(viewer, FakeApi(PlexException.Unreachable(java.io.IOException("timeout")))).mark("7303"))
        assertEquals("a bad key", MarkOutcome.FAILED, MarkWatched(viewer, FakeApi(IllegalArgumentException("Bad Plex ratingKey"))).mark("x"))
    }
}
