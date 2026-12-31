package com.ahmed.rotrun.data

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.ahmed.rotrun.BuildConfig
import com.ahmed.rotrun.logic.AccountEntitlements
import com.ahmed.rotrun.logic.BlockBackup
import com.ahmed.rotrun.logic.FreeTier
import com.ahmed.rotrun.logic.FriendCameoPick
import com.ahmed.rotrun.logic.FriendCameoPayload
import com.ahmed.rotrun.logic.FriendCode
import com.ahmed.rotrun.logic.FriendCodeOutcome
import com.ahmed.rotrun.logic.FriendGraph
import com.ahmed.rotrun.logic.FriendRequestPlan
import com.ahmed.rotrun.logic.FriendRequests
import com.ahmed.rotrun.logic.FriendXPRow
import com.ahmed.rotrun.logic.FriendshipRecord
import com.ahmed.rotrun.logic.BrainHealthLevel
import com.ahmed.rotrun.logic.PaywallGate
import com.ahmed.rotrun.logic.Scoring
import com.ahmed.rotrun.logic.ScreenTimeSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class Backend(private val app: Context, private val repo: RotRunRepository) {
    private val http = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build()
    private val jsonType = "application/json".toMediaType()
    private val session = openSession(app)
    private var voice: VoiceCall? = null
    private val _voiceActive = MutableStateFlow(false)
    val voiceActive: StateFlow<Boolean> = _voiceActive.asStateFlow()
    private val _voiceStatus = MutableStateFlow("Listening")
    val voiceStatus: StateFlow<String> = _voiceStatus.asStateFlow()
    val signedIn: Boolean get() = accessToken().isNotBlank()
    val userId: String? get() = session.getString("user_id", null)

    fun restore() {
        val token = accessToken()
        if (token.isBlank()) return
        if (expiresAt() < System.currentTimeMillis() + 60_000) {
            refresh()
        }
    }

    fun signIn(activity: Activity, onDone: (String?) -> Unit) {
        val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        if (clientId.isBlank()) {
            onDone("Sign-in isn’t set up yet")
            return
        }
        val nonce = randomNonce()
        val hashed = sha256(nonce)
        GoogleSignIn.start(activity, clientId, hashed) { result ->
            // Credential Manager returns on the main thread. The token exchange is a network call.
            CoroutineScope(Dispatchers.IO).launch {
                val error = result.fold(
                    onSuccess = { idToken -> exchange(idToken, nonce) },
                    onFailure = { signInNote(it.message) },
                )
                if (error.isNullOrBlank()) repo.refreshAccountEntitlements()
                if (activity.isDestroyed) return@launch
                withContext(Dispatchers.Main) { onDone(error) }
            }
        }
    }

    private fun signInNote(message: String?): String {
        val text = message.orEmpty()
        val developer = listOf("GOOGLE_WEB_CLIENT_ID", "local.properties", "SUPABASE_PUBLISHABLE_KEY", "does not create")
        if (developer.any { text.contains(it, ignoreCase = true) }) return "Sign-in isn’t set up yet"
        if (text.isBlank()) return "Google sign-in didn’t finish."
        return text
    }

    fun signOut() {
        stopVoice()
        session.edit().clear().apply()
        app.getSharedPreferences("rotrun", Context.MODE_PRIVATE).edit().remove("chat.turns").apply()
        repo.onSignedOut()
    }

    fun deleteAccount(): String? {
        val token = accessToken()
        if (token.isBlank()) return "Sign in first."
        val response = call(
            "POST",
            "/functions/v1/delete-account",
            JSONObject().toString(),
            token,
        )
        if (response.code !in 200..299) return response.error ?: "Couldn’t delete the account (${response.code})"
        signOut()
        return null
    }

    fun grantConsent(): String? {
        val id = userId ?: return "Sign in first."
        session.edit().putBoolean("ai_consent", true).putString("ai_consent_user", id).apply()
        val body = JSONObject()
            .put("agent_enabled", true)
            .put("ai_consent_at", ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
        val response = call("PATCH", "/rest/v1/profiles?user_id=eq.$id", body.toString(), accessToken())
        return if (response.code in 200..299) null else response.error
    }

    fun needsConsent(): Boolean {
        val id = userId ?: return true
        return !(session.getBoolean("ai_consent", false) && session.getString("ai_consent_user", "") == id)
    }

    fun sendChat(message: String, surface: String): String {
        val text = message.trim()
        if (text.isEmpty()) return ""
        if (!signedIn) return "Sign in with Google to talk to your brain. Your conversations help it learn about you and give better advice."
        if (needsConsent()) return "Rot needs your OK before chatting."
        val state = repo.state.value
        if (!canSend(state)) {
            repo.requestPaywall()
            return FreeTier.limitMessage
        }
        localReply(text, state)?.let { local ->
            remember("user", text)
            remember("assistant", local)
            return local
        }
        val turns = loadTurns()
        val recent = JSONArray()
        val start = maxOf(0, turns.length() - 12)
        for (index in start until turns.length()) recent.put(turns.get(index))
        val body = JSONObject()
            .put("type", "chat")
            .put("surface", surface)
            .put("message", text)
            .put("recent_turns", recent)
            .put("session_turn_count", turns.length())
            .put("end_session", false)
            .put("client_context", context(state))
        val response = call("POST", "/functions/v1/agent-qa", body.toString(), accessToken())
        if (response.code == 401) {
            refresh()
            return "Your session expired. Please sign in again."
        }
        val payload = response.json
        val code = payload?.optString("error_code").orEmpty()
        val resets = payload?.optString("budget_resets_at").orEmpty()
        if (code == "consent_required") return "Rot needs your OK before chatting."
        if (code == "daily_limit" || code == "hourly_limit") return FreeTier.serverChatDone
        if (code == "monthly_limit" || code == "budget_exhausted" || code == "user_budget_exhausted") {
            return if (resets.isNotBlank()) "You’ve used your chats with Rot for this period. Back on ${dayLabel(resets)}." else FreeTier.serverChatDone
        }
        if (response.code !in 200..299) return payload?.optString("error").takeUnless { it.isNullOrBlank() } ?: FreeTier.tryAgain
        val answer = payload?.optString("text").orEmpty()
        if (answer.isBlank()) return payload?.optString("error").takeUnless { it.isNullOrBlank() } ?: FreeTier.tryAgain
        remember("user", text)
        remember("assistant", answer)
        if (PaywallGate.shows && !state.premiumActive()) {
            repo.update { current ->
                val day = Scoring.dayKey()
                val count = if (current.chatDay == day) current.chatCount else 0
                current.copy(chatDay = day, chatCount = count + 1)
            }
        }
        return answer
    }

    fun startVoice(instructions: String): String? {
        val state = repo.state.value
        if (PaywallGate.shows && !state.premiumActive()) {
            repo.requestPaywall()
            return FreeTier.voiceMessage
        }
        if (!signedIn) return "Sign in with Google to talk to your brain."
        if (needsConsent()) return "Rot needs your OK before a voice call."
        if (voiceBlocked()) return session.getString("voice_limit_message", "Voice limit reached, resets tomorrow")
        val response = call("POST", "/functions/v1/agent-qa", JSONObject().put("type", "voice_secret").toString(), accessToken())
        val payload = response.json
        val code = payload?.optString("error_code").orEmpty()
        if (code == "voice_daily_limit" || code == "voice_monthly_limit" || code == "budget_exhausted" || response.code == 429) {
            val message = if (code == "voice_monthly_limit") {
                "Voice limit reached, resets on ${dayLabel(payload?.optString("budget_resets_at").orEmpty())}"
            } else {
                "Voice limit reached, resets tomorrow"
            }
            session.edit().putString("voice_limit_message", message).putLong("voice_limit_until", nextReset(payload)).apply()
            return message
        }
        val token = payload?.optString("token").orEmpty()
        if (response.code !in 200..299 || token.isBlank()) return payload?.optString("error").takeUnless { it.isNullOrBlank() } ?: "Rot couldn’t start voice just now."
        stopVoice()
        val call = VoiceCall(
            onStatus = { status -> _voiceStatus.value = voiceLabel(status) },
            onEnded = { reason ->
                voice = null
                _voiceActive.value = false
                if (reason != null) repo.toast(reason)
            },
        )
        voice = call
        _voiceStatus.value = "...sorting it out"
        _voiceActive.value = true
        val max = payload?.optDouble("voice_token_seconds")?.takeIf { !it.isNaN() && it > 0 }
            ?: payload?.optDouble("max_session_seconds")?.takeIf { !it.isNaN() && it > 0 }
        call.start(
            token = token,
            model = payload?.optString("model").takeUnless { it.isNullOrBlank() } ?: "grok-voice-latest",
            voice = payload?.optString("voice").takeUnless { it.isNullOrBlank() } ?: "eve",
            instructions = instructions,
            maxSeconds = max,
        )
        return null
    }

    fun stopVoice() {
        voice?.stop()
        voice = null
        _voiceActive.value = false
    }

    private fun voiceLabel(status: String): String = when {
        status.equals("Rot is talking", ignoreCase = true) -> "Talking"
        status.equals("Listening", ignoreCase = true) -> "Listening"
        else -> status
    }

    fun noteFromRot(text: String) {
        if (text.isBlank()) return
        remember("assistant", text)
    }

    /** Rot's own first line. Not a user message, and not sent to the server. */
    fun seedGreetingIfNeeded() {
        if (turns().isNotEmpty()) return
        noteFromRot("Hey, how are you? How can I help you?")
    }

    /** Lets a layout capture open the signed-in chat without a Google account. */
    internal fun prepareChatPreview() {
        session.edit()
            .putString("access", "preview")
            .putLong("expires", System.currentTimeMillis() + 86_400_000L)
            .putString("user_id", "preview-user")
            .putBoolean("ai_consent", true)
            .putString("ai_consent_user", "preview-user")
            .apply()
    }

    /** Lets a layout capture open the active Rot call without starting the mic. */
    internal fun prepareVoicePreview(status: String = "Talking") {
        prepareChatPreview()
        _voiceStatus.value = status
        _voiceActive.value = true
    }

    fun noteFromUser(text: String) {
        if (text.isBlank()) return
        remember("user", text)
    }

    fun forgetAll(): String? {
        if (!signedIn) return "Sign in first."
        val response = call("POST", "/functions/v1/agent-qa", JSONObject().put("type", "forget_all").toString(), accessToken())
        return if (response.code in 200..299) null else response.error ?: "Couldn’t forget memories."
    }

    fun syncXp(xp: Int, name: String) {
        val id = userId ?: return
        val usage = repo.usage.value
        val minutes = if (usage.authorized) (usage.todaySeconds / 60L).toInt() else null
        val level = BrainHealthLevel.fromLabel(repo.state.value.brainHealth)
        val body = Scoring.dailyXpUpsert(
            userId = id,
            day = Scoring.dayKey(),
            xp = xp,
            displayName = savedDisplayName().ifBlank { name }.ifBlank { "You" },
            minutes = minutes,
            level = level,
        )
        call("POST", "/rest/v1/daily_xp?on_conflict=user_id,day", body.toString(), accessToken(), "resolution=merge-duplicates,return=minimal")
        savedAvatarUrl()?.let { avatar ->
            call(
                "PATCH",
                "/rest/v1/daily_xp?user_id=eq.$id&day=eq.${Scoring.dayKey()}",
                JSONObject().put("avatar_url", avatar).toString(),
                accessToken(),
                "return=minimal",
            )
        }
    }

    fun syncAccount(state: SavedState, allowPull: Boolean) {
        if (!signedIn) return
        ensureProfile()
        if (allowPull && !hasBlockedApps(state)) {
            val remote = pullAndroidBlocks()
            if (remote != null && (remote.first.any { it.apps.isNotEmpty() } || remote.second.any { it.apps.isNotEmpty() })) {
                repo.applyRemoteBlocks(remote.first, remote.second)
                syncStreak(repo.state.value)
                return
            }
        }
        pushBlockers(state)
        syncStreak(state)
    }

    fun pushBlockers(state: SavedState) {
        if (!signedIn) return
        val id = userId ?: return
        ensureProfile()
        val lists = JSONArray()
        state.appLists.forEachIndexed { index, list ->
            lists.put(
                BlockBackup.listJson(
                    BlockBackup.ListRow(
                        id = list.id,
                        name = list.name,
                        apps = list.apps.map { BlockBackup.AppRef(it.packageName, it.label) },
                        builtin = list.id == "list.brainmelt",
                        sort = index,
                    ),
                ).put("user_id", id),
            )
        }
        if (lists.length() > 0) {
            call(
                "POST",
                "/rest/v1/blocker_lists?on_conflict=user_id,client_id",
                lists.toString(),
                accessToken(),
                "resolution=merge-duplicates,return=minimal",
            )
        }
        val rules = JSONArray()
        state.blockers.forEach { blocker ->
            rules.put(
                BlockBackup.ruleJson(
                    BlockBackup.RuleRow(
                        id = blocker.id,
                        name = blocker.name,
                        mode = blocker.mode,
                        appListId = blocker.appListId,
                        startHour = blocker.startHour,
                        endHour = blocker.endHour,
                        limitMinutes = blocker.limitMinutes,
                        days = blocker.days,
                        apps = blocker.apps.map { BlockBackup.AppRef(it.packageName, it.label) },
                        modeApps = blocker.modeApps.mapValues { (_, apps) ->
                            apps.map { BlockBackup.AppRef(it.packageName, it.label) }
                        },
                    ),
                ).put("user_id", id),
            )
        }
        if (rules.length() > 0) {
            call(
                "POST",
                "/rest/v1/blocker_rules?on_conflict=user_id,client_id",
                rules.toString(),
                accessToken(),
                "resolution=merge-duplicates,return=minimal",
            )
        }
        retireMissing("blocker_lists", state.appLists.map { BlockBackup.clientId(it.id) }, "selection_data")
        retireMissing("blocker_rules", state.blockers.map { BlockBackup.clientId(it.id) }, "config")
    }

    fun syncStreak(state: SavedState) {
        val id = userId ?: return
        val existing = call("GET", "/rest/v1/user_streaks?select=longest_streak,extra&user_id=eq.$id", null, accessToken())
        val row = existing.array?.optJSONObject(0)
        val extra = row?.optJSONObject("extra") ?: JSONObject()
        val focusSeconds = state.focusMinutesByDay.values.sum() * 60
        extra.put("focus_time_seconds", focusSeconds)
        val longest = maxOf(state.longestStreak, state.streak, row?.optInt("longest_streak") ?: 0)
        val body = JSONObject()
            .put("user_id", id)
            .put("current_streak", state.streak)
            .put("longest_streak", longest)
            .put("last_active_day", state.lastOpenDay.ifBlank { Scoring.dayKey() })
            .put("extra", extra)
        call(
            "POST",
            "/rest/v1/user_streaks?on_conflict=user_id",
            body.toString(),
            accessToken(),
            "resolution=merge-duplicates,return=minimal",
        )
    }

    fun syncScreenTime(snapshot: UsageSnapshot) {
        val id = userId ?: return
        if (!snapshot.authorized || snapshot.todaySeconds < 60L) return
        val reading = ScreenTimeSync.reading(
            ScreenTimeSync.UsageView(
                authorized = true,
                todaySeconds = snapshot.todaySeconds,
                pickups = snapshot.pickups,
                avgSeconds = snapshot.avgSeconds,
                ahead = snapshot.aheadOfPace,
                offenders = snapshot.offenders.map { it.label to it.seconds },
                hourlyToday = snapshot.hourlyToday,
                hourlyAvg = snapshot.hourlyAvg,
                week = snapshot.week.map { it.day to it.seconds },
            ),
        ) ?: return
        val offenders = JSONArray()
        reading.offenders.forEach { row ->
            offenders.put(JSONObject().put("name", row.name).put("minutes", row.minutes))
        }
        val hourly = JSONArray()
        reading.hourly.forEach { row ->
            hourly.put(
                JSONObject()
                    .put("hour", row.hour)
                    .put("today_minutes", row.todayMinutes)
                    .put("average_minutes", row.averageMinutes),
            )
        }
        val categories = JSONArray()
        snapshot.offenders.filter { it.seconds >= 60 }.forEach { app ->
            val category = categoryOf(app.packageName) ?: return@forEach
            val name = app.label.trim().take(80)
            if (name.isBlank() || name.lowercase() in setOf("unknown", "app", "website")) return@forEach
            categories.put(JSONObject().put("name", name).put("category", category))
        }
        val body = JSONObject()
            .put("user_id", id)
            .put("today_minutes", reading.todayMinutes)
            .put("pickups", reading.pickups)
            .put("captured_at", ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
            .put("ahead_of_usual_pace", reading.ahead)
        reading.topApp?.let { body.put("top_app", it) }
        reading.topAppMinutes?.let { body.put("top_app_minutes", it) }
        reading.paceAverageMinutes?.let { body.put("pace_average_minutes", it) }
        if (offenders.length() > 0) body.put("top_offenders", offenders)
        if (hourly.length() > 0) body.put("hourly_trend", hourly)
        if (categories.length() > 0) body.put("top_offender_categories", categories)
        call(
            "POST",
            "/rest/v1/screen_time_readings?on_conflict=user_id",
            body.toString(),
            accessToken(),
            "resolution=merge-duplicates,return=minimal",
        )
        if (reading.days.isNotEmpty()) {
            val days = JSONArray()
            reading.days.forEach { day ->
                days.put(JSONObject().put("user_id", id).put("day", day.day).put("minutes", day.minutes))
            }
            call(
                "POST",
                "/rest/v1/screen_time_days?on_conflict=user_id,day",
                days.toString(),
                accessToken(),
                "resolution=merge-duplicates,return=minimal",
            )
        }
    }

    fun leaderboard(): List<Pair<String, Int>> = leaderboardRows().map { it.name to it.xp }

    fun leaderboardRows(): List<BoardPerson> {
        if (!signedIn) return emptyList()
        val day = Scoring.dayKey()
        val response = call("GET", "/rest/v1/daily_xp?day=eq.$day&select=user_id,display_name,xp,avatar_url&order=xp.desc&limit=50", null, accessToken())
        val array = response.array ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                add(
                    BoardPerson(
                        userId = row.optString("user_id"),
                        name = row.optString("display_name", "Someone"),
                        xp = row.optInt("xp"),
                        avatarUrl = FriendCameoPick.httpsAvatar(row.optString("avatar_url")),
                    ),
                )
            }
        }
    }

    data class BoardPerson(val userId: String, val name: String, val xp: Int, val avatarUrl: String? = null)

    fun savedDisplayName(): String = session.getString("display_name", "").orEmpty()

    fun savedAvatarUrl(): String? = session.getString("avatar_url", null)?.takeIf { it.startsWith("https://") }

    fun saveProfile(givenName: String, familyName: String, jpeg: ByteArray?): String? {
        val name = com.ahmed.rotrun.logic.ProfilePhoto.composedName(givenName, familyName)
            ?: return "Enter your first and last name."
        val id = userId ?: return "Sign in with Google first."
        val token = accessToken()
        if (token.isBlank()) return "Sign in with Google first."
        var avatar = savedAvatarUrl()
        if (jpeg != null) {
            if (jpeg.size > com.ahmed.rotrun.logic.ProfilePhoto.maxJPEGBytes) return "That photo is still over 2 MB."
            if (!uploadAvatar(jpeg, id, token)) return "The photo didn't upload. Try again, or skip the photo."
            avatar = com.ahmed.rotrun.logic.ProfilePhoto.publicAvatarURL(BuildConfig.SUPABASE_URL, id)
        }
        val metadata = JSONObject().put("full_name", name)
        if (!avatar.isNullOrBlank()) metadata.put("avatar_url", avatar)
        call("PUT", "/auth/v1/user", JSONObject().put("data", metadata).toString(), token)
        val nameWrite = call(
            "PATCH",
            "/rest/v1/daily_xp?user_id=eq.$id",
            JSONObject().put("display_name", name).toString(),
            token,
            "return=minimal",
        )
        if (nameWrite.code !in 200..299) return "The name didn't save to the leaderboard."
        call(
            "PATCH",
            "/rest/v1/profiles?user_id=eq.$id",
            JSONObject().put("display_name", name).toString(),
            token,
            "return=minimal",
        )
        if (!avatar.isNullOrBlank()) {
            call(
                "PATCH",
                "/rest/v1/daily_xp?user_id=eq.$id",
                JSONObject().put("avatar_url", avatar).toString(),
                token,
                "return=minimal",
            )
        }
        session.edit()
            .putString("display_name", name)
            .putString("given_name", givenName.trim())
            .putString("family_name", familyName.trim())
            .putString("avatar_url", avatar)
            .apply()
        return null
    }

    fun savedGivenName(): String = session.getString("given_name", "").orEmpty()

    fun savedFamilyName(): String = session.getString("family_name", "").orEmpty()

    fun rememberRemoteProfile() {
        val id = userId ?: return
        val token = accessToken()
        if (token.isBlank()) return
        val response = call(
            "GET",
            "/rest/v1/daily_xp?user_id=eq.$id&select=display_name,avatar_url&order=day.desc&limit=8",
            null,
            token,
        )
        val array = response.array ?: return
        for (index in 0 until array.length()) {
            val row = array.optJSONObject(index) ?: continue
            val name = com.ahmed.rotrun.logic.ProfilePhoto.boardName(row.optString("display_name"))
            val avatar = FriendCameoPick.httpsAvatar(row.optString("avatar_url"))
            if (name != null || avatar != null) {
                val edit = session.edit()
                if (name != null && savedDisplayName().isBlank()) edit.putString("display_name", name)
                if (avatar != null && savedAvatarUrl() == null) edit.putString("avatar_url", avatar)
                edit.apply()
                return
            }
        }
    }

    private fun uploadAvatar(jpeg: ByteArray, userID: String, token: String): Boolean {
        val key = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        if (key.isBlank()) return false
        val body = jpeg.toRequestBody("image/jpeg".toMediaType())
        val request = Request.Builder()
            .url(BuildConfig.SUPABASE_URL + "/storage/v1/object/avatars/$userID.jpg")
            .header("apikey", key)
            .header("Authorization", "Bearer $token")
            .header("x-upsert", "true")
            .post(body)
            .build()
        return runCatching {
            http.newCall(request).execute().use { it.code in 200..299 }
        }.getOrDefault(false)
    }

    /** Signed-in user's friendships, invite code, and accepted friends' today XP. Null when the read fails. */
    fun loadFriendGraph(): FriendGraph? {
        val token = freshToken() ?: return null
        val me = userId ?: return null
        val records = FriendCameoPick.withoutDeclined(fetchFriendships(token, me) ?: return null)
        val code = fetchFriendCode(token)
        val counterparts = records.map { FriendCameoPick.otherId(it, me) }
        val xpRows = fetchFriendXp(token, counterparts + me)
        val names = xpRows.associate { it.userId.lowercase() to FriendCameoPick.displayName(it.displayName) }
        val accepted = records.mapNotNull { record ->
            if (FriendRequests.status(record) != "accepted") return@mapNotNull null
            val other = FriendCameoPick.otherId(record, me).lowercase()
            other.takeIf { it != me.lowercase() }
        }.toSet()
        val today = xpRows.mapNotNull { row ->
            val id = row.userId.lowercase()
            if (id !in accepted || id == me.lowercase()) return@mapNotNull null
            FriendCameoPick.Candidate(
                row.userId,
                FriendCameoPick.displayName(row.displayName),
                row.xp.coerceAtLeast(0),
                FriendCameoPick.httpsAvatar(row.avatarUrl),
            )
        }
        val known = fetchKnownFriendNames(token, accepted.filter { id -> today.none { it.userId.equals(id, ignoreCase = true) } })
        val kept = FriendCameoPick.keepAccepted(me, accepted, today, known.names, known.avatars)
        val friendXp = kept.map { row ->
            FriendXPRow(row.userId, FriendCameoPick.displayName(row.name), row.xp.coerceAtLeast(0), FriendCameoPick.httpsAvatar(row.avatarUrl))
        }.sortedWith(compareByDescending<FriendXPRow> { it.xp }.thenBy { it.name })
        return FriendGraph(me, records, code, friendXp, names + known.names)
    }

    fun rememberFriendCameo(graph: FriendGraph, yourXp: Int) {
        val payload = FriendCameoPayload(
            writtenAtMillis = System.currentTimeMillis(),
            yourUserId = graph.yourUserId,
            yourXp = yourXp.coerceAtLeast(0),
            friends = graph.friendXp.map { FriendCameoPick.Candidate(it.userId, it.name, it.xp, it.avatarUrl) },
        )
        FriendCameoDisk.save(app, payload)
        val portraits = linkedMapOf<String, ByteArray>()
        graph.friendXp.take(12).forEach { row ->
            val url = row.avatarUrl ?: return@forEach
            val bytes = downloadPortrait(url) ?: return@forEach
            portraits[row.userId] = bytes
        }
        FriendCameoDisk.replacePortraits(app, portraits)
    }

    /**
     * Decides from a fresh read, falling back to [records] only when the read fails.
     * A stale list could otherwise say "pending" for a row the other person already deleted.
     */
    fun requestFriend(userId: String, records: List<FriendshipRecord>): String? {
        val me = userIdOrSignIn() ?: return "Sign in to add friends."
        val token = freshToken() ?: return "Sign in to add friends."
        val current = fetchFriendships(token, me) ?: records
        return when (val plan = FriendRequests.planRequest(me, userId, current)) {
            FriendRequestPlan.Self -> "You can't add yourself."
            FriendRequestPlan.Invalid -> "You can't add that player."
            FriendRequestPlan.AlreadyFriends -> "You're already friends."
            FriendRequestPlan.AlreadySent -> "Request already sent. Waiting for them to answer."
            is FriendRequestPlan.AcceptIncoming ->
                if (patchFriendship(plan.id) == null) "They had already asked you. You're friends now."
                else "They already asked you. Couldn't accept their request."
            is FriendRequestPlan.ReplaceDeclined ->
                if (deleteFriendshipRow(token, plan.id) == null) "Couldn't send that request."
                else insertPending(me, userId)
            FriendRequestPlan.Send -> insertPending(me, userId)
        }
    }

    /** `add_friend_by_code` returns an existing pending or accepted row's id without saying so, so the row is read back. */
    fun addFriendByCode(raw: String): String? {
        val code = FriendCode.normalize(raw) ?: return "That code doesn't look right."
        val token = freshToken() ?: return "Sign in to add friends."
        val me = userId ?: return "Sign in to add friends."
        val response = call("POST", "/rest/v1/rpc/add_friend_by_code", JSONObject().put("p_code", code).toString(), token)
        if (response.code !in 200..299) return friendCodeError(response.raw)
        val id = jsonText(response.raw) ?: return null
        return when (val outcome = FriendRequests.codeOutcome(me, fetchFriendship(token, id))) {
            FriendCodeOutcome.Sent -> null
            FriendCodeOutcome.AlreadyFriends -> "You're already friends."
            is FriendCodeOutcome.AcceptIncoming ->
                if (patchFriendship(outcome.id) == null) "They had already asked you. You're friends now."
                else "They already asked you. Tap Accept below."
        }
    }

    /**
     * Accept updates the pending row. Decline deletes it.
     * Either person may delete. A 204 with no row is a miss, not a success:
     * PostgREST reports 204 when the filter matches nothing the caller can change.
     */
    fun setFriendStatus(id: String, status: String): String? {
        return when (status) {
            "accepted" -> patchFriendship(id)
            "declined" -> removeFriendship(id)
            else -> "That reply isn't valid."
        }
    }

    private fun patchFriendship(id: String): String? {
        val token = freshToken() ?: return "Sign in to answer friend requests."
        val response = call(
            "PATCH",
            "/rest/v1/friendships?id=eq.${encode(id)}",
            JSONObject().put("status", "accepted").toString(),
            token,
            "return=representation",
        )
        return when {
            FriendRequests.wroteRow(response.code, response.array?.length()) -> null
            response.code in 200..299 -> FriendRequests.alreadyAnsweredNote
            else -> "Couldn't accept that request. Try again."
        }
    }

    private fun removeFriendship(id: String): String? {
        val token = freshToken() ?: return "Sign in to answer friend requests."
        return when (deleteFriendshipRow(token, id)) {
            null -> markDeclined(token, id)
            0 -> FriendRequests.alreadyAnsweredNote
            else -> null
        }
    }

    /** DELETE is preferred. If the row cannot be removed, mark it declined so neither side stays Pending. */
    private fun markDeclined(token: String, id: String): String? {
        val response = call(
            "PATCH",
            "/rest/v1/friendships?id=eq.${encode(id)}",
            JSONObject().put("status", "declined").toString(),
            token,
            "return=representation",
        )
        return when {
            FriendRequests.wroteRow(response.code, response.array?.length()) -> null
            response.code in 200..299 -> FriendRequests.alreadyAnsweredNote
            else -> "Couldn't decline that request. Try again."
        }
    }

    /** Rows deleted, or null when the request failed. */
    private fun deleteFriendshipRow(token: String, id: String): Int? {
        val response = call(
            "DELETE",
            "/rest/v1/friendships?id=eq.${encode(id)}",
            null,
            token,
            "return=representation",
        )
        if (response.code !in 200..299) return null
        return response.array?.length() ?: 0
    }

    private fun fetchFriendships(token: String, userId: String): List<FriendshipRecord>? {
        val filter = encode("(requester_id.eq.$userId,addressee_id.eq.$userId)")
        val response = call(
            "GET",
            "/rest/v1/friendships?select=id,requester_id,addressee_id,status&or=$filter",
            null,
            token,
        )
        if (response.code !in 200..299 || response.array == null) return null
        return parseFriendships(response.array)
    }

    private fun fetchFriendship(token: String, id: String): FriendshipRecord? {
        val response = call(
            "GET",
            "/rest/v1/friendships?select=id,requester_id,addressee_id,status&id=eq.${encode(id)}",
            null,
            token,
        )
        if (response.code !in 200..299 || response.array == null) return null
        return parseFriendships(response.array).firstOrNull()
    }

    private fun parseFriendships(array: JSONArray): List<FriendshipRecord> = buildList {
        for (index in 0 until array.length()) {
            val row = array.optJSONObject(index) ?: continue
            val id = row.optString("id")
            if (id.isBlank()) continue
            add(
                FriendshipRecord(
                    id = id,
                    requesterId = row.optString("requester_id"),
                    addresseeId = row.optString("addressee_id"),
                    status = row.optString("status"),
                ),
            )
        }
    }

    private fun fetchFriendCode(token: String): String? {
        val response = call("POST", "/rest/v1/rpc/my_friend_code", "{}", token)
        if (response.code !in 200..299) return null
        return jsonText(response.raw)
    }

    private data class KnownNames(val names: Map<String, String>, val avatars: Map<String, String?>)

    private fun fetchKnownFriendNames(token: String, ids: List<String>): KnownNames {
        if (ids.isEmpty()) return KnownNames(emptyMap(), emptyMap())
        val fromHistory = fetchFriendXpAnyDay(token, ids)
        val names = fromHistory.associate { it.userId.lowercase() to it.displayName }.toMutableMap()
        val avatars = fromHistory.associate { it.userId.lowercase() to FriendCameoPick.httpsAvatar(it.avatarUrl) }.toMutableMap()
        val still = ids.filter { it.lowercase() !in names || names[it.lowercase()].isNullOrBlank() }
        if (still.isEmpty()) return KnownNames(names, avatars)
        val list = encode("in.(${still.joinToString(",") { it.lowercase() }})")
        val response = call("GET", "/rest/v1/profiles?select=user_id,display_name&user_id=$list", null, token)
        if (response.code in 200..299 && response.array != null) {
            for (index in 0 until response.array.length()) {
                val row = response.array.optJSONObject(index) ?: continue
                val id = row.optString("user_id").lowercase()
                val name = row.optString("display_name")
                if (id.isNotBlank() && name.isNotBlank()) names[id] = name
            }
        }
        return KnownNames(names, avatars)
    }

    private fun fetchFriendXpAnyDay(token: String, userIds: List<String>): List<StoredFriendXp> {
        val ids = userIds.map { it.lowercase() }.distinct().filter { it.isNotBlank() }.take(40)
        if (ids.isEmpty()) return emptyList()
        val list = encode("in.(${ids.joinToString(",")})")
        val response = call(
            "GET",
            "/rest/v1/daily_xp?select=user_id,display_name,avatar_url,day&user_id=$list&order=day.desc&limit=80",
            null,
            token,
        )
        if (response.code !in 200..299 || response.array == null) return emptyList()
        val seen = mutableSetOf<String>()
        return buildList {
            for (index in 0 until response.array.length()) {
                val row = response.array.optJSONObject(index) ?: continue
                val id = row.optString("user_id")
                if (id.isBlank() || !seen.add(id.lowercase())) continue
                add(StoredFriendXp(id, row.optString("display_name"), 0, row.optString("avatar_url")))
            }
        }
    }

    private fun fetchFriendXp(token: String, userIds: List<String>): List<StoredFriendXp> {
        val ids = userIds.map { it.lowercase() }.distinct().filter { it.isNotBlank() }.take(40)
        if (ids.isEmpty()) return emptyList()
        val day = Scoring.dayKey()
        val list = encode("in.(${ids.joinToString(",")})")
        val response = call(
            "GET",
            "/rest/v1/daily_xp?select=user_id,display_name,xp,avatar_url&day=eq.$day&user_id=$list",
            null,
            token,
        )
        if (response.code !in 200..299 || response.array == null) return emptyList()
        return buildList {
            for (index in 0 until response.array.length()) {
                val row = response.array.optJSONObject(index) ?: continue
                val id = row.optString("user_id")
                if (id.isBlank()) continue
                add(StoredFriendXp(id, row.optString("display_name"), row.optInt("xp"), row.optString("avatar_url")))
            }
        }
    }

    private fun insertPending(requester: String, addressee: String): String? {
        val token = freshToken() ?: return "Couldn't send that request."
        val body = JSONObject()
            .put("requester_id", requester)
            .put("addressee_id", addressee)
            .put("status", "pending")
        val response = call("POST", "/rest/v1/friendships", body.toString(), token, "return=minimal")
        return when {
            response.code in 200..299 -> null
            response.code == 409 -> "There's already a request between you two."
            else -> "Couldn't send that request."
        }
    }

    private fun friendCodeError(text: String): String = when {
        "no self-friend" in text -> "You can't add yourself."
        "not found" in text -> "No one has that code."
        "invalid" in text -> "That code doesn't look right."
        "not authenticated" in text -> "Sign in to add friends."
        else -> "Couldn't add that friend."
    }

    private fun downloadPortrait(url: String): ByteArray? {
        if (!url.startsWith("https://", ignoreCase = true)) return null
        val bytes = runCatching {
            http.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.bytes()
            }
        }.getOrNull() ?: return null
        return FriendCameoDisk.thumbnail(bytes)
    }

    private fun freshToken(): String? {
        if (!signedIn) return null
        if (expiresAt() < System.currentTimeMillis() + 60_000) refresh()
        if (!signedIn) return null
        return accessToken()
    }

    private fun userIdOrSignIn(): String? = if (freshToken() == null) null else userId

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun jsonText(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.startsWith("\"")) {
            return runCatching { JSONArray("[$trimmed]").getString(0) }.getOrNull()?.takeIf { it.isNotBlank() }
        }
        return trimmed.takeIf { it.isNotBlank() && !it.startsWith("{") && !it.startsWith("[") }
    }

    private data class StoredFriendXp(val userId: String, val displayName: String, val xp: Int, val avatarUrl: String)

    private fun exchange(idToken: String, nonce: String): String? {
        if (BuildConfig.SUPABASE_PUBLISHABLE_KEY.isBlank()) return "Sign-in isn’t set up yet"
        val body = JSONObject().put("provider", "google").put("id_token", idToken).put("nonce", nonce)
        val response = call("POST", "/auth/v1/token?grant_type=id_token", body.toString(), null)
        val payload = response.json ?: return response.error ?: "Sign-in failed (${response.code})"
        if (response.code !in 200..299) return payload.optString("msg").ifBlank { payload.optString("error_description", "Sign-in failed") }
        val user = payload.optJSONObject("user")
        session.edit()
            .putString("access", payload.optString("access_token"))
            .putString("refresh", payload.optString("refresh_token"))
            .putLong("expires", System.currentTimeMillis() + payload.optLong("expires_in") * 1000)
            .putString("user_id", user?.optString("id"))
            .putString("email", user?.optString("email"))
            .apply()
        val profile = JSONObject().put("user_id", user?.optString("id")).put("timezone", ZoneId.systemDefault().id)
        call(
            "POST",
            "/rest/v1/profiles?on_conflict=user_id",
            profile.toString(),
            accessToken(),
            "resolution=merge-duplicates,return=minimal",
        )
        return null
    }

    private fun refresh() {
        val refresh = session.getString("refresh", null) ?: return
        val body = JSONObject().put("refresh_token", refresh)
        val response = call("POST", "/auth/v1/token?grant_type=refresh_token", body.toString(), null)
        val payload = response.json
        if (response.code !in 200..299 || payload == null) {
            signOut()
            return
        }
        val user = payload.optJSONObject("user")
        session.edit()
            .putString("access", payload.optString("access_token"))
            .putString("refresh", payload.optString("refresh_token", refresh))
            .putLong("expires", System.currentTimeMillis() + payload.optLong("expires_in") * 1000)
            .putString("user_id", user?.optString("id") ?: userId)
            .apply()
    }

    private fun ensureProfile() {
        val id = userId ?: return
        val body = JSONObject().put("user_id", id).put("timezone", ZoneId.systemDefault().id)
        call(
            "POST",
            "/rest/v1/profiles?on_conflict=user_id",
            body.toString(),
            accessToken(),
            "resolution=merge-duplicates,return=minimal",
        )
    }

    private fun pullAndroidBlocks(): Pair<List<AppList>, List<Blocker>>? {
        val listFilter = URLEncoder.encode("android:*", "UTF-8")
        val listsResponse = call(
            "GET",
            "/rest/v1/blocker_lists?select=client_id,name,is_builtin,selection_data,sort_order&client_id=like.$listFilter&deleted_at=is.null",
            null,
            accessToken(),
        )
        val rulesResponse = call(
            "GET",
            "/rest/v1/blocker_rules?select=client_id,list_client_id,name,schedule,config&client_id=like.$listFilter&deleted_at=is.null",
            null,
            accessToken(),
        )
        val lists = listsResponse.array ?: return null
        val rules = rulesResponse.array ?: return null
        val parsedLists = buildList {
            for (index in 0 until lists.length()) {
                val row = BlockBackup.parseList(lists.optJSONObject(index) ?: continue) ?: continue
                add(AppList(row.id, row.name, row.apps.map { TrackedApp(it.packageName, it.label) }))
            }
        }
        val parsedRules = buildList {
            for (index in 0 until rules.length()) {
                val row = BlockBackup.parseRule(rules.optJSONObject(index) ?: continue) ?: continue
                add(
                    Blocker(
                        id = row.id,
                        name = row.name,
                        mode = row.mode,
                        appListId = row.appListId,
                        startHour = row.startHour,
                        endHour = row.endHour,
                        limitMinutes = row.limitMinutes,
                        days = row.days,
                        apps = row.apps.map { TrackedApp(it.packageName, it.label) },
                        modeApps = row.modeApps.mapValues { (_, apps) -> apps.map { TrackedApp(it.packageName, it.label) } },
                    ),
                )
            }
        }
        return parsedLists to parsedRules
    }

    private fun retireMissing(table: String, keep: List<String>, payloadColumn: String) {
        val filter = URLEncoder.encode("android:*", "UTF-8")
        val response = call(
            "GET",
            "/rest/v1/$table?select=client_id,$payloadColumn&client_id=like.$filter&deleted_at=is.null",
            null,
            accessToken(),
        )
        val rows = response.array ?: return
        val keepSet = keep.toSet()
        val now = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: continue
            val clientId = row.optString("client_id")
            if (!clientId.startsWith(BlockBackup.PREFIX) || clientId in keepSet) continue
            val payload = if (payloadColumn == "config") row.optJSONObject("config")?.toString() else row.optString(payloadColumn)
            if (!payload.isNullOrBlank() && !BlockBackup.isAndroidOwned(payload)) continue
            val encoded = URLEncoder.encode(clientId, "UTF-8")
            call(
                "PATCH",
                "/rest/v1/$table?client_id=eq.$encoded",
                JSONObject().put("deleted_at", now).toString(),
                accessToken(),
                "return=minimal",
            )
        }
    }

    private fun hasBlockedApps(state: SavedState): Boolean =
        state.blockers.any { it.apps.isNotEmpty() } || state.appLists.any { it.apps.isNotEmpty() }

    private fun categoryOf(packageName: String): String? {
        val info = runCatching { app.packageManager.getApplicationInfo(packageName, 0) }.getOrNull() ?: return null
        if (android.os.Build.VERSION.SDK_INT < 26) return null
        return when (info.category) {
            android.content.pm.ApplicationInfo.CATEGORY_GAME -> "Game"
            android.content.pm.ApplicationInfo.CATEGORY_AUDIO -> "Audio"
            android.content.pm.ApplicationInfo.CATEGORY_VIDEO -> "Video"
            android.content.pm.ApplicationInfo.CATEGORY_IMAGE -> "Image"
            android.content.pm.ApplicationInfo.CATEGORY_SOCIAL -> "Social"
            android.content.pm.ApplicationInfo.CATEGORY_NEWS -> "News"
            android.content.pm.ApplicationInfo.CATEGORY_MAPS -> "Maps"
            android.content.pm.ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
            else -> null
        }
    }

    private fun dayLabel(raw: String): String {
        if (raw.isBlank()) return "later"
        val parsed = runCatching { java.time.OffsetDateTime.parse(raw) }.getOrNull()
            ?: runCatching { java.time.Instant.parse(raw).atZone(ZoneId.systemDefault()).toOffsetDateTime() }.getOrNull()
        return parsed?.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)) ?: raw
    }

    private fun canSend(state: SavedState): Boolean {
        if (!PaywallGate.shows || state.premiumActive()) return true
        val used = if (state.chatDay == Scoring.dayKey()) state.chatCount else 0
        return used < FreeTier.dailyMessageCap
    }

    private fun voiceBlocked(): Boolean = session.getLong("voice_limit_until", 0L) > System.currentTimeMillis()

    private fun nextReset(payload: JSONObject?): Long {
        val raw = payload?.optString("budget_resets_at").orEmpty()
        val parsed = runCatching { java.time.Instant.parse(raw).toEpochMilli() }.getOrNull()
        return parsed ?: (System.currentTimeMillis() + 24L * 60 * 60 * 1000)
    }

    private fun context(state: SavedState): JSONObject {
        val usage = repo.usage.value
        val level = com.ahmed.rotrun.logic.BrainHealthLevel.fromLabel(state.brainHealth)
        val health = Scoring.shownHealth(usage.authorized, usage.drainSeconds, state.focusMinutesToday(), level)
        val objectJson = JSONObject()
            .put("local_time", ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
            .put("timezone", ZoneId.systemDefault().id)
            .put("unlock_minutes_left", ((state.unlockUntil - System.currentTimeMillis()) / 60_000).toInt().coerceAtLeast(0))
            .put("streak_days", state.streak)
            .put("screen_time_goal_min", state.goalHours * 60)
            .put("is_premium", state.premiumActive())
            .put("app_version", BuildConfig.VERSION_NAME)
            .put("caught_doomscrolling", false)
            .put("leaderboard", "unknown")
        if (usage.authorized) {
            val xp = Scoring.dailyXp((usage.todaySeconds / 60).toInt(), state.goalHours * 60, state.askBrainCount, state.ransomDebit, state.recoveryXp)
            objectJson.put("xp", xp)
            if (health != null) objectJson.put("brain_health", health)
            objectJson.put("screen_time_today_min", usage.todaySeconds / 60)
        }
        if (usage.authorized && usage.pickups > 0) objectJson.put("pickups_today", usage.pickups)
        if (state.focusMinutesToday() > 0) objectJson.put("focus_time_today_min", state.focusMinutesToday())
        val offenders = usage.offenders.filter { it.seconds >= 60 }
        if (offenders.isNotEmpty()) {
            objectJson.put("top_offenders", offenders.joinToString { "${it.label} ${Scoring.formatDuration(it.seconds)}" })
        }
        return objectJson
    }

    private fun localReply(message: String, state: SavedState): String? {
        val usage = repo.usage.value
        val lower = message.lowercase()
        val asksScreen = "screen time" in lower || "screen-time" in lower
        val asksPickups = "pickup" in lower
        val asksOffenders = "offender" in lower || "which app" in lower
        if (!asksScreen && !asksPickups && !asksOffenders) return null
        if (!usage.authorized) return "Usage access is off. Connect it from Home or Settings."
        if (asksPickups && !asksScreen && !asksOffenders) {
            return "Pickups today: ${usage.pickups}."
        }
        if (asksOffenders && !asksScreen) {
            val rows = usage.offenders.filter { it.seconds >= 60 }
            return if (rows.isEmpty()) "No apps over a minute yet." else rows.joinToString { "${it.label} ${Scoring.formatDuration(it.seconds)}" }
        }
        return "Screen time today is ${Scoring.formatDuration(usage.todaySeconds)}."
    }

    private fun remember(role: String, content: String) {
        val turns = loadTurns()
        turns.put(JSONObject().put("role", role).put("content", content))
        while (turns.length() > 40) turns.remove(0)
        app.getSharedPreferences("rotrun", Context.MODE_PRIVATE).edit().putString("chat.turns", turns.toString()).apply()
    }

    private fun loadTurns(): JSONArray {
        val raw = app.getSharedPreferences("rotrun", Context.MODE_PRIVATE).getString("chat.turns", null) ?: return JSONArray()
        return runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
    }

    fun turns(): List<Pair<String, String>> {
        val turns = loadTurns()
        return buildList {
            for (index in 0 until turns.length()) {
                val row = turns.optJSONObject(index) ?: continue
                add(row.optString("role") to row.optString("content"))
            }
        }
    }

    fun fetchEntitlements(): List<AccountEntitlements.Row>? {
        val id = userId ?: return null
        val token = accessToken()
        if (token.isBlank()) return null
        val response = call(
            "GET",
            "/rest/v1/entitlements?select=product_id,expires_at,platform&user_id=eq.$id",
            null,
            token,
        )
        if (response.code !in 200..299) return null
        val rows = response.array ?: return emptyList()
        return buildList {
            for (index in 0 until rows.length()) {
                val row = rows.optJSONObject(index) ?: continue
                val productId = row.optString("product_id")
                if (productId.isBlank()) continue
                add(
                    AccountEntitlements.Row(
                        productId = productId,
                        expiresAtMillis = AccountEntitlements.parseExpiresAt(row.optString("expires_at").takeIf { row.has("expires_at") && !row.isNull("expires_at") }),
                        platform = row.optString("platform").ifBlank { null },
                    ),
                )
            }
        }
    }

    fun syncPlayPurchases(purchases: List<AccountEntitlements.PlayPurchase>): Boolean {
        if (accessToken().isBlank() || purchases.isEmpty()) return false
        val body = JSONArray()
        purchases.take(8).forEach { purchase ->
            body.put(
                JSONObject()
                    .put("product_id", purchase.productId)
                    .put("purchase_token", purchase.purchaseToken)
                    .put("kind", purchase.kind),
            )
        }
        val response = call(
            "POST",
            "/functions/v1/sync-play-entitlements",
            JSONObject().put("purchases", body).toString(),
            accessToken(),
        )
        return response.code in 200..299
    }

    private fun accessToken(): String = session.getString("access", "").orEmpty()
    private fun expiresAt(): Long = session.getLong("expires", 0L)

    private fun call(method: String, path: String, body: String?, bearer: String?, prefer: String? = null): HttpResult {
        val key = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        if (key.isBlank()) return HttpResult(0, null, null, "Add SUPABASE_PUBLISHABLE_KEY to local.properties.")
        val builder = Request.Builder().url(BuildConfig.SUPABASE_URL + path).header("apikey", key)
        if (!bearer.isNullOrBlank()) builder.header("Authorization", "Bearer $bearer")
        if (prefer != null) builder.header("Prefer", prefer)
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete()
            else -> builder.method(method, (body ?: "{}").toRequestBody(jsonType))
        }
        return runCatching {
            http.newCall(builder.build()).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val obj = runCatching { JSONObject(text) }.getOrNull()
                val array = runCatching { JSONArray(text) }.getOrNull()
                HttpResult(response.code, obj, array, obj?.optString("error")?.ifBlank { obj.optString("msg") }, text)
            }
        }.getOrElse { HttpResult(0, null, null, it.message, "") }
    }

    private data class HttpResult(val code: Int, val json: JSONObject?, val array: JSONArray?, val error: String?, val raw: String = "")

    companion object {
        private fun openSession(context: Context): SharedPreferences {
            val master = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            return EncryptedSharedPreferences.create(
                context,
                "rotrun.session",
                master,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        }

        private fun randomNonce(): String {
            val alphabet = "0123456789ABCDEFGHIJKLMNOPQRSTUVXYZabcdefghijklmnopqrstuvwxyz-._"
            val bytes = ByteArray(32)
            SecureRandom().nextBytes(bytes)
            return buildString(32) { bytes.forEach { append(alphabet[(it.toInt() and 0xff) % alphabet.length]) } }
        }

        private fun sha256(raw: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
