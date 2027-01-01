package com.example.data.live

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

data class ApiFixtureEvent(
    val minute: Int?,
    val extraMinute: Int?,
    val teamCode: String?,
    val playerName: String?,
    val assistName: String?,
    val type: String,   // "Goal", "Card", etc.
    val detail: String, // "Normal Goal", "Penalty", "Own Goal", "Yellow Card", "Red Card"
) {
    val minuteLabel: String?
        get() = when {
            minute == null -> null
            extraMinute != null && extraMinute > 0 -> "$minute+$extraMinute'"
            else -> "$minute'"
        }
}

data class ApiFixtureLineup(
    val teamCode: String,
    val startXI: List<String>,
    val substitutes: List<String>,
)

data class ApiFixtureSnapshot(
    val apiFixtureId: Long,
    val matchweekNumber: Int?,
    val homeCode: String,
    val awayCode: String,
    val homeScore: Int?,
    val awayScore: Int?,
    val statusLabel: String, // "À venir", "LIVE • 64'", "Terminé"
    val elapsedMinute: Int?,
    val stadiumName: String?,
    val kickoffIso: String?,
) {
    val isLive: Boolean get() = statusLabel.startsWith("LIVE") || statusLabel.startsWith("En direct")
    val isFinished: Boolean get() = statusLabel == "Terminé"
}

sealed interface LiveFetchResult<out T> {
    data class Success<T>(val data: T) : LiveFetchResult<T>
    data class Unavailable(val reasonFr: String, val isUnconfigured: Boolean = false) : LiveFetchResult<Nothing>
}

/**
 * Client HTTP réel vers API-Football v3 (Tunisian Ligue Professionnelle 1 : league=202, season=2026).
 * - Utilise exclusivement BuildConfig.API_FOOTBALL_KEY (configurée via le panneau Secrets d'AI Studio).
 * - Ne simule jamais de matchs, de scores ou de buteurs si la clé est absente ou si le réseau échoue.
 */
object LiveLeagueApiService {
    private const val BASE_URL = "https://v3.football.api-sports.io"
    private const val THESPORTSDB_URL = "https://www.thesportsdb.com/api/v1/json/3/eventsseason.php?id=4828&s=2026-2027"
    private const val LEAGUE_ID_TUNISIA_L1 = 202
    private const val SEASON_YEAR = 2026
    private const val DEFAULT_PLACEHOLDER = "API_FOOTBALL_KEY_DEFAULT_VALUE"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 12_000

    fun isConfigured(): Boolean {
        val key = BuildConfig.API_FOOTBALL_KEY.trim()
        return key.isNotEmpty() && key != DEFAULT_PLACEHOLDER
    }

