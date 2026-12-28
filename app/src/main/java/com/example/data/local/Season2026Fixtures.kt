package com.example.data.local

/**
 * Calendrier et résultats de la Ligue 1 Professionnelle de Tunisie (saison 2026-2027) — 30 journées (240 matchs).
 *
 * Sources vérifiées :
 * - J1 à J12 (96/96 matchs terminés) : kawarji.com, webdo.tn, lapresse.tn,
 *   mosaiquefm.net, tap.info.tn, africanmanager.com, 365scores.com.
 *   Inclut désormais J9 (CSHL 2-1 OB, 29 nov. 2026) et J11 (OB 2-3 CSS, 24 déc. 2026).
 * - J13 (2-3 janv. 2027 • 14h00), J14 (9-10 janv. 2027) et J15 (16-17 janv. 2027) :
 *   affiches officielles vérifiées (flashscore.fr, mosaiquefm.net, africanmanager.com).
 * - J16 à J30 (phase retour) : miroir exact aller→retour (domicile/extérieur inversés) de J1 à J15.
 *   Dates officielles FTF confirmées pour J16 à J21 (mosaiquefm.net / universnews.tn).
 *   J22 à J30 : dates et horaires non encore publiés par la FTF → « À confirmer ».
 * - Aucun score, buteur ou date fictif n'est inventé.
 */
internal object Season2026Fixtures {

    const val TO_CONFIRM = "À confirmer"

    private data class ClubMeta(
        val name: String,
        val colorHex: Long,
    )

    private val clubMetaByCode: Map<String, ClubMeta> = mapOf(
        "EST" to ClubMeta("Espérance Sportive de Tunis", 0xFFD9A326),
        "CA" to ClubMeta("Club Africain", 0xFFC62828),
        "ESS" to ClubMeta("Étoile Sportive du Sahel", 0xFFB71C1C),
        "OB" to ClubMeta("Olympique Béja", 0xFFAD1457),
        "CAB" to ClubMeta("Club Athlétique Bizertin", 0xFFF9A825),
        "ST" to ClubMeta("Stade Tunisien", 0xFF2E7D32),
        "CSS" to ClubMeta("Club Sportif Sfaxien", 0xFF263238),
        "JSO" to ClubMeta("Jeunesse Sportive d'El Omrane", 0xFF00838F),
        "USMo" to ClubMeta("US Monastir", 0xFF1565C0),
        "USBG" to ClubMeta("US Ben Guerdane", 0xFFF9A825),
        "ESZ" to ClubMeta("ES Zarzis", 0xFFD32F2F),
        "ESM" to ClubMeta("ES Métlaoui", 0xFFFBC02D),
        "ASM" to ClubMeta("AS Marsa", 0xFFF9A825),
        "CSHL" to ClubMeta("CS Hammam-Lif", 0xFF2E7D32),
        "ESHS" to ClubMeta("ES Hammam-Sousse", 0xFFFBC02D),
        "PSSE" to ClubMeta("PS Sakiet Eddaïer", 0xFF1E88E5),
    )

    private fun fx(
        mw: Int,
        idx: Int,
        homeCode: String,
        awayCode: String,
        homeScore: Int?,
        awayScore: Int?,
        statusLabel: String,
        kickoffLabel: String,
        stadiumName: String = TO_CONFIRM,
        summary: String = "Statistiques fantasy : $TO_CONFIRM",
    ): FixtureEntity {
        val home = clubMetaByCode.getValue(homeCode)
        val away = clubMetaByCode.getValue(awayCode)
        return FixtureEntity(
            id = "j${mw}_$idx",
            matchweekNumber = mw,
            homeClub = home.name,
            homeCode = homeCode,
            homeColorHex = home.colorHex,
            awayClub = away.name,
            awayCode = awayCode,
            awayColorHex = away.colorHex,
            homeScore = homeScore,
            awayScore = awayScore,
            statusLabel = statusLabel,
            kickoffLabel = kickoffLabel,
            stadiumName = stadiumName,
            performancesSummary = summary,
        )
    }

    private val returnLegDateRanges: Map<Int, String> = mapOf(
        16 to "5 - 7 fév. 2027",
        17 to "13 - 14 fév. 2027",
        18 to "20 - 21 fév. 2027",
        19 to "9 - 12 mars 2027",
        20 to "13 - 15 mars 2027",
        21 to "17 - 20 mars 2027",
    )

