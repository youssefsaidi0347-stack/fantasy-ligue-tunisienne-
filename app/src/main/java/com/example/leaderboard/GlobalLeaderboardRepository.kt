package com.example.leaderboard

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Keep
@IgnoreExtraProperties
data class GlobalLeaderboardEntry(
    val userId: String = "",
    val displayName: String = "Entraîneur",
    val photoUrl: String? = null,
    val matchweekNumber: Int = 1,
    val points: Int = 0,
    val validatedByAdmin: Boolean = false,
)

data class RankedLeaderboardEntry(
    val rank: Int,
    val entry: GlobalLeaderboardEntry,
)

data class LeaderboardPageResult(
    val entries: List<GlobalLeaderboardEntry>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean,
)

data class MyRankingResult(
    val entry: GlobalLeaderboardEntry?,
    val rank: Int?,
    val isOutsideTop500: Boolean,
    val errorMessage: String? = null,
)

/**
 * Pure, JVM-unit-testable helpers for the Global Leaderboard rules and invariants.
 */
object GlobalLeaderboardRules {
    const val MIN_MATCHWEEK = 1
    const val FANTASY_START_MATCHWEEK = 13
    const val MAX_MATCHWEEK = 30
    const val TOP_LIMIT = 500
    const val PAGE_SIZE = 100
    const val MAX_POINTS = 5000
    const val FALLBACK_DISPLAY_NAME = "Entraîneur"

    private val HTTPS_URL_REGEX = Regex("^https://[^\\s]+$")

    fun isValidMatchweek(matchweek: Int): Boolean =
        matchweek in MIN_MATCHWEEK..MAX_MATCHWEEK

    fun matchweekId(matchweek: Int): String {
        require(isValidMatchweek(matchweek)) {
            "Matchweek must be between $MIN_MATCHWEEK and $MAX_MATCHWEEK (got $matchweek)"
        }
        return "mw_$matchweek"
    }

    /**
     * Resolves the exact Google display name without ever falling back to email.
     */
    fun resolveGoogleDisplayName(rawDisplayName: String?): String {
        val cleaned = rawDisplayName
            ?.trim()
            ?.take(100)
            .orEmpty()
        return if (cleaned.isNotEmpty() && !cleaned.contains("@")) {
            cleaned
        } else if (cleaned.isNotEmpty()) {
            cleaned.substringBefore("@").trim().ifEmpty { FALLBACK_DISPLAY_NAME }
        } else {
            FALLBACK_DISPLAY_NAME
        }
    }

    fun sanitizeHttpsPhotoUrl(url: String?): String? {
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.length > 500) return null
        return if (HTTPS_URL_REGEX.matches(trimmed)) trimmed else null
    }

    fun rankEntries(entries: List<GlobalLeaderboardEntry>): List<RankedLeaderboardEntry> =
        entries
            .sortedWith(
                compareByDescending<GlobalLeaderboardEntry> { it.points }
                    .thenBy { it.userId }
            )
            .take(TOP_LIMIT)
            .mapIndexed { index, entry ->
                RankedLeaderboardEntry(rank = index + 1, entry = entry)
            }

    fun computePersonalRank(higherScoreCount: Long): Int {
        val safe = higherScoreCount.coerceAtLeast(0L) + 1L
        return safe.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
}

