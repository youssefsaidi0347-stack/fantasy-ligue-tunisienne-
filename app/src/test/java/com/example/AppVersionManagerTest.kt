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
}