    private val firstLegFixtures: List<FixtureEntity> = listOf(
        // JOURNÉE 1 (22 - 23 août 2026) — Terminée
        fx(1, 1, "PSSE", "JSO", 2, 0, "Terminé", "sam. 22 août • Heure : $TO_CONFIRM"),
        fx(1, 2, "ST", "CSS", 1, 1, "Terminé", "sam. 22 août • Heure : $TO_CONFIRM"),
        fx(1, 3, "ESHS", "USMo", 0, 0, "Terminé", "sam. 22 août • Heure : $TO_CONFIRM"),
        fx(1, 4, "USBG", "CSHL", 1, 0, "Terminé", "sam. 22 août (mis à jour)"),
        fx(1, 5, "EST", "ESS", 3, 2, "Terminé", "dim. 23 août • Heure : $TO_CONFIRM"),
        fx(1, 6, "ESM", "CA", 0, 1, "Terminé", "dim. 23 août • Heure : $TO_CONFIRM"),
        fx(1, 7, "CAB", "ASM", 1, 0, "Terminé", "dim. 23 août • Heure : $TO_CONFIRM"),
        fx(1, 8, "ESZ", "OB", 1, 0, "Terminé", "dim. 23 août • Heure : $TO_CONFIRM"),

        // JOURNÉE 2 (29 - 30 août 2026) — Terminée
        fx(2, 1, "CSS", "ESZ", 2, 1, "Terminé", "sam. 29 août • Heure : $TO_CONFIRM"),
        fx(2, 2, "ASM", "PSSE", 0, 0, "Terminé", "sam. 29 août • Heure : $TO_CONFIRM"),
        fx(2, 3, "CA", "ESHS", 1, 0, "Terminé", "sam. 29 août • Heure : $TO_CONFIRM"),
        fx(2, 4, "USMo", "ST", 2, 1, "Terminé", "sam. 29 août • Heure : $TO_CONFIRM"),
        fx(2, 5, "ESS", "ESM", 2, 1, "Terminé", "dim. 30 août • Heure : $TO_CONFIRM"),
        fx(2, 6, "JSO", "EST", 3, 1, "Terminé", "dim. 30 août • Heure : $TO_CONFIRM"),
        fx(2, 7, "OB", "USBG", 1, 2, "Terminé", "dim. 30 août • Heure : $TO_CONFIRM"),
        fx(2, 8, "CSHL", "CAB", 0, 1, "Terminé", "dim. 30 août • Heure : $TO_CONFIRM"),

        // JOURNÉE 3 (5 - 6 sept. 2026 + rattrapages) — Terminée
        fx(3, 1, "CAB", "OB", 1, 1, "Terminé", "sam. 5 sept. • Heure : $TO_CONFIRM"),
        fx(3, 2, "PSSE", "CSHL", 1, 0, "Terminé", "sam. 5 sept. • Heure : $TO_CONFIRM"),
        fx(3, 3, "ESM", "ESHS", 1, 0, "Terminé", "dim. 6 sept. • Heure : $TO_CONFIRM"),
        fx(3, 4, "ESS", "JSO", 1, 1, "Terminé", "dim. 6 sept. • Heure : $TO_CONFIRM"),
        fx(3, 5, "EST", "ASM", 2, 1, "Terminé", "dim. 6 sept. • Heure : $TO_CONFIRM"),
        fx(3, 6, "USBG", "CSS", 1, 1, "Terminé", "mer. 16 sept. (retard)"),
        fx(3, 7, "ESZ", "USMo", 1, 2, "Terminé", "jeu. 17 sept. (retard)"),
        fx(3, 8, "ST", "CA", 2, 1, "Terminé", "mar. 3 nov. (retard)"),

        // JOURNÉE 4 (12 - 20 sept. 2026) — Terminée
        fx(4, 1, "ESHS", "ST", 1, 3, "Terminé", "sam. 12 sept. • Heure : $TO_CONFIRM"),
        fx(4, 2, "USMo", "USBG", 3, 3, "Terminé", "sam. 12 sept. • Heure : $TO_CONFIRM"),
        fx(4, 3, "ASM", "ESS", 1, 0, "Terminé", "sam. 12 sept. • Heure : $TO_CONFIRM"),
        fx(4, 4, "CSHL", "EST", 0, 1, "Terminé", "dim. 13 sept. • Heure : $TO_CONFIRM"),
        fx(4, 5, "OB", "PSSE", 1, 1, "Terminé", "dim. 13 sept. • Heure : $TO_CONFIRM"),
        fx(4, 6, "JSO", "ESM", 1, 0, "Terminé", "dim. 13 sept. • Heure : $TO_CONFIRM"),
        fx(4, 7, "CSS", "CAB", 2, 0, "Terminé", "dim. 20 sept. • Heure : $TO_CONFIRM"),
        fx(4, 8, "CA", "ESZ", 1, 0, "Terminé", "dim. 20 sept. • Heure : $TO_CONFIRM"),

        // JOURNÉE 5 (10 - 11 oct. 2026, 14h30) — Terminée
        fx(5, 1, "PSSE", "CSS", 1, 0, "Terminé", "sam. 10 oct. • 14h30"),
        fx(5, 2, "USBG", "CA", 2, 1, "Terminé", "sam. 10 oct. • 14h30"),
        fx(5, 3, "EST", "OB", 3, 1, "Terminé", "sam. 10 oct. • 14h30"),
        fx(5, 4, "CAB", "USMo", 0, 0, "Terminé", "sam. 10 oct. • 14h30"),
        fx(5, 5, "ESZ", "ESHS", 2, 0, "Terminé", "dim. 11 oct. • 14h30"),
        fx(5, 6, "ESS", "CSHL", 0, 1, "Terminé", "dim. 11 oct. • 14h30"),
        fx(5, 7, "ESM", "ST", 1, 2, "Terminé", "dim. 11 oct. • 14h30"),
        fx(5, 8, "JSO", "ASM", 0, 0, "Terminé", "dim. 11 oct. • 14h30"),

        // JOURNÉE 6 (17 - 29 oct. 2026) — Terminée
        fx(6, 1, "USBG", "ESHS", 0, 2, "Terminé", "sam. 17 oct. • Heure : $TO_CONFIRM"),
        fx(6, 2, "OB", "ESS", 1, 2, "Terminé", "dim. 18 oct. • Heure : $TO_CONFIRM"),
        fx(6, 3, "USMo", "PSSE", 1, 0, "Terminé", "dim. 18 oct. • Heure : $TO_CONFIRM"),
        fx(6, 4, "CSHL", "JSO", 1, 1, "Terminé", "dim. 18 oct. • Heure : $TO_CONFIRM"),
        fx(6, 5, "ASM", "ESM", 3, 0, "Terminé", "dim. 18 oct. • Heure : $TO_CONFIRM"),
        fx(6, 6, "CSS", "EST", 0, 0, "Terminé", "jeu. 29 oct. (retard)"),
        fx(6, 7, "CA", "CAB", 3, 2, "Terminé", "jeu. 29 oct. (retard)"),
        fx(6, 8, "ST", "ESZ", 1, 0, "Terminé", "jeu. 29 oct. (retard)"),

        // JOURNÉE 7 (23 - 25 oct. 2026) — Terminée
        fx(7, 1, "CAB", "ESHS", 3, 1, "Terminé", "23-25 oct. • Heure : $TO_CONFIRM"),
        fx(7, 2, "ASM", "CSHL", 1, 1, "Terminé", "23-25 oct. • Heure : $TO_CONFIRM"),
        fx(7, 3, "JSO", "OB", 0, 0, "Terminé", "23-25 oct. • Heure : $TO_CONFIRM"),
        fx(7, 4, "USBG", "ST", 1, 0, "Terminé", "23-25 oct. • Heure : $TO_CONFIRM"),
        fx(7, 5, "EST", "USMo", 1, 0, "Terminé", "23-25 oct. • Heure : $TO_CONFIRM"),
        fx(7, 6, "ESS", "CSS", 1, 1, "Terminé", "23-25 oct. • Heure : $TO_CONFIRM"),
        fx(7, 7, "PSSE", "CA", 0, 0, "Terminé", "23-25 oct. • Heure : $TO_CONFIRM"),
        fx(7, 8, "ESM", "ESZ", 2, 1, "Terminé", "23-25 oct. • Heure : $TO_CONFIRM"),

        // JOURNÉE 8 (20 - 22 nov. 2026) — Terminée
        fx(8, 1, "OB", "ASM", 1, 1, "Terminé", "ven. 20 nov. • Heure : $TO_CONFIRM"),
        fx(8, 2, "CSHL", "ESM", 0, 3, "Terminé", "ven. 20 nov. • Heure : $TO_CONFIRM"),
        fx(8, 3, "ESHS", "PSSE", 0, 0, "Terminé", "ven. 20 nov. • Heure : $TO_CONFIRM"),
        fx(8, 4, "CSS", "JSO", 2, 1, "Terminé", "sam. 21 nov. • Heure : $TO_CONFIRM"),
        fx(8, 5, "USMo", "ESS", 2, 0, "Terminé", "sam. 21 nov. • Heure : $TO_CONFIRM"),
        fx(8, 6, "ST", "CAB", 1, 0, "Terminé", "sam. 21 nov. • Heure : $TO_CONFIRM"),
        fx(8, 7, "CA", "EST", 0, 0, "Terminé", "dim. 22 nov. • Heure : $TO_CONFIRM"),
        fx(8, 8, "ESZ", "USBG", 1, 0, "Terminé", "dim. 22 nov. • Heure : $TO_CONFIRM"),

        // JOURNÉE 9 (28 nov. - 10 déc. 2026) — Terminée (CSHL 2-1 OB vérifié via 365scores)
        fx(9, 1, "PSSE", "ST", 0, 1, "Terminé", "sam. 28 nov. • Heure : $TO_CONFIRM", "Stade Taieb Mhiri (Sfax)", "ST : Mame Thioune"),
        fx(9, 2, "CSHL", "OB", 2, 1, "Terminé", "dim. 29 nov. • Heure : $TO_CONFIRM", TO_CONFIRM, "Mi-temps : 1-1 • Buteurs : $TO_CONFIRM"),
        fx(9, 3, "ESM", "USBG", 0, 3, "Terminé", "Date/heure : $TO_CONFIRM"),
        fx(9, 4, "JSO", "USMo", 0, 2, "Terminé", "Date/heure : $TO_CONFIRM"),
        fx(9, 5, "CAB", "ESZ", 2, 1, "Terminé", "Date/heure : $TO_CONFIRM", "Stade du 15-Octobre (Bizerte)"),
        fx(9, 6, "ESS", "CA", 1, 1, "Terminé", "Rattrapage • Heure : $TO_CONFIRM", TO_CONFIRM, "ESS : Achraf Ben Dhiaf 21' • CA : Ghaith Zaalouni 45+3'"),
        fx(9, 7, "EST", "ESHS", 1, 0, "Terminé", "Rattrapage • Heure : $TO_CONFIRM", TO_CONFIRM, "EST : Hamza Rafia 79'"),
        fx(9, 8, "ASM", "CSS", 0, 1, "Terminé", "jeu. 10 déc. (retard)", TO_CONFIRM, "CSS : Youssef Habchia"),

        // JOURNÉE 10 (5 - 13 déc. 2026) — Terminée
        fx(10, 1, "ESHS", "ESS", 0, 1, "Terminé", "sam. 5 déc. • Heure : $TO_CONFIRM"),
        fx(10, 2, "ESZ", "PSSE", 1, 1, "Terminé", "sam. 5 déc. • Heure : $TO_CONFIRM"),
        fx(10, 3, "OB", "ESM", 1, 1, "Terminé", "dim. 6 déc. • Heure : $TO_CONFIRM"),
        fx(10, 4, "USMo", "ASM", 2, 2, "Terminé", "dim. 6 déc. • Heure : $TO_CONFIRM"),
        fx(10, 5, "USBG", "CAB", 1, 1, "Terminé", "dim. 6 déc. • Heure : $TO_CONFIRM"),
        fx(10, 6, "CA", "JSO", 2, 0, "Terminé", "sam. 12 déc. (retard)"),
        fx(10, 7, "ST", "EST", 1, 1, "Terminé", "dim. 13 déc. (retard)", TO_CONFIRM, "ST : Youssouf Oumarou 29' • EST : Lucas Ribeiro 83'"),
        fx(10, 8, "CSS", "CSHL", 1, 0, "Terminé", "dim. 13 déc. (retard)", TO_CONFIRM, "CSS : Josna Loulendo 45+5'"),

        // JOURNÉE 11 (Décembre 2026) — Terminée (OB 2-3 CSS vérifié le 24 déc. 2026)
        fx(11, 1, "ESM", "CAB", 0, 1, "Terminé", "Date/heure : $TO_CONFIRM"),
        fx(11, 2, "PSSE", "USBG", 0, 1, "Terminé", "Date/heure : $TO_CONFIRM"),
        fx(11, 3, "CSHL", "USMo", 2, 1, "Terminé", "Date/heure : $TO_CONFIRM"),
        fx(11, 4, "ESS", "ST", 1, 1, "Terminé", "Date/heure : $TO_CONFIRM", "Stade Olympique de Sousse"),
        fx(11, 5, "JSO", "ESHS", 2, 1, "Terminé", "Date/heure : $TO_CONFIRM"),
        fx(11, 6, "EST", "ESZ", 3, 0, "Terminé", "Date/heure : $TO_CONFIRM"),
        fx(11, 7, "ASM", "CA", 0, 1, "Terminé", "Date/heure : $TO_CONFIRM"),
        fx(11, 8, "OB", "CSS", 2, 3, "Terminé", "jeu. 24 déc. • Heure : $TO_CONFIRM", "Stade Boujemaa Kmiti (Béja)", "OB : K. Hammami csc 6', F. Ben Hassine 17' • CSS : Y. Habchia 47', M. H. Hadouchi 51', A. Maaloul 62'"),

        // JOURNÉE 12 (25 - 27 déc. 2026) — Terminée
        fx(12, 1, "CAB", "PSSE", 0, 0, "Terminé", "ven. 25 déc. • Heure : $TO_CONFIRM"),
        fx(12, 2, "ST", "JSO", 1, 0, "Terminé", "ven. 25 déc. • Heure : $TO_CONFIRM", TO_CONFIRM, "ST : Mame Thioune 45+1'"),
        fx(12, 3, "USBG", "EST", 0, 0, "Terminé", "sam. 26 déc. • Heure : $TO_CONFIRM"),
        fx(12, 4, "ESHS", "ASM", 0, 0, "Terminé", "sam. 26 déc. • Heure : $TO_CONFIRM"),
        fx(12, 5, "CA", "CSHL", 2, 1, "Terminé", "dim. 27 déc. • Heure : $TO_CONFIRM", TO_CONFIRM, "CA : Sadok Kadida 8', Bilel Aït Malek 33' • CSHL : M. A. Mejri 87'"),
        fx(12, 6, "CSS", "ESM", 1, 1, "Terminé", "dim. 27 déc. • Heure : $TO_CONFIRM", TO_CONFIRM, "CSS : Josna Loulendo 50' • ESM : Mohamed Ameur Jouini 34'"),
        fx(12, 7, "USMo", "OB", 2, 1, "Terminé", "dim. 27 déc. • Heure : $TO_CONFIRM", TO_CONFIRM, "USMo : Rayane Jerbi 48', Ahmed Bouassida 70' sp • OB : Youssef Azib 84'"),
        fx(12, 8, "ESZ", "ESS", 1, 1, "Terminé", "dim. 27 déc. • Heure : $TO_CONFIRM", TO_CONFIRM, "ESZ : Dhiaeddine Jouini 79' • ESS : Houssem Dagdoug 42'"),

        // JOURNÉE 13 (2 - 3 janv. 2027 • 14h00) — À venir
        fx(13, 1, "EST", "CAB", null, null, "À venir", "sam. 2 janv. 2027 • 14h00", "Radès"),
        fx(13, 2, "ASM", "ST", null, null, "À venir", "sam. 2 janv. 2027 • 14h00", "La Marsa"),
        fx(13, 3, "OB", "CA", null, null, "À venir", "sam. 2 janv. 2027 • 14h00", "Béja"),
        fx(13, 4, "ESM", "PSSE", null, null, "À venir", "sam. 2 janv. 2027 • 14h00", "Métlaoui"),
        fx(13, 5, "JSO", "ESZ", null, null, "À venir", "dim. 3 janv. 2027 • 14h00", "Chedly Zouiten"),
        fx(13, 6, "CSHL", "ESHS", null, null, "À venir", "dim. 3 janv. 2027 • 14h00", "Hammam-Lif"),
        fx(13, 7, "ESS", "USBG", null, null, "À venir", "dim. 3 janv. 2027 • 14h00", "Sousse"),
        fx(13, 8, "CSS", "USMo", null, null, "À venir", "dim. 3 janv. 2027 • 14h00", "Sfax"),

        // JOURNÉE 14 (9 - 10 janv. 2027) — À venir (affiches vérifiées flashscore.fr)
        fx(14, 1, "USBG", "JSO", null, null, "À venir", "sam. 9 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(14, 2, "CAB", "ESS", null, null, "À venir", "sam. 9 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(14, 3, "CA", "CSS", null, null, "À venir", "sam. 9 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(14, 4, "ESZ", "ASM", null, null, "À venir", "sam. 9 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(14, 5, "ESHS", "OB", null, null, "À venir", "dim. 10 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(14, 6, "ESM", "USMo", null, null, "À venir", "dim. 10 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(14, 7, "PSSE", "EST", null, null, "À venir", "dim. 10 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(14, 8, "ST", "CSHL", null, null, "À venir", "dim. 10 janv. 2027 • Heure : $TO_CONFIRM"),

        // JOURNÉE 15 (16 - 17 janv. 2027) — À venir (affiches vérifiées flashscore.fr)
        fx(15, 1, "CSS", "ESHS", null, null, "À venir", "sam. 16 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(15, 2, "EST", "ESM", null, null, "À venir", "sam. 16 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(15, 3, "ESS", "PSSE", null, null, "À venir", "sam. 16 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(15, 4, "CSHL", "ESZ", null, null, "À venir", "sam. 16 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(15, 5, "JSO", "CAB", null, null, "À venir", "dim. 17 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(15, 6, "ASM", "USBG", null, null, "À venir", "dim. 17 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(15, 7, "USMo", "CA", null, null, "À venir", "dim. 17 janv. 2027 • Heure : $TO_CONFIRM"),
        fx(15, 8, "OB", "ST", null, null, "À venir", "dim. 17 janv. 2027 • Heure : $TO_CONFIRM"),
    )

    // Phase retour (J16 à J30) : miroir exact aller→retour de J1 à J15 (aucun score ni date fictive)
    private val secondLegFixtures: List<FixtureEntity> = firstLegFixtures.mapIndexed { _, leg1 ->
        val returnMw = leg1.matchweekNumber + 15
        val idx = leg1.id.substringAfter('_').toInt()
        val officialDate = returnLegDateRanges[returnMw]
        val kickoff = if (officialDate != null) {
            "$officialDate • Heure : $TO_CONFIRM"
        } else {
            "Date / heure : $TO_CONFIRM"
        }
        fx(
            mw = returnMw,
            idx = idx,
            homeCode = leg1.awayCode,
            awayCode = leg1.homeCode,
            homeScore = null,
            awayScore = null,
            statusLabel = "À venir",
            kickoffLabel = kickoff,
            stadiumName = TO_CONFIRM,
            summary = "Phase retour (miroir J${leg1.matchweekNumber}) • Détails : $TO_CONFIRM",
        )
    }

    val fixtures: List<FixtureEntity> = firstLegFixtures + secondLegFixtures

    val matchweeks: List<MatchweekEntity> = listOf(
        MatchweekEntity(1, "Journée 1", "22 - 23 août 2026", "TERMINEE", false),
        MatchweekEntity(2, "Journée 2", "29 - 30 août 2026", "TERMINEE", false),
        MatchweekEntity(3, "Journée 3", "5 - 6 sept. 2026 (rattrapages jusqu'au 3 nov.)", "TERMINEE", false),
        MatchweekEntity(4, "Journée 4", "12 - 20 sept. 2026", "TERMINEE", false),
        MatchweekEntity(5, "Journée 5", "10 - 11 oct. 2026", "TERMINEE", false),
        MatchweekEntity(6, "Journée 6", "17 - 29 oct. 2026", "TERMINEE", false),
        MatchweekEntity(7, "Journée 7", "23 - 25 oct. 2026", "TERMINEE", false),
        MatchweekEntity(8, "Journée 8", "20 - 22 nov. 2026", "TERMINEE", false),
        MatchweekEntity(9, "Journée 9", "28 nov. - 10 déc. 2026", "TERMINEE", false),
        MatchweekEntity(10, "Journée 10", "5 - 13 déc. 2026", "TERMINEE", false),
        MatchweekEntity(11, "Journée 11", "Décembre 2026 (OB-CSS le 24 déc.)", "TERMINEE", false),
        MatchweekEntity(12, "Journée 12", "25 - 27 déc. 2026", "TERMINEE", true),
        MatchweekEntity(13, "Journée 13", "2 - 3 janv. 2027 • 14h00", "A_VENIR", false),
        MatchweekEntity(14, "Journée 14", "9 - 10 janv. 2027", "A_VENIR", false),
        MatchweekEntity(15, "Journée 15", "16 - 17 janv. 2027", "A_VENIR", false),
    ) + (16..30).map { mw ->
        val dateRange = returnLegDateRanges[mw] ?: "Date officielle : $TO_CONFIRM"
        MatchweekEntity(mw, "Journée $mw", dateRange, "A_VENIR", false)
    }
}