class GlobalLeaderboardRepository(
    private val firestore: FirebaseFirestore,
) {
    companion object {
        private const val TAG = "GlobalLeaderboard"

        fun create(context: Context): GlobalLeaderboardRepository {
            val databaseId = context.getString(R.string.firestore_database_id)
            return GlobalLeaderboardRepository(FirebaseFirestore.getInstance(databaseId))
        }
    }

    private fun publicProfileDoc(uid: String) =
        firestore.collection("public_profiles").document(uid)

    private fun matchweekDoc(matchweek: Int) =
        firestore.collection("leaderboards").document(GlobalLeaderboardRules.matchweekId(matchweek))

    private fun entriesCol(matchweek: Int) =
        matchweekDoc(matchweek).collection("entries")

    /**
     * Syncs the user's public profile using exact Google displayName (NO email stored).
     */
    suspend fun syncPublicProfile(user: FirebaseUser): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uid = user.uid
            val displayName = GlobalLeaderboardRules.resolveGoogleDisplayName(user.displayName)
            val photoUrl = GlobalLeaderboardRules.sanitizeHttpsPhotoUrl(user.photoUrl?.toString())
            val ref = publicProfileDoc(uid)
            val snap = ref.get().await()

            if (snap.exists()) {
                val updates = buildMap<String, Any> {
                    put("displayName", displayName)
                    if (photoUrl != null) put("photoUrl", photoUrl)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.update(updates).await()
            } else {
                val data = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", displayName)
                    if (photoUrl != null) put("photoUrl", photoUrl)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(data).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sync public profile", e)
            Result.failure(e)
        }
    }

    /**
     * Registers the authenticated user for the given matchweek with points = 0 and validatedByAdmin = false
     * if no entry exists yet. If an entry already exists, refreshes ONLY displayName/photoUrl/updatedAt
     * (never touching official points or validation flags).
     */
    suspend fun ensureLeaderboardRegistration(
        user: FirebaseUser,
        matchweek: Int,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!GlobalLeaderboardRules.isValidMatchweek(matchweek)) {
            return@withContext Result.failure(IllegalArgumentException("Journée invalide"))
        }
        try {
            val uid = user.uid
            val displayName = GlobalLeaderboardRules.resolveGoogleDisplayName(user.displayName)
            val photoUrl = GlobalLeaderboardRules.sanitizeHttpsPhotoUrl(user.photoUrl?.toString())
            val ref = entriesCol(matchweek).document(uid)
            val snap = ref.get().await()

            if (snap.exists()) {
                val currentName = (snap.getString("displayName") ?: "").trim()
                val currentPhoto = snap.getString("photoUrl")
                if (currentName != displayName || (photoUrl != null && currentPhoto != photoUrl)) {
                    val updates = buildMap<String, Any> {
                        put("displayName", displayName)
                        if (photoUrl != null) put("photoUrl", photoUrl)
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    ref.update(updates).await()
                }
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", displayName)
                    if (photoUrl != null) put("photoUrl", photoUrl)
                    put("matchweekNumber", matchweek)
                    put("points", 0)
                    put("validatedByAdmin", false)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register leaderboard entry for mw_$matchweek", e)
            Result.failure(e)
        }
    }

    /**
     * Real-time listener on the top slice of a matchweek leaderboard (auto-refreshes without sign-out).
     */
    fun observeTopEntries(
        matchweek: Int,
        limitCount: Int = GlobalLeaderboardRules.PAGE_SIZE,
    ): Flow<Result<LeaderboardPageResult>> = callbackFlow {
        val safeLimit = limitCount.coerceIn(1, GlobalLeaderboardRules.TOP_LIMIT).toLong()
        val query = entriesCol(matchweek)
            .orderBy("points", Query.Direction.DESCENDING)
            .limit(safeLimit)

        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Leaderboard listener error for mw_$matchweek", error)
                trySend(Result.failure(error))
                return@addSnapshotListener
            }
            val docs = snapshot?.documents.orEmpty()
            val entries = docs.mapNotNull { parseEntry(it, matchweek) }
            val hasMore = docs.size >= safeLimit.toInt() && docs.size < GlobalLeaderboardRules.TOP_LIMIT
            trySend(
                Result.success(
                    LeaderboardPageResult(
                        entries = entries,
                        lastSnapshot = docs.lastOrNull(),
                        hasMore = hasMore,
                    )
                )
            )
        }

        awaitClose { registration.remove() }
    }

    fun observeMatchweekValidated(matchweek: Int): Flow<Boolean> = callbackFlow {
        val registration = matchweekDoc(matchweek).addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(false)
                return@addSnapshotListener
            }
            trySend(snapshot?.getBoolean("isValidated") == true)
        }
        awaitClose { registration.remove() }
    }

    suspend fun fetchNextPage(
        matchweek: Int,
        after: DocumentSnapshot?,
        currentCount: Int,
        pageSize: Int = GlobalLeaderboardRules.PAGE_SIZE,
    ): Result<LeaderboardPageResult> = withContext(Dispatchers.IO) {
        if (after == null || currentCount >= GlobalLeaderboardRules.TOP_LIMIT) {
            return@withContext Result.success(LeaderboardPageResult(emptyList(), after, false))
        }
        val remaining = (GlobalLeaderboardRules.TOP_LIMIT - currentCount).coerceAtLeast(1)
        val fetchLimit = pageSize.coerceAtMost(remaining).toLong()
        try {
            val snap = entriesCol(matchweek)
                .orderBy("points", Query.Direction.DESCENDING)
                .startAfter(after)
                .limit(fetchLimit)
                .get()
                .await()
            val docs = snap.documents
            val entries = docs.mapNotNull { parseEntry(it, matchweek) }
            val totalAfter = currentCount + entries.size
            val hasMore = docs.size >= fetchLimit.toInt() && totalAfter < GlobalLeaderboardRules.TOP_LIMIT
            Result.success(
                LeaderboardPageResult(
                    entries = entries,
                    lastSnapshot = docs.lastOrNull() ?: after,
                    hasMore = hasMore,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load next leaderboard page for mw_$matchweek", e)
            Result.failure(e)
        }
    }

    /**
     * Loads the current user's personal ranking for a matchweek using server-side count aggregation,
     * so users outside the Top 500 still see their exact global position.
     */
    suspend fun fetchMyRanking(matchweek: Int, uid: String): MyRankingResult =
        withContext(Dispatchers.IO) {
            try {
                val snap = entriesCol(matchweek).document(uid).get().await()
                if (!snap.exists()) {
                    return@withContext MyRankingResult(
                        entry = null,
                        rank = null,
                        isOutsideTop500 = false,
                    )
                }
                val entry = parseEntry(snap, matchweek)
                    ?: return@withContext MyRankingResult(null, null, false)

                val higherCount = entriesCol(matchweek)
                    .whereGreaterThan("points", entry.points)
                    .count()
                    .get(AggregateSource.SERVER)
                    .await()
                    .count

                val rank = GlobalLeaderboardRules.computePersonalRank(higherCount)
                MyRankingResult(
                    entry = entry,
                    rank = rank,
                    isOutsideTop500 = rank > GlobalLeaderboardRules.TOP_LIMIT,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to fetch personal ranking for mw_$matchweek", e)
                MyRankingResult(
                    entry = null,
                    rank = null,
                    isOutsideTop500 = false,
                    errorMessage = "Impossible de calculer votre rang actuellement.",
                )
            }
        }

    /**
     * Admin-only operation enforced by Firestore Security Rules:
     * Publishes official validated points for a user in a matchweek.
     */
    suspend fun setOfficialPointsAsAdmin(
        matchweek: Int,
        targetUid: String,
        targetDisplayName: String?,
        points: Int,
        validateMatchweek: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanUid = targetUid.trim()
        if (!GlobalLeaderboardRules.isValidMatchweek(matchweek)) {
            return@withContext Result.failure(IllegalArgumentException("Journée invalide (1–30)."))
        }
        if (cleanUid.isEmpty() || !cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
            return@withContext Result.failure(IllegalArgumentException("UID utilisateur invalide."))
        }
        val safePoints = points.coerceIn(0, GlobalLeaderboardRules.MAX_POINTS)

        try {
            val ref = entriesCol(matchweek).document(cleanUid)
            val existing = ref.get().await()

            if (existing.exists()) {
                val updates = buildMap<String, Any> {
                    put("points", safePoints)
                    put("validatedByAdmin", true)
                    val trimmed = targetDisplayName?.trim().orEmpty()
                    if (trimmed.isNotEmpty()) {
                        put("displayName", GlobalLeaderboardRules.resolveGoogleDisplayName(trimmed))
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.update(updates).await()
            } else {
                val publicSnap = try {
                    publicProfileDoc(cleanUid).get().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
                val resolvedName = GlobalLeaderboardRules.resolveGoogleDisplayName(
                    targetDisplayName?.takeIf { it.isNotBlank() }
                        ?: publicSnap?.getString("displayName")
                )
                val photoUrl = GlobalLeaderboardRules.sanitizeHttpsPhotoUrl(
                    publicSnap?.getString("photoUrl")
                )
                val payload = buildMap<String, Any> {
                    put("userId", cleanUid)
                    put("displayName", resolvedName)
                    if (photoUrl != null) put("photoUrl", photoUrl)
                    put("matchweekNumber", matchweek)
                    put("points", safePoints)
                    put("validatedByAdmin", true)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
            }

            if (validateMatchweek) {
                matchweekDoc(matchweek).set(
                    mapOf(
                        "matchweekNumber" to matchweek,
                        "isValidated" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Admin official score update failed", e)
            Result.failure(e)
        }
    }

    private fun parseEntry(doc: DocumentSnapshot, matchweek: Int): GlobalLeaderboardEntry? {
        val data = doc.data ?: return null
        val userId = (data["userId"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: doc.id
        val displayName = GlobalLeaderboardRules.resolveGoogleDisplayName(data["displayName"] as? String)
        val photoUrl = GlobalLeaderboardRules.sanitizeHttpsPhotoUrl(data["photoUrl"] as? String)
        val points = ((data["points"] as? Number)?.toInt() ?: 0)
            .coerceIn(0, GlobalLeaderboardRules.MAX_POINTS)
        val mw = ((data["matchweekNumber"] as? Number)?.toInt() ?: matchweek)
            .coerceIn(GlobalLeaderboardRules.MIN_MATCHWEEK, GlobalLeaderboardRules.MAX_MATCHWEEK)
        val validated = (data["validatedByAdmin"] as? Boolean) ?: false
        return GlobalLeaderboardEntry(
            userId = userId,
            displayName = displayName,
            photoUrl = photoUrl,
            matchweekNumber = mw,
            points = points,
            validatedByAdmin = validated,
        )
    }
}
