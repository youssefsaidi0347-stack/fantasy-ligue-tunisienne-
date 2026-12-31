package com.example

import com.example.update.AppVersionConfig
import com.example.update.AppVersionManager
import com.example.update.DEFAULT_MANDATORY_UPDATE_MESSAGE
import com.example.update.OFFICIAL_ANDROID_UPDATE_URL
import com.example.update.VersionFetchResult
import com.example.update.VersionGateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionManagerTest {

    @Test
    fun compareVersionsHandlesDifferentSegmentLengths() {
        assertEquals(0, AppVersionManager.compareVersions("1.0", "1.0.0"))
        assertTrue(AppVersionManager.compareVersions("1.0.1", "1.0") > 0)
        assertTrue(AppVersionManager.compareVersions("1.0", "1.1.0") < 0)
        assertTrue(AppVersionManager.compareVersions("2.0", "1.9.9") > 0)
    }

    @Test
    fun isUpdateRequiredBlocksOutdatedClientsAndAllowsCurrent() {
        val upToDate = AppVersionConfig(
            latestVersion = "1.0.0",
            minSupportedVersion = "1.0.0",
            latestVersionCode = 1,
            minSupportedVersionCode = 1,
            forceUpdate = false,
        )
        assertFalse(AppVersionManager.isUpdateRequired("1.0", 1, upToDate))
        assertFalse(AppVersionManager.isUpdateRequired("1.0", 1, null))

        val minVersionHigher = upToDate.copy(minSupportedVersion = "1.1.0")
        assertTrue(AppVersionManager.isUpdateRequired("1.0", 1, minVersionHigher))

        val minCodeHigher = upToDate.copy(minSupportedVersionCode = 2)
        assertTrue(AppVersionManager.isUpdateRequired("1.0", 1, minCodeHigher))

        val forceNewer = upToDate.copy(
            latestVersion = "1.2.0",
            latestVersionCode = 2,
            forceUpdate = true,
        )
        assertTrue(AppVersionManager.isUpdateRequired("1.0", 1, forceNewer))
        assertFalse(AppVersionManager.isUpdateRequired("1.2.0", 2, forceNewer))
    }

    @Test
    fun evaluateGateCoversAllSixUpdateScenarios() {
        val requiredConfig = AppVersionConfig(
            latestVersion = "2.0.0",
            minSupportedVersion = "2.0.0",
            latestVersionCode = 2,
            minSupportedVersionCode = 2,
            androidUpdateUrl = OFFICIAL_ANDROID_UPDATE_URL,
            forceUpdate = true,
        )

        // Scenario 1/2/3/4: Outdated client (old signed-in, old signed-out, new install on old APK) -> BLOCKED
        val outdatedGate = AppVersionManager.evaluateGate(
            fetchResult = VersionFetchResult.Loaded(requiredConfig),
            currentVersionName = "1.0.0",
            currentVersionCode = 1,
        )
        assertTrue(outdatedGate is VersionGateState.UpdateRequired)
        assertEquals(
            OFFICIAL_ANDROID_UPDATE_URL,
            AppVersionManager.resolveAndroidUpdateUrl((outdatedGate as VersionGateState.UpdateRequired).config),
        )

        // Network/Firebase failure -> BLOCKED with retry (never silently bypasses!)
        val errorGate = AppVersionManager.evaluateGate(
            fetchResult = VersionFetchResult.Failed("Erreur réseau"),
            currentVersionName = "1.0.0",
            currentVersionCode = 1,
        )
        assertTrue(errorGate is VersionGateState.VerificationError)

        // Scenario 6: Up-to-date client -> ALLOWED
        val upToDateGate = AppVersionManager.evaluateGate(
            fetchResult = VersionFetchResult.Loaded(requiredConfig),
            currentVersionName = "2.0.0",
            currentVersionCode = 2,
        )
        assertTrue(upToDateGate is VersionGateState.UpToDate)

        // No remote config doc -> ALLOWED
        val noConfigGate = AppVersionManager.evaluateGate(
            fetchResult = VersionFetchResult.Loaded(null),
            currentVersionName = "1.0.0",
            currentVersionCode = 1,
        )
        assertTrue(noConfigGate is VersionGateState.UpToDate)
    }

    @Test
    fun urlValidationAndAdminCheckWorkStrictly() {
        assertTrue(AppVersionManager.isValidOptionalHttpsUrl(""))
        assertTrue(AppVersionManager.isValidOptionalHttpsUrl("https://example.github.io/fantasy-ligue-tunisienne-/"))
        assertFalse(AppVersionManager.isValidOptionalHttpsUrl("http://insecure.example/app"))
        assertFalse(AppVersionManager.isValidOptionalHttpsUrl("javascript:alert(1)"))

        assertTrue(AppVersionManager.isAdminEmail("youssefsaidi0347@gmail.com"))
        assertTrue(AppVersionManager.isAdminEmail("YoussefSaidi0347@gmail.com"))
        assertFalse(AppVersionManager.isAdminEmail("other@example.com"))
        assertFalse(AppVersionManager.isAdminEmail(null))
    }

    @Test
    fun mandatoryUpdateMessageContainsRequiredFrenchCopy() {
        assertTrue(DEFAULT_MANDATORY_UPDATE_MESSAGE.contains("Une nouvelle version de Fantasy Ligue 1 Tunisienne est disponible."))
        assertTrue(DEFAULT_MANDATORY_UPDATE_MESSAGE.contains("Veuillez mettre à jour votre application pour continuer à jouer."))
    }

    @Test
    fun officialGithubReleasesUrlIsDefaultAndResolved() {
        val expected = "https://github.com/youssefsaidi0347-stack/fantasy-ligue-tunisienne-/releases/latest"
        assertEquals(expected, OFFICIAL_ANDROID_UPDATE_URL)
        assertEquals(expected, AppVersionConfig().androidUpdateUrl)
        assertEquals(expected, AppVersionManager.resolveAndroidUpdateUrl(null))
        assertEquals(expected, AppVersionManager.resolveAndroidUpdateUrl(AppVersionConfig(androidUpdateUrl = "")))
        assertEquals(expected, AppVersionManager.resolveAndroidUpdateUrl(AppVersionConfig(androidUpdateUrl = "http://insecure.example/apk")))
        val custom = "https://github.com/youssefsaidi0347-stack/fantasy-ligue-tunisienne-/releases/tag/v1.1.0"
        assertEquals(custom, AppVersionManager.resolveAndroidUpdateUrl(AppVersionConfig(androidUpdateUrl = custom)))
    }

    @Test
    fun parseConfigHandlesNumericStringsAndTriggersUpdateForOlderVersion() {
        val rawFirestoreMap = mapOf<String, Any?>(
            "latestVersion" to "2.0.0",
            "minSupportedVersion" to "1.5.0",
            "latestVersionCode" to "3",
            "minSupportedVersionCode" to "2",
            "androidUpdateUrl" to "",
            "webUpdateUrl" to "",
            "forceUpdate" to false,
        )
        val parsed = AppVersionManager.parseConfig(rawFirestoreMap)
        assertEquals(3, parsed?.latestVersionCode)
        assertEquals(2, parsed?.minSupportedVersionCode)
        assertEquals(OFFICIAL_ANDROID_UPDATE_URL, parsed?.androidUpdateUrl)

        // Older installed version (1.0 / 1) -> UpdateRequired
        val oldGate = AppVersionManager.evaluateGate(
            fetchResult = VersionFetchResult.Loaded(parsed),
            currentVersionName = "1.0",
            currentVersionCode = 1,
        )
        assertTrue(oldGate is VersionGateState.UpdateRequired)

        // Recent version (1.5.0 / 2) -> UpToDate
        val recentGate = AppVersionManager.evaluateGate(
            fetchResult = VersionFetchResult.Loaded(parsed),
            currentVersionName = "1.5.0",
            currentVersionCode = 2,
        )
        assertTrue(recentGate is VersionGateState.UpToDate)
    }

    @Test
    fun liveFirestoreDocumentPayloadAllowsCurrentAndBlocksOlderVersion() {
        val livePayload = mapOf<String, Any?>(
            "minSupportedVersion" to "1.0.0",
            "minSupportedVersionCode" to "1",
        )
        val parsed = AppVersionManager.parseConfig(livePayload)
        assertEquals("1.0.0", parsed?.minSupportedVersion)
        assertEquals(1, parsed?.minSupportedVersionCode)
        assertEquals(OFFICIAL_ANDROID_UPDATE_URL, parsed?.androidUpdateUrl)
        assertFalse(parsed?.forceUpdate ?: true)

        // Installed Android app (v1.0 / code 1) -> UpToDate with non-null config
        val currentGate = AppVersionManager.evaluateGate(
            fetchResult = VersionFetchResult.Loaded(parsed),
            currentVersionName = "1.0",
            currentVersionCode = 1,
        )
        assertTrue(currentGate is VersionGateState.UpToDate)
        assertEquals("1.0.0", (currentGate as VersionGateState.UpToDate).config?.minSupportedVersion)

        // Older Android app (v0.9.0 / code 1) -> UpdateRequired
        val olderGate = AppVersionManager.evaluateGate(
            fetchResult = VersionFetchResult.Loaded(parsed),
            currentVersionName = "0.9.0",
            currentVersionCode = 1,
        )
        assertTrue(olderGate is VersionGateState.UpdateRequired)
    }
}
