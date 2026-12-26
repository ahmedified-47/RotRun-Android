package com.ahmed.rotrun.logic

import java.util.Locale

/**
 * Friend rules shared with iOS `FriendCameoPick`, `FriendshipPair`, and `FriendCode`
 * in commit 04683512. The shield and the intervention both call [FriendCameoPick.select].
 * Only ids passed in as accepted friends can be chosen.
 */
object FriendCode {
    const val length = 6
    const val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    /** Spaces and dashes are ignored. Anything else the wrong length or alphabet is refused. */
    fun normalize(raw: String): String? {
        val cleaned = raw.uppercase(Locale.US).filter { it.isLetter() || it.isDigit() }
        if (cleaned.length != length) return null
        if (cleaned.any { it !in alphabet }) return null
        return cleaned
    }
}

/** Unordered pair. The same two accounts are one friendship either way. A self pair is refused. */
data class FriendshipPair(val low: String, val high: String) {
    companion object {
        fun of(left: String, right: String): FriendshipPair? {
            val a = canonical(left) ?: return null
            val b = canonical(right) ?: return null
            if (a == b) return null
            return if (a < b) FriendshipPair(a, b) else FriendshipPair(b, a)
        }

        private fun canonical(raw: String): String? {
            val trimmed = raw.trim().lowercase(Locale.US)
            if (!UUID_PATTERN.matches(trimmed)) return null
            return trimmed
        }

        private val UUID_PATTERN =
            Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
    }
}

data class FriendshipRecord(
    val id: String,
    val requesterId: String,
    val addresseeId: String,
    val status: String,
)

data class FriendGraph(
    val yourUserId: String,
    val records: List<FriendshipRecord>,
    val inviteCode: String?,
    val friendXp: List<FriendXPRow>,
    val names: Map<String, String>,
)

data class FriendXPRow(
    val userId: String,
    val name: String,
    val xp: Int,
    val avatarUrl: String?,
)

enum class FriendActionState { Add, Pending, Incoming, Friends }

object FriendCameoPick {
    const val fallback = "No friends on the board yet. Your Daily XP still counts."

    data class Candidate(
        val userId: String,
        val name: String,
        val xp: Int,
        val avatarUrl: String? = null,
    )

    data class Choice(
        val userId: String,
        val name: String,
        val xp: Int,
        val yourXp: Int,
        val avatarUrl: String?,
        val line: String,
    )

    /**
     * Prefers someone strictly ahead on today's XP, and among those the highest XP.
     * If nobody is ahead, the accepted friend with the highest XP is used.
     * The signed-in user is never chosen.
     */
    fun select(friends: List<Candidate>, yourUserId: String, yourXp: Int): Choice? {
        val me = canonical(yourUserId)
        val yours = yourXp.coerceAtLeast(0)
        val accepted = friends.filter { candidate ->
            val id = canonical(candidate.userId)
            id.isNotEmpty() && id != me && candidate.xp >= 0
        }
        if (accepted.isEmpty()) return null
        val ahead = accepted.filter { it.xp > yours }
        val pool = if (ahead.isEmpty()) accepted else ahead
        val best = pool.maxWith(Comparator { lhs, rhs ->
            if (lhs.xp != rhs.xp) return@Comparator lhs.xp.compareTo(rhs.xp)
            val names = displayName(rhs.name).compareTo(displayName(lhs.name))
            if (names != 0) return@Comparator names
            canonical(rhs.userId).compareTo(canonical(lhs.userId))
        })
        val name = displayName(best.name)
        val xp = best.xp.coerceAtLeast(0)
        return Choice(
            userId = best.userId,
            name = name,
            xp = xp,
            yourXp = yours,
            avatarUrl = httpsAvatar(best.avatarUrl),
            line = "$name is at $xp XP, you're at $yours",
        )
    }

