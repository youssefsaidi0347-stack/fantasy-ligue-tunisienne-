package com.example.update

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.data.remote.OperationType
import com.example.data.remote.logFirestoreError
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

const val ADMIN_EMAIL = "youssefsaidi0347@gmail.com"
const val GITHUB_REPO = "youssefsaidi0347-stack/fantasy-ligue-tunisienne-"
const val OFFICIAL_ANDROID_UPDATE_URL = "https://github.com/$GITHUB_REPO/releases/latest"

const val DEFAULT_MANDATORY_UPDATE_MESSAGE =
    "Une nouvelle version de Fantasy Ligue 1 Tunisienne est disponible.\n\n" +
        "Veuillez mettre à jour votre application pour continuer à jouer."

data class AppVersionConfig(
    val latestVersion: String = BuildConfig.VERSION_NAME,
    val minSupportedVersion: String = BuildConfig.VERSION_NAME,
    val latestVersionCode: Int = BuildConfig.VERSION_CODE,
    val minSupportedVersionCode: Int = BuildConfig.VERSION_CODE,
    val androidUpdateUrl: String = OFFICIAL_ANDROID_UPDATE_URL,
    val webUpdateUrl: String = "",
    val forceUpdate: Boolean = false,
    val message: String = DEFAULT_MANDATORY_UPDATE_MESSAGE,
)

/**
 * Explicit pre-login gate state so the app NEVER renders Google Sign-In or game UI
 * before Firestore /app_config/version has been checked against the server.
 */
sealed interface VersionGateState {
    data object Checking : VersionGateState
    data class UpdateRequired(val config: AppVersionConfig) : VersionGateState
    data class UpToDate(val config: AppVersionConfig?) : VersionGateState
    data class VerificationError(val messageFr: String) : VersionGateState
}

sealed interface VersionFetchResult {
    data class Loaded(val config: AppVersionConfig?) : VersionFetchResult
    data class Failed(val messageFr: String) : VersionFetchResult
}

object AppVersionManager {
    private const val TAG = "AppVersion"
    private const val CONFIG_COLLECTION = "app_config"
    private const val CONFIG_DOC_ID = "version"
    private const val CONFIG_PATH = "$CONFIG_COLLECTION/$CONFIG_DOC_ID"
    private const val SERVER_CHECK_TIMEOUT_MS = 12_000L

    fun isAdminEmail(email: String?): Boolean =
        email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true

