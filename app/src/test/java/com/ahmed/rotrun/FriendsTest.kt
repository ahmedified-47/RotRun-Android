package com.ahmed.rotrun

import com.ahmed.rotrun.logic.FriendActionState
import com.ahmed.rotrun.logic.FriendCameoCache
import com.ahmed.rotrun.logic.FriendCameoPayload
import com.ahmed.rotrun.logic.FriendCameoPick
import com.ahmed.rotrun.logic.FriendCameoSurface
import com.ahmed.rotrun.logic.FriendCode
import com.ahmed.rotrun.logic.FriendshipPair
import com.ahmed.rotrun.logic.FriendshipRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendsTest {
    private val you = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"
    private val sara = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"
    private val mia = "cccccccc-cccc-cccc-cccc-cccccccccccc"
    private val ben = "dddddddd-dddd-dddd-dddd-dddddddddddd"

    @Test
    fun pairAndCodeMatchIos() {
        assertEquals(FriendshipPair.of(you, sara), FriendshipPair.of(sara, you))
        assertNull(FriendshipPair.of(you, you))
        assertNull(FriendshipPair.of("not-a-uuid", sara))
        assertEquals("H3KM9P", FriendCode.normalize(" h3km-9p "))
        assertNull(FriendCode.normalize("h3km9"))
        assertNull(FriendCode.normalize("H3KM9P1"))
        assertNull(FriendCode.normalize("H3KM0P"))
    }

    @Test
    fun cameoPicksTheFriendAheadAndFallsBack() {
        val saraRow = FriendCameoPick.Candidate(sara, "Sara Jones", 900, "https://example.com/sara.jpg")
        val miaRow = FriendCameoPick.Candidate(mia, "Mia Chen", 400, null)
        val benRow = FriendCameoPick.Candidate(ben, "Ben Lee", 100, "http://example.com/ben.jpg")
        val ahead = FriendCameoPick.select(listOf(benRow, miaRow, saraRow), you, 300)
        assertEquals(sara, ahead?.userId)
        assertEquals("Sara J.", ahead?.name)
        assertEquals("Sara J. is at 900 XP, you're at 300", ahead?.line)
        assertEquals("https://example.com/sara.jpg", ahead?.avatarUrl)

        val justAhead = FriendCameoPick.select(listOf(benRow, miaRow), you, 300)
        assertEquals(mia, justAhead?.userId)
        assertEquals("Mia C.", justAhead?.name)

        val behind = FriendCameoPick.select(listOf(benRow), you, 300)
        assertEquals(ben, behind?.userId)
        assertNull(behind?.avatarUrl)

        assertNull(FriendCameoPick.select(listOf(FriendCameoPick.Candidate(you, "You", 900, null)), you, 300))
        assertNull(FriendCameoPick.select(emptyList(), you, 300))
        assertEquals("Sara J.", FriendCameoPick.displayName("Sara J."))

        val now = 1_700_000_000_000L
        val fresh = FriendCameoPayload(now, you, 300, listOf(saraRow, miaRow))
        val shown = FriendCameoCache.resolve(fresh, enabled = true, nowMillis = now)
        assertTrue(shown is FriendCameoSurface.Friend)
        assertEquals(ahead, (shown as FriendCameoSurface.Friend).choice)

        val stale = fresh.copy(writtenAtMillis = now - (FriendCameoCache.ttlMillis + 1))
        assertEquals(
            FriendCameoSurface.Fallback(FriendCameoPick.fallback),
            FriendCameoCache.resolve(stale, enabled = true, nowMillis = now),
        )
        assertEquals(
            FriendCameoSurface.Fallback(FriendCameoPick.fallback),
            FriendCameoCache.resolve(null, enabled = true, nowMillis = now),
        )
        assertEquals(
            FriendCameoSurface.Fallback(FriendCameoPick.fallback),
            FriendCameoCache.resolve(fresh.copy(friends = emptyList()), enabled = true, nowMillis = now),
        )
        assertEquals(FriendCameoSurface.Hidden, FriendCameoCache.resolve(fresh, enabled = false, nowMillis = now))
        assertEquals("No friends on the board yet. Your Daily XP still counts.", FriendCameoPick.fallback)
    }

    @Test
    fun acceptedFriendWithNoDailyXpIsStillACameo() {
        val rot = "5fd086a0-88fb-4386-9368-72d89569d959"
        val kept = FriendCameoPick.keepAccepted(
            me = you,
            acceptedIds = listOf(rot),
            today = emptyList(),
            names = mapOf(rot to "Rot R."),
        )
        assertEquals(1, kept.size)
        assertEquals(rot, kept.first().userId)
        assertEquals(0, kept.first().xp)
        val choice = FriendCameoPick.select(kept, you, 40)
        assertEquals("Rot R.", choice?.name)
        assertEquals(0, choice?.xp)
        val withToday = FriendCameoPick.keepAccepted(
            me = you,
            acceptedIds = listOf(rot, sara),
            today = listOf(FriendCameoPick.Candidate(sara, "Sara Jones", 12, null)),
            names = mapOf(rot to "Rot R."),
        )
        assertEquals(setOf(rot, sara), withToday.map { it.userId.lowercase() }.toSet())
        assertEquals(0, withToday.first { it.userId == rot }.xp)
        assertEquals(12, withToday.first { it.userId == sara }.xp)
    }

    @Test
    fun declinedRequestIsNotPendingForEitherPerson() {
        val row = FriendshipRecord("req-1", you, sara, "declined")
        assertEquals(FriendActionState.Add, FriendCameoPick.actionState(you, sara, listOf(row)))
        assertEquals(FriendActionState.Add, FriendCameoPick.actionState(sara, you, listOf(row)))
        org.junit.Assert.assertFalse(FriendCameoPick.showsPending(you, sara, listOf(row)))
        org.junit.Assert.assertFalse(FriendCameoPick.showsPending(sara, you, listOf(row)))

        val pending = FriendshipRecord("req-2", you, sara, "pending")
        assertEquals(FriendActionState.Pending, FriendCameoPick.actionState(you, sara, listOf(pending)))
        assertEquals(FriendActionState.Incoming, FriendCameoPick.actionState(sara, you, listOf(pending)))
        assertTrue(FriendCameoPick.showsPending(you, sara, listOf(pending)))
        org.junit.Assert.assertFalse(FriendCameoPick.showsPending(sara, you, listOf(pending)))
        assertEquals(listOf(pending), FriendCameoPick.incomingPending(sara, listOf(pending, row)))
        assertTrue(FriendCameoPick.incomingPending(you, listOf(pending, row)).isEmpty())

        assertEquals(FriendActionState.Add, FriendCameoPick.actionState(you, sara, emptyList()))
        org.junit.Assert.assertFalse(FriendCameoPick.showsPending(you, sara, emptyList()))
        assertEquals(listOf(pending), FriendCameoPick.withoutDeclined(listOf(pending, row)))
        assertTrue(FriendCameoPick.withoutDeclined(listOf(row)).isEmpty())
    }
}