    /** First name and last initial. "Sara Jones" and "Sara J." both become "Sara J." */
    fun displayName(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.contains("@")) return "A friend"
        val parts = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val first = parts.firstOrNull()?.takeIf { it.isNotEmpty() } ?: return "A friend"
        val firstName = first.take(40)
        if (parts.size < 2) return firstName
        val last = parts[1].trim('.')
        val initial = last.firstOrNull() ?: return firstName
        return "$firstName ${initial.uppercaseChar()}."
    }

    fun otherId(record: FriendshipRecord, me: String): String =
        if (record.requesterId.equals(me, ignoreCase = true)) record.addresseeId else record.requesterId

    fun match(me: String, other: String, records: List<FriendshipRecord>): FriendshipRecord? {
        val wanted = FriendshipPair.of(me, other) ?: return null
        return records.firstOrNull { record ->
            FriendshipPair.of(record.requesterId, record.addresseeId) == wanted
        }
    }

    fun actionState(me: String, other: String, records: List<FriendshipRecord>): FriendActionState {
        val record = match(me, other, records) ?: return FriendActionState.Add
        return when (FriendRequests.status(record)) {
            "accepted" -> FriendActionState.Friends
            "pending" -> if (canonical(record.requesterId) == canonical(me)) FriendActionState.Pending else FriendActionState.Incoming
            else -> FriendActionState.Add
        }
    }

    /**
     * A declined or deleted request is not pending for either person.
     * Only a row whose status is exactly pending, sent by [me], is the waiting state.
     */
    fun showsPending(me: String, other: String, records: List<FriendshipRecord>): Boolean =
        actionState(me, other, records) == FriendActionState.Pending

    /** Incoming banner rows. Declined, accepted, and the requests you sent are left out. */
    fun incomingPending(me: String, records: List<FriendshipRecord>): List<FriendshipRecord> {
        val mine = canonical(me)
        if (mine.isEmpty()) return emptyList()
        return records.filter { record ->
            FriendRequests.status(record) == "pending" &&
                canonical(record.addresseeId) == mine &&
                canonical(record.requesterId) != mine
        }
    }

    /** Declined rows are not a request and not a friendship. The leaderboard does not show them. */
    fun withoutDeclined(records: List<FriendshipRecord>): List<FriendshipRecord> =
        records.filterNot { FriendRequests.status(it) == "declined" }

    /**
     * An accepted friend with no daily_xp row today is still a cameo.
     * Today's row supplies XP. A missing row is 0 XP and a known name, not a skip.
     */
    fun keepAccepted(
        me: String,
        acceptedIds: Collection<String>,
        today: List<Candidate>,
        names: Map<String, String> = emptyMap(),
        avatars: Map<String, String?> = emptyMap(),
    ): List<Candidate> {
        val mine = canonical(me)
        val byId = today.associateBy { canonical(it.userId) }
        return acceptedIds.mapNotNull { raw ->
            val id = canonical(raw)
            if (id.isEmpty() || id == mine) return@mapNotNull null
            byId[id] ?: Candidate(
                userId = raw,
                name = names[id]?.takeIf { it.isNotBlank() } ?: "Friend",
                xp = 0,
                avatarUrl = avatars[id],
            )
        }
    }

    fun httpsAvatar(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return null
        return trimmed
    }

    private fun canonical(raw: String): String = raw.trim().lowercase(Locale.US)
}

/** What pressing Add on someone does, decided from the freshest friendship rows available. */
sealed class FriendRequestPlan {
    data object Send : FriendRequestPlan()
    /** A declined row blocks the unique pair index. It is deleted, then a new pending row is inserted. */
    data class ReplaceDeclined(val id: String) : FriendRequestPlan()
    /** They already asked you. Adding them back accepts their request instead of failing on the pair index. */
    data class AcceptIncoming(val id: String) : FriendRequestPlan()
    data object AlreadySent : FriendRequestPlan()
    data object AlreadyFriends : FriendRequestPlan()
    data object Self : FriendRequestPlan()
    data object Invalid : FriendRequestPlan()
}

/** What `add_friend_by_code` meant, read from the row id it returned. */
sealed class FriendCodeOutcome {
    data object Sent : FriendCodeOutcome()
    data object AlreadyFriends : FriendCodeOutcome()
    /** The RPC returns the other person's pending row without accepting it. */
    data class AcceptIncoming(val id: String) : FriendCodeOutcome()
}

/**
 * Request and reply rules shared with iOS `FriendRequestRules`.
 * Decline deletes the row, so neither person has a pending row left and a later request can insert a new one.
 */
object FriendRequests {
    const val unavailableNote = "Friends aren't available yet."
    const val goneNote = "That request is no longer waiting."
    const val alreadyAnsweredNote = "That request was already answered."
    const val pollMillis = 20_000L

    fun status(record: FriendshipRecord): String = record.status.trim().lowercase(Locale.US)

    fun planRequest(me: String, other: String, records: List<FriendshipRecord>): FriendRequestPlan {
        if (FriendshipPair.of(me, other) == null) {
            return if (canonical(me).isNotEmpty() && canonical(me) == canonical(other)) FriendRequestPlan.Self else FriendRequestPlan.Invalid
        }
        val existing = FriendCameoPick.match(me, other, records) ?: return FriendRequestPlan.Send
        return when (status(existing)) {
            "accepted" -> FriendRequestPlan.AlreadyFriends
            "pending" ->
                if (canonical(existing.requesterId) == canonical(me)) FriendRequestPlan.AlreadySent
                else FriendRequestPlan.AcceptIncoming(existing.id)
            else -> FriendRequestPlan.ReplaceDeclined(existing.id)
        }
    }