    suspend fun fetchSeasonFixtures(): LiveFetchResult<List<ApiFixtureSnapshot>> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext LiveFetchResult.Unavailable(
                reasonFr = "Données indisponibles — configurez la clé API-Football dans le panneau Secrets d'AI Studio.",
                isUnconfigured = true,
            )
        }

        val url = "$BASE_URL/fixtures?league=$LEAGUE_ID_TUNISIA_L1&season=$SEASON_YEAR"
        val raw = executeGet(url) ?: return@withContext LiveFetchResult.Unavailable(
            reasonFr = "Données indisponibles — impossible de contacter la source en direct.",
        )

        return@withContext try {
            val root = JSONObject(raw)
            val errors = root.opt("errors")
            if (errors is JSONObject && errors.length() > 0) {
                return@withContext LiveFetchResult.Unavailable(
                    reasonFr = "Données indisponibles — réponse API refusée ou quota dépassé.",
                )
            }
            val arr = root.optJSONArray("response")
                ?: return@withContext LiveFetchResult.Unavailable("Données indisponibles — format inattendu.")

            val result = mutableListOf<ApiFixtureSnapshot>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val fixtureObj = item.optJSONObject("fixture") ?: continue
                val leagueObj = item.optJSONObject("league")
                val teamsObj = item.optJSONObject("teams") ?: continue
                val goalsObj = item.optJSONObject("goals")
                val statusObj = fixtureObj.optJSONObject("status")

                val homeName = teamsObj.optJSONObject("home")?.optString("name").orEmpty()
                val awayName = teamsObj.optJSONObject("away")?.optString("name").orEmpty()
                val homeCode = mapApiTeamToClubCode(homeName) ?: continue
                val awayCode = mapApiTeamToClubCode(awayName) ?: continue

                val shortStatus = statusObj?.optString("short").orEmpty()
                val elapsed = if (statusObj != null && !statusObj.isNull("elapsed")) statusObj.optInt("elapsed") else null
                val mappedStatus = mapStatusLabel(shortStatus, elapsed)

                val homeScore = if (goalsObj != null && !goalsObj.isNull("home")) goalsObj.optInt("home") else null
                val awayScore = if (goalsObj != null && !goalsObj.isNull("away")) goalsObj.optInt("away") else null

                val roundStr = leagueObj?.optString("round").orEmpty()
                val roundNum = Regex("(\\d+)\\s*$").find(roundStr)?.groupValues?.getOrNull(1)?.toIntOrNull()
                val venueName = fixtureObj.optJSONObject("venue")?.optString("name")?.takeIf { it.isNotBlank() && it != "null" }
                val dateIso = fixtureObj.optString("date").takeIf { it.isNotBlank() && it != "null" }

                result += ApiFixtureSnapshot(
                    apiFixtureId = fixtureObj.optLong("id"),
                    matchweekNumber = roundNum,
                    homeCode = homeCode,
                    awayCode = awayCode,
                    homeScore = homeScore,
                    awayScore = awayScore,
                    statusLabel = mappedStatus,
                    elapsedMinute = elapsed,
                    stadiumName = venueName,
                    kickoffIso = dateIso,
                )
            }
            LiveFetchResult.Success(result)
        } catch (_: Exception) {
            LiveFetchResult.Unavailable("Données indisponibles — erreur de lecture des résultats en direct.")
        }
    }

    suspend fun fetchFixtureEvents(apiFixtureId: Long): List<ApiFixtureEvent> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val raw = executeGet("$BASE_URL/fixtures/events?fixture=$apiFixtureId") ?: return@withContext emptyList()
        return@withContext try {
            val arr = JSONObject(raw).optJSONArray("response") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val ev = arr.optJSONObject(i) ?: continue
                    val timeObj = ev.optJSONObject("time")
                    val teamName = ev.optJSONObject("team")?.optString("name").orEmpty()
                    val playerName = ev.optJSONObject("player")?.optString("name")
                        ?.takeIf { it.isNotBlank() && it != "null" }
                    val assistName = ev.optJSONObject("assist")?.optString("name")
                        ?.takeIf { it.isNotBlank() && it != "null" }
                    val type = ev.optString("type").orEmpty()
                    val detail = ev.optString("detail").orEmpty()
                    add(
                        ApiFixtureEvent(
                            minute = if (timeObj != null && !timeObj.isNull("elapsed")) timeObj.optInt("elapsed") else null,
                            extraMinute = if (timeObj != null && !timeObj.isNull("extra")) timeObj.optInt("extra") else null,
                            teamCode = mapApiTeamToClubCode(teamName),
                            playerName = playerName,
                            assistName = assistName,
                            type = type,
                            detail = detail,
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchFixtureLineups(apiFixtureId: Long): List<ApiFixtureLineup> = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext emptyList()
        val raw = executeGet("$BASE_URL/fixtures/lineups?fixture=$apiFixtureId") ?: return@withContext emptyList()
        return@withContext try {
            val arr = JSONObject(raw).optJSONArray("response") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val teamName = item.optJSONObject("team")?.optString("name").orEmpty()
                    val teamCode = mapApiTeamToClubCode(teamName) ?: continue
                    val startArr = item.optJSONArray("startXI")
                    val subArr = item.optJSONArray("substitutes")
                    val startXI = buildList {
                        if (startArr != null) {
                            for (j in 0 until startArr.length()) {
                                val pName = startArr.optJSONObject(j)
                                    ?.optJSONObject("player")
                                    ?.optString("name")
                                    ?.takeIf { it.isNotBlank() && it != "null" }
                                if (pName != null) add(pName)
                            }
                        }
                    }
                    if (startXI.size < 7) continue
                    val substitutes = buildList {
                        if (subArr != null) {
                            for (j in 0 until subArr.length()) {
                                val pName = subArr.optJSONObject(j)
                                    ?.optJSONObject("player")
                                    ?.optString("name")
                                    ?.takeIf { it.isNotBlank() && it != "null" }
                                if (pName != null) add(pName)
                            }
                        }
                    }
                    add(ApiFixtureLineup(teamCode = teamCode, startXI = startXI, substitutes = substitutes))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Source secondaire publique sans clé (TheSportsDB, ligue 4828 — Tunisie Ligue 1)
     * permettant de récupérer les scores finaux réels si API-Football n'est pas configuré.
     * Note : ne fournit pas de direct minute par minute ni les buteurs en temps réel.
     */
    suspend fun fetchTheSportsDbFinishedFixtures(): List<ApiFixtureSnapshot> = withContext(Dispatchers.IO) {
        val raw = executePublicGet(THESPORTSDB_URL) ?: return@withContext emptyList()
        return@withContext try {
            val arr = JSONObject(raw).optJSONArray("events") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val ev = arr.optJSONObject(i) ?: continue
                    val homeName = ev.optString("strHomeTeam").orEmpty()
                    val awayName = ev.optString("strAwayTeam").orEmpty()
                    val homeCode = mapApiTeamToClubCode(homeName) ?: continue
                    val awayCode = mapApiTeamToClubCode(awayName) ?: continue
                    val homeScoreStr = ev.optString("intHomeScore").trim()
                    val awayScoreStr = ev.optString("intAwayScore").trim()
                    val homeScore = homeScoreStr.toIntOrNull()
                    val awayScore = awayScoreStr.toIntOrNull()
                    val statusRaw = ev.optString("strStatus").trim()
                    val isFinished = (homeScore != null && awayScore != null) &&
                        (statusRaw.equals("Match Finished", ignoreCase = true) ||
                            statusRaw.equals("FT", ignoreCase = true) ||
                            statusRaw.isEmpty())
                    if (!isFinished) continue
                    val roundNum = ev.optString("intRound").trim().toIntOrNull()
                    val venue = ev.optString("strVenue").takeIf { it.isNotBlank() && it != "null" }
                    add(
                        ApiFixtureSnapshot(
                            apiFixtureId = 0L,
                            matchweekNumber = roundNum,
                            homeCode = homeCode,
                            awayCode = awayCode,
                            homeScore = homeScore,
                            awayScore = awayScore,
                            statusLabel = "Terminé",
                            elapsedMinute = null,
                            stadiumName = venue,
                            kickoffIso = ev.optString("dateEvent").takeIf { it.isNotBlank() && it != "null" },
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun mapStatusLabel(shortCode: String, elapsed: Int?): String {
        return when (shortCode.uppercase()) {
            "FT", "AET", "PEN", "AWD", "WO" -> "Terminé"
            "1H", "2H", "ET", "P", "LIVE" -> if (elapsed != null && elapsed > 0) "LIVE • $elapsed'" else "LIVE"
            "HT" -> "LIVE • Mi-temps"
            "BT" -> "LIVE • Prol."
            "PST", "SUSP", "INT", "CANC", "ABD" -> "À confirmer"
            else -> "À venir"
        }
    }

    internal fun mapApiTeamToClubCode(rawName: String): String? {
        val norm = normalize(rawName)
        return when {
            norm.contains("esperance") || norm == "est" || norm.contains("es tunis") -> "EST"
            norm.contains("club africain") || norm == "ca" -> "CA"
            norm.contains("etoile") || norm.contains("es sahel") || norm == "ess" -> "ESS"
            norm.contains("beja") || norm == "ob" -> "OB"
            norm.contains("bizertin") || norm.contains("bizerte") || norm == "cab" -> "CAB"
            norm.contains("stade tunisien") || norm == "st" -> "ST"
            norm.contains("sfaxien") || norm == "css" || norm.contains("cs sfax") -> "CSS"
            norm.contains("omrane") || norm == "jso" -> "JSO"
            norm.contains("monastir") || norm == "usmo" -> "USMo"
            norm.contains("ben guerdane") || norm.contains("benguerdane") || norm == "usbg" -> "USBG"
            norm.contains("zarzis") || norm == "esz" -> "ESZ"
            norm.contains("metlaoui") || norm == "esm" -> "ESM"
            norm.contains("marsa") || norm == "asm" -> "ASM"
            norm.contains("hammam-lif") || norm.contains("hammam lif") || norm == "cshl" -> "CSHL"
            norm.contains("hammam-sousse") || norm.contains("hammam sousse") || norm == "eshs" -> "ESHS"
            norm.contains("sakiet") || norm.contains("eddaier") || norm == "psse" || norm == "pss" -> "PSSE"
            else -> null
        }
    }

    private fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value.trim().lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private fun executeGet(urlString: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("x-apisports-key", BuildConfig.API_FOOTBALL_KEY.trim())
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun executePublicGet(urlString: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode !in 200..299) return null
            BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
