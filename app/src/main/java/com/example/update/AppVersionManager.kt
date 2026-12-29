package com.example.update

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.data.remote.OperationType
import com.example.data.remote.logFirestoreError
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

const val ADMIN_EMAIL = "youssefsaidi0347@gmail.com"
const val GITHUB_REPO = "youssefsaidi0347-stack/fantasy-ligue-tunisienne-"
const val OFFICIAL_ANDROID_UPDATE_URL = "https://github.com/$GITHUB_REPO/releases/latest"

const val DEFAULT_MANDATORY_UPDATE_MESSAGE =
    "MISE À JOUR OBLIGATOIRE\n" +
        "Une nouvelle version de Fantasy Ligue Tunisienne est disponible !\n" +
        "Veuillez mettre à jour votre application pour continuer à jouer.\n" +
        "TAPEZ ICI POUR METTRE À JOUR"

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

object AppVersionManager {
    private const val TAG = "AppVersion"
    private const val CONFIG_COLLECTION = "app_config"
    private const val CONFIG_DOC_ID = "version"
    private const val CONFIG_PATH = "$CONFIG_COLLECTION/$CONFIG_DOC_ID"

    fun isAdminEmail(email: String?): Boolean =
        email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true

    fun isValidOptionalHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.isEmpty() || (trimmed.startsWith("https://") && !trimmed.contains(' ') && trimmed.length <= 500)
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

    private fun firestore(context: Context): FirebaseFirestore =
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

    private fun parseConfig(data: Map<String, Any?>?): AppVersionConfig? {
        if (data == null) return null
        val latestVersion = (data["latestVersion"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: BuildConfig.VERSION_NAME
        val minSupportedVersion = (data["minSupportedVersion"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: latestVersion
        val latestCode = ((data["latestVersionCode"] as? Number)?.toInt() ?: BuildConfig.VERSION_CODE)
            .coerceIn(1, 1_000_000)
        val minCode = ((data["minSupportedVersionCode"] as? Number)?.toInt() ?: 1)
            .coerceIn(1, 1_000_000)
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

    fun observeVersionConfig(context: Context): Flow<AppVersionConfig?> = callbackFlow {
        val registration = try {
            firestore(context)
                .collection(CONFIG_COLLECTION)
                .document(CONFIG_DOC_ID)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        logFirestoreError(error, OperationType.GET, CONFIG_PATH)
                        return@addSnapshotListener
                    }
                    if (snapshot != null && snapshot.exists()) {
                        trySend(parseConfig(snapshot.data))
                    } else {
                        trySend(null)
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to attach version listener", e)
            trySend(null)
            null
        }
        awaitClose { registration?.remove() }
    }

    suspend fun fetchVersionConfigOnce(context: Context): AppVersionConfig? =
        withContext(Dispatchers.IO) {
            try {
                val snap = firestore(context)
                    .collection(CONFIG_COLLECTION)
                    .document(CONFIG_DOC_ID)
                    .get()
                    .await()
                if (snap.exists()) parseConfig(snap.data) else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFirestoreError(e, OperationType.GET, CONFIG_PATH)
                null
            }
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