    /** The row Accept or Decline acts on: a pending request sent to [me] by [other]. Anything else is not answerable. */
    fun respondTarget(me: String, other: String, records: List<FriendshipRecord>): FriendshipRecord? {
        val record = FriendCameoPick.match(me, other, records) ?: return null
        if (status(record) != "pending") return null
        if (canonical(record.addresseeId) != canonical(me)) return null
        return record
    }

    fun byId(id: String, records: List<FriendshipRecord>): FriendshipRecord? =
        records.firstOrNull { it.id.equals(id, ignoreCase = true) }

    /** Rows with a reply in flight stay hidden, so an older read cannot bring them back. */
    fun hide(records: List<FriendshipRecord>, ids: Set<String>): List<FriendshipRecord> {
        if (ids.isEmpty()) return records
        val hidden = ids.map { canonical(it) }.toSet()
        return records.filterNot { canonical(it.id) in hidden }
    }

    fun hide(graph: FriendGraph, ids: Set<String>): FriendGraph =
        if (ids.isEmpty()) graph else graph.copy(records = hide(graph.records, ids))

    fun removed(records: List<FriendshipRecord>, id: String): List<FriendshipRecord> =
        records.filterNot { it.id.equals(id, ignoreCase = true) }

    fun accepted(records: List<FriendshipRecord>, id: String): List<FriendshipRecord> =
        records.map { if (it.id.equals(id, ignoreCase = true)) it.copy(status = "accepted") else it }

    /** A reply's error note survives the reload that follows it. Only the load-failure note clears itself. */
    fun noteAfterReload(current: String?, loaded: Boolean): String? = when {
        loaded -> current?.takeUnless { it == unavailableNote }
        current.isNullOrBlank() -> unavailableNote
        else -> current
    }

    fun codeOutcome(me: String, record: FriendshipRecord?): FriendCodeOutcome {
        if (record == null) return FriendCodeOutcome.Sent
        return when (status(record)) {
            "accepted" -> FriendCodeOutcome.AlreadyFriends
            "pending" ->
                if (canonical(record.addresseeId) == canonical(me) && canonical(record.requesterId) != canonical(me)) {
                    FriendCodeOutcome.AcceptIncoming(record.id)
                } else {
                    FriendCodeOutcome.Sent
                }
            else -> FriendCodeOutcome.Sent
        }
    }

    /**
     * PostgREST answers 204, or 200 with `[]`, when RLS or the filter matched no row.
     * A write only counts when `return=representation` sent the changed row back.
     */
    fun wroteRow(code: Int, rows: Int?): Boolean = code in 200..299 && (rows ?: 0) > 0

    private fun canonical(raw: String): String = raw.trim().lowercase(Locale.US)
}

data class FriendCameoPayload(
    val writtenAtMillis: Long,
    val yourUserId: String,
    val yourXp: Int,
    val friends: List<FriendCameoPick.Candidate>,
)

sealed class FriendCameoSurface {
    data class Friend(val choice: FriendCameoPick.Choice) : FriendCameoSurface()
    data class Fallback(val text: String) : FriendCameoSurface()
    data object Hidden : FriendCameoSurface()
}

object FriendCameoCache {
    const val ttlMillis = 15 * 60 * 1000L

    /** `enabled == false` keeps the older shield copy. A missing, stale, or empty cache is the fallback. */
    fun resolve(payload: FriendCameoPayload?, enabled: Boolean, nowMillis: Long): FriendCameoSurface {
        if (!enabled) return FriendCameoSurface.Hidden
        if (payload == null) return FriendCameoSurface.Fallback(FriendCameoPick.fallback)
        val age = nowMillis - payload.writtenAtMillis
        if (age < -60_000L || age > ttlMillis) return FriendCameoSurface.Fallback(FriendCameoPick.fallback)
        val choice = FriendCameoPick.select(payload.friends, payload.yourUserId, payload.yourXp)
            ?: return FriendCameoSurface.Fallback(FriendCameoPick.fallback)
        return FriendCameoSurface.Friend(choice)
    }

    /**
     * Intervention cameo. A cached friend still shows after the 15 minute shield TTL,
     * so a slow network does not drop the cameo. No friends, or no cache, uses the fallback.
     */
    fun resolveForLaunch(payload: FriendCameoPayload?, enabled: Boolean): FriendCameoSurface {
        if (!enabled) return FriendCameoSurface.Hidden
        if (payload == null) return FriendCameoSurface.Fallback(FriendCameoPick.fallback)
        val choice = FriendCameoPick.select(payload.friends, payload.yourUserId, payload.yourXp)
            ?: return FriendCameoSurface.Fallback(FriendCameoPick.fallback)
        return FriendCameoSurface.Friend(choice)
    }
}