    fun isValidOptionalHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.isEmpty() ||
            (trimmed.startsWith("https://") && !trimmed.contains(' ') && trimmed.length <= 500)
    }

    fun resolveAndroidUpdateUrl(config: AppVersionConfig?): String {
        val candidate = config?.androidUpdateUrl?.trim().orEmpty()
        return if (candidate.isNotEmpty() && isValidOptionalHttpsUrl(candidate)) {
            candidate
        } else {
            OFFICIAL_ANDROID_UPDATE_URL
        }
    }

    /**
     * Compares numeric version strings (e.g. "1.0" == "1.0.0", "1.1.0" > "1.0").
     * Returns < 0 if a < b, 0 if equal, > 0 if a > b.
     */
    fun compareVersions(a: String, b: String): Int {
        val cleanA = a.trim().substringBefore('-').substringBefore('+')
        val cleanB = b.trim().substringBefore('-').substringBefore('+')
        val partsA = cleanA.split('.').map { it.toIntOrNull() ?: 0 }
        val partsB = cleanB.split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun isUpdateRequired(
        currentVersionName: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        config: AppVersionConfig?,
    ): Boolean {
        if (config == null) return false
        if (currentVersionCode < config.minSupportedVersionCode) return true
        if (compareVersions(currentVersionName, config.minSupportedVersion) < 0) return true
        if (config.forceUpdate) {
            if (currentVersionCode < config.latestVersionCode) return true
            if (compareVersions(currentVersionName, config.latestVersion) < 0) return true
        }
        return false
    }

    /**
     * Evaluates a server fetch result into a strict blocking gate state.
     * On network/Firebase error, blocks entry so outdated clients cannot bypass the check.
     */
    fun evaluateGate(
        fetchResult: VersionFetchResult,
        currentVersionName: String = BuildConfig.VERSION_NAME,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
    ): VersionGateState = when (fetchResult) {
        is VersionFetchResult.Failed -> VersionGateState.VerificationError(fetchResult.messageFr)
        is VersionFetchResult.Loaded -> {
            val cfg = fetchResult.config
            if (cfg != null && isUpdateRequired(currentVersionName, currentVersionCode, cfg)) {
                VersionGateState.UpdateRequired(cfg)
            } else {
                VersionGateState.UpToDate(cfg)
            }
        }
    }

    private fun firestore(context: Context): FirebaseFirestore =
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

    internal fun parseVersionCode(raw: Any?, fallback: Int): Int {
        val parsed = when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().toIntOrNull()
            else -> null
        } ?: fallback
        return parsed.coerceIn(1, 1_000_000)
    }

    internal fun parseConfig(data: Map<String, Any?>?): AppVersionConfig? {
        if (data == null) return null
        val latestVersion = (data["latestVersion"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: BuildConfig.VERSION_NAME
        val minSupportedVersion = (data["minSupportedVersion"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: latestVersion
        val latestCode = parseVersionCode(data["latestVersionCode"], BuildConfig.VERSION_CODE)
        val minCode = parseVersionCode(data["minSupportedVersionCode"], 1)
        val androidUrl = (data["androidUpdateUrl"] as? String)?.trim().orEmpty()
        val webUrl = (data["webUpdateUrl"] as? String)?.trim().orEmpty()
        val forceUpdate = (data["forceUpdate"] as? Boolean) ?: false
        val message = (data["message"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_MANDATORY_UPDATE_MESSAGE

        return AppVersionConfig(
            latestVersion = latestVersion,
            minSupportedVersion = minSupportedVersion,
            latestVersionCode = latestCode,
            minSupportedVersionCode = minCode,
            androidUpdateUrl = if (androidUrl.isNotEmpty() && isValidOptionalHttpsUrl(androidUrl)) {
                androidUrl
            } else {
                OFFICIAL_ANDROID_UPDATE_URL
            },
            webUpdateUrl = if (isValidOptionalHttpsUrl(webUrl)) webUrl else "",
            forceUpdate = forceUpdate,
            message = message,
        )
    }

    /**
     * Real-time listener on /app_config/version so already-open or already-signed-in sessions
     * are locked immediately if an administrator publishes a new mandatory update.
     */
    fun observeVersionConfig(context: Context): Flow<VersionFetchResult> = callbackFlow {
        val registration = try {
            firestore(context)
                .collection(CONFIG_COLLECTION)
                .document(CONFIG_DOC_ID)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        logFirestoreError(error, OperationType.GET, CONFIG_PATH)
                        trySend(
                            VersionFetchResult.Failed(
                                "Impossible de vérifier la version officielle. Vérifiez votre connexion Internet."
                            )
                        )
                        return@addSnapshotListener
                    }
                    if (snapshot != null && !snapshot.metadata.isFromCache) {
                        if (snapshot.exists()) {
                            trySend(VersionFetchResult.Loaded(parseConfig(snapshot.data)))
                        } else {
                            trySend(VersionFetchResult.Loaded(null))
                        }
                    } else if (snapshot != null && snapshot.exists()) {
                        // Emit cached config ONLY if it already requires an update (fail-safe blocking)
                        val cachedCfg = parseConfig(snapshot.data)
                        if (cachedCfg != null && isUpdateRequired(config = cachedCfg)) {
                            trySend(VersionFetchResult.Loaded(cachedCfg))
                        }
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to attach version listener", e)
            trySend(
                VersionFetchResult.Failed(
                    "Impossible de contacter le serveur de mise à jour."
                )
            )
            null
        }
        awaitClose { registration?.remove() }
    }

    /**
     * Strict server-only version fetch (bypasses local Firestore cache) with timeout.
     */
    suspend fun fetchVersionFromServer(context: Context): VersionFetchResult =
        withContext(Dispatchers.IO) {
            try {
                val snap = withTimeoutOrNull(SERVER_CHECK_TIMEOUT_MS) {
                    firestore(context)
                        .collection(CONFIG_COLLECTION)
                        .document(CONFIG_DOC_ID)
                        .get(Source.SERVER)
                        .await()
                }
                if (snap == null) {
                    return@withContext VersionFetchResult.Failed(
                        "La vérification de version a expiré. Vérifiez votre connexion puis réessayez."
                    )
                }
                if (snap.exists()) {
                    VersionFetchResult.Loaded(parseConfig(snap.data))
                } else {
                    VersionFetchResult.Loaded(null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreError(e, OperationType.GET, CONFIG_PATH)
                VersionFetchResult.Failed(
                    "Impossible de vérifier la version officielle. Vérifiez votre connexion Internet."
                )
            }
        }

    suspend fun fetchVersionConfigOnce(context: Context): AppVersionConfig? =
        when (val res = fetchVersionFromServer(context)) {
            is VersionFetchResult.Loaded -> res.config
            is VersionFetchResult.Failed -> null
        }

    suspend fun saveVersionConfigAsAdmin(
        context: Context,
        config: AppVersionConfig,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val latest = config.latestVersion.trim()
        val min = config.minSupportedVersion.trim()
        val androidUrl = config.androidUpdateUrl.trim()
        val webUrl = config.webUpdateUrl.trim()
        val msg = config.message.trim().ifEmpty { DEFAULT_MANDATORY_UPDATE_MESSAGE }

        if (latest.isEmpty() || min.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Les versions minimale et la plus récente sont obligatoires.")
            )
        }
        if (config.latestVersionCode < 1 || config.minSupportedVersionCode < 1) {
            return@withContext Result.failure(
                IllegalArgumentException("Les codes de version doivent être >= 1.")
            )
        }
        if (!isValidOptionalHttpsUrl(androidUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("L'URL Android doit être vide ou commencer par https://")
            )
        }
        if (!isValidOptionalHttpsUrl(webUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("L'URL Web PWA doit être vide ou commencer par https://")
            )
        }

        try {
            val payload = mapOf<String, Any>(
                "latestVersion" to latest.take(32),
                "minSupportedVersion" to min.take(32),
                "latestVersionCode" to config.latestVersionCode.coerceIn(1, 1_000_000),
                "minSupportedVersionCode" to config.minSupportedVersionCode.coerceIn(1, 1_000_000),
                "androidUpdateUrl" to androidUrl.take(500),
                "webUpdateUrl" to webUrl.take(500),
                "forceUpdate" to config.forceUpdate,
                "message" to msg.take(1000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            firestore(context)
                .collection(CONFIG_COLLECTION)
                .document(CONFIG_DOC_ID)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, OperationType.WRITE, CONFIG_PATH)
            Result.failure(e)
        }
    }
}
