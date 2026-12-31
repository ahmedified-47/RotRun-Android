package com.ahmed.rotrun

import com.ahmed.rotrun.logic.FriendActionState
import com.ahmed.rotrun.logic.FriendCameoCache
import com.ahmed.rotrun.logic.FriendCameoPayload
import com.ahmed.rotrun.logic.FriendCameoPick
import com.ahmed.rotrun.logic.FriendCameoSurface
import com.ahmed.rotrun.logic.FriendCode
import com.ahmed.rotrun.logic.FriendCodeOutcome
import com.ahmed.rotrun.logic.FriendRequestPlan
import com.ahmed.rotrun.logic.FriendRequests
import com.ahmed.rotrun.logic.FriendshipPair
import com.ahmed.rotrun.logic.FriendshipRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun receiverDeclineLeavesNeitherSidePending() {
        val request = FriendshipRecord("req-1", sara, you, "pending")
        assertEquals(FriendActionState.Incoming, FriendCameoPick.actionState(you, sara, listOf(request)))
        assertEquals(FriendActionState.Pending, FriendCameoPick.actionState(sara, you, listOf(request)))
        assertEquals(request, FriendRequests.respondTarget(you, sara, listOf(request)))

        // Optimistic: the receiver's screen drops it the moment Decline is tapped.
        val hidden = FriendRequests.hide(listOf(request), setOf("REQ-1"))
        assertEquals(FriendActionState.Add, FriendCameoPick.actionState(you, sara, hidden))
        assertTrue(FriendCameoPick.incomingPending(you, hidden).isEmpty())

        // The DELETE returned the row, so it is gone for both people.
        val afterDelete = FriendRequests.removed(listOf(request), "req-1")
        assertEquals(FriendActionState.Add, FriendCameoPick.actionState(you, sara, afterDelete))
        assertEquals(FriendActionState.Add, FriendCameoPick.actionState(sara, you, afterDelete))
        assertTrue(FriendCameoPick.incomingPending(you, afterDelete).isEmpty())
        assertFalse(FriendCameoPick.showsPending(sara, you, afterDelete))
    }

    @Test
    fun senderWhoseRequestWasDeletedSeesAddAndCanSendAgain() {
        // The sender's fresh read no longer has the row the receiver deleted.
        assertEquals(FriendActionState.Add, FriendCameoPick.actionState(sara, you, emptyList()))
        assertEquals(FriendRequestPlan.Send, FriendRequests.planRequest(sara, you, emptyList()))
    }

    @Test
    fun declinedRowIsAddAndReRequestDeletesThenInserts() {
        val declined = FriendshipRecord("req-9", sara, you, "declined")
        assertEquals(FriendActionState.Add, FriendCameoPick.actionState(sara, you, listOf(declined)))
        assertEquals(FriendActionState.Add, FriendCameoPick.actionState(you, sara, listOf(declined)))
        assertTrue(FriendCameoPick.incomingPending(you, listOf(declined)).isEmpty())
        assertNull(FriendRequests.respondTarget(you, sara, listOf(declined)))
        assertEquals(FriendRequestPlan.ReplaceDeclined("req-9"), FriendRequests.planRequest(sara, you, listOf(declined)))
        assertEquals(FriendRequestPlan.ReplaceDeclined("req-9"), FriendRequests.planRequest(you, sara, listOf(declined)))
    }

    @Test
    fun addingSomeoneWhoAlreadyAskedYouAcceptsTheirRequest() {
        val theirs = FriendshipRecord("req-3", sara, you, "pending")
        assertEquals(FriendRequestPlan.AcceptIncoming("req-3"), FriendRequests.planRequest(you, sara, listOf(theirs)))
        assertEquals(FriendRequestPlan.AlreadySent, FriendRequests.planRequest(sara, you, listOf(theirs)))
        val friends = theirs.copy(status = "accepted")
        assertEquals(FriendRequestPlan.AlreadyFriends, FriendRequests.planRequest(you, sara, listOf(friends)))
        assertEquals(FriendRequestPlan.Self, FriendRequests.planRequest(you, you.uppercase(), emptyList()))
        assertEquals(FriendRequestPlan.Invalid, FriendRequests.planRequest(you, "G:123", emptyList()))

        assertEquals(FriendCodeOutcome.AcceptIncoming("req-3"), FriendRequests.codeOutcome(you, theirs))
        assertEquals(FriendCodeOutcome.Sent, FriendRequests.codeOutcome(sara, theirs))
        assertEquals(FriendCodeOutcome.AlreadyFriends, FriendRequests.codeOutcome(you, friends))
        assertEquals(FriendCodeOutcome.Sent, FriendRequests.codeOutcome(you, null))

        val accepted = FriendRequests.accepted(listOf(theirs), "REQ-3")
        assertEquals(FriendActionState.Friends, FriendCameoPick.actionState(you, sara, accepted))
    }

    @Test
    fun onlyAnIncomingPendingRowCanBeAnswered() {
        val mine = FriendshipRecord("req-4", you, sara, "pending")
        assertNull(FriendRequests.respondTarget(you, sara, listOf(mine)))
        assertEquals(mine, FriendRequests.respondTarget(sara, you, listOf(mine)))
        assertNull(FriendRequests.respondTarget(sara, you, listOf(mine.copy(status = "accepted"))))
        assertNull(FriendRequests.respondTarget(sara, mia, listOf(mine)))
    }

    @Test
    fun idsAndStatusCompareWithoutCase() {
        val shouty = FriendshipRecord("REQ-5", sara.uppercase(), you.uppercase(), " Pending ")
        assertEquals(FriendActionState.Incoming, FriendCameoPick.actionState(you, sara, listOf(shouty)))
        assertEquals(FriendActionState.Pending, FriendCameoPick.actionState(sara, you, listOf(shouty)))
        assertEquals(listOf(shouty), FriendCameoPick.incomingPending(you, listOf(shouty)))
        assertEquals(shouty, FriendRequests.respondTarget(you.uppercase(), sara, listOf(shouty)))
        assertEquals(shouty, FriendRequests.byId("req-5", listOf(shouty)))
        assertTrue(FriendRequests.removed(listOf(shouty), "req-5").isEmpty())
    }

    @Test
    fun replyErrorNoteSurvivesTheReloadAfterIt() {
        val failed = "Couldn't decline that request. Try again."
        assertEquals(failed, FriendRequests.noteAfterReload(failed, loaded = true))
        assertEquals(failed, FriendRequests.noteAfterReload(failed, loaded = false))
        assertNull(FriendRequests.noteAfterReload(null, loaded = true))
        assertEquals(FriendRequests.unavailableNote, FriendRequests.noteAfterReload(null, loaded = false))
        assertNull(FriendRequests.noteAfterReload(FriendRequests.unavailableNote, loaded = true))
    }

    @Test
    fun aWriteOnlyCountsWhenARowCameBack() {
        assertTrue(FriendRequests.wroteRow(200, 1))
        assertFalse(FriendRequests.wroteRow(204, null))
        assertFalse(FriendRequests.wroteRow(200, 0))
        assertFalse(FriendRequests.wroteRow(403, 1))
        assertFalse(FriendRequests.wroteRow(0, null))
    }
}
