package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.update.ADMIN_EMAIL
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToLong

const val PLAYER_OVERRIDES_COLLECTION = "player_overrides"
const val MIN_OFFICIAL_PRICE_TND = 2_000_000L
const val MAX_OFFICIAL_PRICE_TND = 12_000_000L
const val OFFICIAL_PRICE_STEP_TND = 500_000L

private val PLAYER_ID_REGEX = Regex("^[a-z]{2,5}_(gk|def|mid|fwd)_[0-9]{2}$")

@Keep
@IgnoreExtraProperties
data class PlayerOverride(
    val playerId: String = "",
    val name: String = "",
    val shortName: String = "",
    val priceTnd: Long = 0L,
    val updatedBy: String = "",
    val updatedAt: Timestamp? = null,
)

object PlayerOverrideValidator {
    fun isValidPlayerId(playerId: String): Boolean =
        playerId.length in 8..40 && PLAYER_ID_REGEX.matches(playerId)

    fun deriveShortName(fullName: String): String {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return ""
        val raw = when {
            parts.size == 1 -> parts.first()
            parts.size >= 3 && parts[parts.size - 2].lowercase() in setOf("ben", "el", "aït", "ait", "abdel", "dia") ->
                "${parts[parts.size - 2]} ${parts.last()}"
            else -> parts.last()
        }
        return raw.take(40)
    }

    fun parseMillionsToTnd(rawInput: String): Long? {
        val normalized = rawInput.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val millions = normalized.toDoubleOrNull() ?: return null
        if (!millions.isFinite()) return null
        return (millions * 1_000_000.0).roundToLong()
    }

    fun validate(playerId: String, name: String, shortName: String, priceTnd: Long): String? {
        if (!isValidPlayerId(playerId)) return "Identifiant joueur invalide : $playerId"
        val cleanName = name.trim()
        if (cleanName.length !in 2..80) return "Le nom complet doit contenir entre 2 et 80 caractères."
        val cleanShort = shortName.trim()
        if (cleanShort.length !in 1..40) return "Le nom court doit contenir entre 1 et 40 caractères."
        if (priceTnd !in MIN_OFFICIAL_PRICE_TND..MAX_OFFICIAL_PRICE_TND) {
            return "Le prix doit être compris entre 2,0 M et 12,0 M TND."
        }
        if (priceTnd % OFFICIAL_PRICE_STEP_TND != 0L) {
            return "Le prix doit être un multiple de 0,5 M TND."
        }
        return null
    }
}

class PlayerOverridesRepository(
    private val firestore: FirebaseFirestore,
) {
    companion object {
        private const val TAG = "PlayerOverridesRepo"

        fun create(context: Context): PlayerOverridesRepository {
            val dbId = context.getString(R.string.firestore_database_id)
            return PlayerOverridesRepository(FirebaseFirestore.getInstance(dbId))
        }
    }

    fun observeOverrides(
        onUpdate: (List<PlayerOverride>) -> Unit,
        onError: ((String) -> Unit)? = null,
    ): ListenerRegistration {
        return firestore.collection(PLAYER_OVERRIDES_COLLECTION)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "player_overrides listener error: ${error.message}")
                    onError?.invoke(error.message ?: "Erreur de lecture player_overrides.")
                    return@addSnapshotListener
                }
                val parsed = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    val name = (doc.getString("name") ?: "").trim()
                    val shortName = (doc.getString("shortName") ?: "").trim()
                    val priceTnd = (doc.get("priceTnd") as? Number)?.toLong() ?: return@mapNotNull null
                    val updatedBy = doc.getString("updatedBy") ?: ""
                    val updatedAt = doc.getTimestamp(
                        "updatedAt",
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                    val validationErr = PlayerOverrideValidator.validate(doc.id, name, shortName, priceTnd)
                    if (validationErr != null) {
                        Log.w(TAG, "Ignoring invalid override ${doc.id}: $validationErr")
                        return@mapNotNull null
                    }
                    PlayerOverride(
                        playerId = doc.id,
                        name = name,
                        shortName = shortName,
                        priceTnd = priceTnd,
                        updatedBy = updatedBy,
                        updatedAt = updatedAt,
                    )
                }
                onUpdate(parsed)
            }
    }

    suspend fun saveOverrideAsAdmin(
        playerId: String,
        name: String,
        shortName: String,
        priceTnd: Long,
    ): Result<PlayerOverride> {
        val currentUser = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Vous devez être connecté avec le compte administrateur."))
        val email = currentUser.email?.trim().orEmpty()
        if (!email.equals(ADMIN_EMAIL, ignoreCase = true) || !currentUser.isEmailVerified) {
            return Result.failure(
                SecurityException("Accès refusé : seul le compte administrateur vérifié ($ADMIN_EMAIL) peut modifier un joueur.")
            )
        }

        val cleanName = name.trim()
        val cleanShort = shortName.trim().ifEmpty { PlayerOverrideValidator.deriveShortName(cleanName) }
        val validationError = PlayerOverrideValidator.validate(playerId, cleanName, cleanShort, priceTnd)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }

        val payload = hashMapOf<String, Any>(
            "name" to cleanName,
            "shortName" to cleanShort,
            "priceTnd" to priceTnd,
            "updatedAt" to FieldValue.serverTimestamp(),
            "updatedBy" to currentUser.uid,
        )

        return try {
            firestore.collection(PLAYER_OVERRIDES_COLLECTION)
                .document(playerId)
                .set(payload, SetOptions.merge())
                .await()
            Result.success(
                PlayerOverride(
                    playerId = playerId,
                    name = cleanName,
                    shortName = cleanShort,
                    priceTnd = priceTnd,
                    updatedBy = currentUser.uid,
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(
                TAG,
                """{"error":"${e.message}","operationType":"write","path":"$PLAYER_OVERRIDES_COLLECTION/$playerId","userId":"${currentUser.uid}"}""",
                e,
            )
            Result.failure(e)
        }
    }
}
