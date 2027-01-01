package com.example.data.local

import com.example.data.model.CoachRules
import com.example.data.model.CoachStatus

data class SeedCoachMeta(
    val id: String,
    val clubCode: String,
    val name: String,
    val priceTnd: Long,
    val status: CoachStatus,
    val statusNote: String,
    val sources: List<String>,
)

/**
 * Liste des 16 entraîneurs vérifiés au 01/01/2027 (sources FR + AR).
 * Les prix de jeu (priceTnd) sont des valeurs d'équilibrage Fantasy indicatives,
 * non officielles, modifiables par l'administrateur.
 */
object CoachesSeedData {
    val SEED_COACHES: List<SeedCoachMeta> = listOf(
        SeedCoachMeta(
            id = "coach_est",
            clubCode = "EST",
            name = "Pablo Franco",
            priceTnd = 6_000_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé début oct. 2026 (remplace L. Reghecampf)",
            sources = listOf("wikipedia.org", "gnet.tn"),
        ),
        SeedCoachMeta(
            id = "coach_ca",
            clubCode = "CA",
            name = "Maher Kanzari",
            priceTnd = 5_500_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé en juil. 2026 (remplace F. Benzarti)",
            sources = listOf("lapresse.tn", "mosaiquefm.net", "africanmanager.com"),
        ),
        SeedCoachMeta(
            id = "coach_st",
            clubCode = "ST",
            name = "Tozé Marreco",
            priceTnd = 5_500_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé en juin 2026, confirmé en déc. 2026",
            sources = listOf("tap.info.tn", "wikipedia.org"),
        ),
        SeedCoachMeta(
            id = "coach_css",
            clubCode = "CSS",
            name = "Mohamed Kouki",
            priceTnd = 5_000_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé en oct. 2026 (remplace N. Kouki)",
            sources = listOf("lapresse.tn", "wikipedia.org", "ysscores.com"),
        ),
        SeedCoachMeta(
            id = "coach_usmo",
            clubCode = "USMo",
            name = "Romain Folz",
            priceTnd = 5_000_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé fin juin 2026",
            sources = listOf("tap.info.tn", "gnet.tn", "wikipedia.org"),
        ),
        SeedCoachMeta(
            id = "coach_usbg",
            clubCode = "USBG",
            name = "Sofiene Hidoussi",
            priceTnd = 4_500_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "En poste saison 2026–2027",
            sources = listOf("wikipedia.org", "letemps.news"),
        ),
        SeedCoachMeta(
            id = "coach_cab",
            clubCode = "CAB",
            name = "Mohamed Azaiez",
            priceTnd = 4_000_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "En poste saison 2026–2027",
            sources = listOf("lalertefoot.com", "besoccer.com"),
        ),
        SeedCoachMeta(
            id = "coach_ess",
            clubCode = "ESS",
            name = "Lassaâd Dridi",
            priceTnd = 4_000_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé le 23 nov. 2026 (remplace C. Bracconi)",
            sources = listOf("etoiledusahel.com", "africanmanager.com", "tap.info.tn"),
        ),
        SeedCoachMeta(
            id = "coach_psse",
            clubCode = "PSSE",
            name = "Yousri Ben Kahla",
            priceTnd = 3_500_000L,
            status = CoachStatus.DEPARTURE_UNCONFIRMED,
            statusNote = "Intention de départ évoquée le 20 déc. 2026 — départ non confirmé officiellement",
            sources = listOf("assarih.com", "jawharafm.net", "kawarji.com"),
        ),
        SeedCoachMeta(
            id = "coach_jso",
            clubCode = "JSO",
            name = "Amine Béji",
            priceTnd = 3_500_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Prolongé pour la saison 2026–2027",
            sources = listOf("tap.info.tn", "kawarji.com"),
        ),
        SeedCoachMeta(
            id = "coach_asm",
            clubCode = "ASM",
            name = "Chokri Khatoui",
            priceTnd = 3_500_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé les 13–14 déc. 2026 (remplace I. Ben Younes)",
            sources = listOf("mosaiquefm.net", "tap.info.tn", "assarih.com"),
        ),
        SeedCoachMeta(
            id = "coach_esz",
            clubCode = "ESZ",
            name = "Mohamed Ali Maâlej",
            priceTnd = 3_000_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé le 30 oct. 2026 (remplace C. Khatoui)",
            sources = listOf("mosaiquefm.net", "365scores.com"),
        ),
        SeedCoachMeta(
            id = "coach_esm",
            clubCode = "ESM",
            name = "Amine Gara",
            priceTnd = 3_000_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé en juil. 2026",
            sources = listOf("kawarji.com", "scorehubio.com", "roznema.tn"),
        ),
        SeedCoachMeta(
            id = "coach_cshl",
            clubCode = "CSHL",
            name = "Khaled Mouelhi",
            priceTnd = 3_000_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé le 20 nov. 2026 (remplace C. Dhaouadi)",
            sources = listOf("mosaiquefm.net", "lapresse.tn", "kawarji.com", "alchourouk.com"),
        ),
        SeedCoachMeta(
            id = "coach_eshs",
            clubCode = "ESHS",
            name = "Chiheb Ellili",
            priceTnd = 2_500_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé les 3–4 nov. 2026 (remplace F. Chouchane)",
            sources = listOf("mosaiquefm.net", "diwanfm.net", "assabahnews.tn", "alchourouk.com"),
        ),
        SeedCoachMeta(
            id = "coach_ob",
            clubCode = "OB",
            name = "Tarek Jarraya",
            priceTnd = 2_500_000L,
            status = CoachStatus.VERIFIED,
            statusNote = "Nommé le 13 nov. 2026 (remplace N. Bayaoui)",
            sources = listOf("tap.info.tn", "alchourouk.com", "365scores.com"),
        ),
    )

    private data class ClubRecord(var wins: Int = 0, var draws: Int = 0, var losses: Int = 0)

    fun buildSeedEntities(
        clubs: List<ClubEntity>,
        fixtures: List<FixtureEntity>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<CoachEntity> {
        val clubByCode = clubs.associateBy { it.code }
        val records = mutableMapOf<String, ClubRecord>()
        for (fx in fixtures) {
            val hScore = fx.homeScore ?: continue
            val aScore = fx.awayScore ?: continue
            val h = records.getOrPut(fx.homeCode) { ClubRecord() }
            val a = records.getOrPut(fx.awayCode) { ClubRecord() }
            when {
                hScore > aScore -> {
                    h.wins += 1
                    a.losses += 1
                }
                hScore < aScore -> {
                    a.wins += 1
                    h.losses += 1
                }
                else -> {
                    h.draws += 1
                    a.draws += 1
                }
            }
        }

        return SEED_COACHES.map { seed ->
            val club = clubByCode[seed.clubCode]
            val rec = records[seed.clubCode] ?: ClubRecord()
            CoachEntity(
                id = seed.id,
                clubCode = seed.clubCode,
                clubName = club?.name ?: seed.clubCode,
                clubColorHex = club?.primaryColorHex ?: 0xFF123A73,
                name = seed.name,
                priceTnd = seed.priceTnd,
                wins = rec.wins,
                draws = rec.draws,
                losses = rec.losses,
                status = seed.status.name,
                statusNote = seed.statusNote,
                verifiedAt = CoachRules.VERIFIED_DATE,
                sourcesCsv = seed.sources.joinToString(","),
                updatedAt = nowMillis,
            )
        }
    }
}
