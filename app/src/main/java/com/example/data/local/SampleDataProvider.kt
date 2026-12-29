package com.example.data.local

import com.example.data.model.BudgetFormatter
import com.example.data.model.Formation
import com.example.data.model.Position

/**
 * Base des 16 clubs officiels et des 433 joueurs (192 initiaux + 241 ajoutés).
 * - Aucun joueur fictif ajouté.
 * - Prix fantasy officiels fixes en TND selon le poste et le profil (réservés à l'administrateur) :
 *   • Gardiens   : 2M (remplaçant), 3-4M (bon), 5-6M (excellent), 7-8M (superstar)
 *   • Défenseurs : 2-3M (moyen), 4-5M (bon), 6-7M (excellent), 8-9M (superstar / offensif)
 *   • Milieux    : 3-4M (moyen), 5-6M (bon), 7-8M (excellent), 9-10M (superstar)
 *   • Attaquants : 3-4M (moyen), 5-6M (bon), 7-9M (excellent), 10-12M (superstar)
 * - Statistiques et points de match restent « À vérifier » (non inventés).
 */
object SampleDataProvider {

    const val VERIFY_LABEL = "À vérifier"

    val allClubEntities: List<ClubEntity> = listOf(
        // 8 clubs existants (192 joueurs fournis)
        ClubEntity("EST", "Espérance Sportive de Tunis", "EST", 0xFFD9A326, 0xFFC62828, null, true, "20 joueurs enregistrés • logo officiel inclus", 1),
        ClubEntity("CA", "Club Africain", "CA", 0xFFC62828, 0xFFF5F5F5, null, true, "20 joueurs enregistrés • logo officiel inclus", 2),
        ClubEntity("ESS", "Étoile Sportive du Sahel", "ESS", 0xFFB71C1C, 0xFFF5F5F5, null, true, "21 joueurs enregistrés • logo officiel inclus", 3),
        ClubEntity("OB", "Olympique Béja", "OB", 0xFFAD1457, 0xFFF5F5F5, null, true, "17 joueurs enregistrés • logo officiel inclus", 4),
        ClubEntity("CAB", "Club Athlétique Bizertin", "CAB", 0xFFF9A825, 0xFF1E242B, null, true, "17 joueurs enregistrés • logo officiel inclus", 5),
        ClubEntity("ST", "Stade Tunisien", "ST", 0xFF2E7D32, 0xFFC62828, null, true, "29 joueurs enregistrés • logo officiel inclus", 6),
        ClubEntity("CSS", "Club Sportif Sfaxien", "CSS", 0xFF263238, 0xFFF5F5F5, null, true, "31 joueurs enregistrés • logo officiel inclus", 7),
        ClubEntity("JSO", "Jeunesse Sportive d'El Omrane", "JSO", 0xFF00838F, 0xFFF5F5F5, null, true, "37 joueurs enregistrés • logo officiel inclus", 8),
        // 8 clubs ajoutés (241 joueurs uniques intégrés • logos officiels inclus)
        ClubEntity("USMo", "US Monastir", "USMo", 0xFF1565C0, 0xFFF5F5F5, null, true, "32 joueurs enregistrés • logo officiel inclus", 9),
        ClubEntity("USBG", "US Ben Guerdane", "USBG", 0xFFF9A825, 0xFF1E242B, null, true, "21 joueurs enregistrés • 2 doublons résolus vers ESHS", 10),
        ClubEntity("ESZ", "ES Zarzis", "ESZ", 0xFFD32F2F, 0xFFFBC02D, null, true, "30 joueurs enregistrés • logo officiel inclus", 11),
        ClubEntity("ESM", "ES Métlaoui", "ESM", 0xFFFBC02D, 0xFFD32F2F, null, true, "35 joueurs enregistrés • logo officiel inclus", 12),
        ClubEntity("ASM", "AS Marsa", "ASM", 0xFFF9A825, 0xFF2E7D32, null, true, "30 joueurs enregistrés • complété d'après sources 2025-2026", 13),
        ClubEntity("CSHL", "CS Hammam-Lif", "CSHL", 0xFF2E7D32, 0xFFF5F5F5, null, false, "21 joueurs • effectif milieu à compléter (À vérifier)", 14),
        ClubEntity("ESHS", "ES Hammam-Sousse", "ESHS", 0xFFFBC02D, 0xFF1E242B, null, true, "36 joueurs enregistrés • logo officiel inclus", 15),
        ClubEntity("PSSE", "PS Sakiet Eddaïer", "PSSE", 0xFF1E88E5, 0xFFF5F5F5, null, true, "36 joueurs enregistrés • logo officiel inclus", 16),
    )

    val clubs: List<String> = allClubEntities.map { it.name }

    private fun m(millions: Double): Long = (millions * 1_000_000.0).toLong()

    private fun shortDisplayName(fullName: String): String {
        val parts = fullName.trim().split(Regex("\\s+"))
        return when {
            parts.size <= 1 -> fullName
            parts.size >= 3 && parts[parts.size - 2].lowercase() in setOf("ben", "el", "aït", "ait", "abdel", "dia") ->
                "${parts[parts.size - 2]} ${parts.last()}"
            else -> parts.last()
        }
    }

    internal fun buildClubPlayers(
        clubName: String,
        clubCode: String,
        colorHex: Long,
        prefix: String,
        gks: List<Pair<String, Double>>,
        defs: List<Pair<String, Double>>,
        mids: List<Pair<String, Double>>,
        fwds: List<Pair<String, Double>>,
        notesByName: Map<String, String> = emptyMap(),
    ): List<PlayerEntity> {
        fun makeList(entries: List<Pair<String, Double>>, pos: Position): List<PlayerEntity> =
            entries.mapIndexed { idx, (name, priceMillions) ->
                val note = notesByName[name] ?: "Prix officiel fixe • Stats à vérifier"
                PlayerEntity(
                    id = "${prefix}_${pos.name.lowercase()}_${(idx + 1).toString().padStart(2, '0')}",
                    name = name,
                    shortName = shortDisplayName(name),
                    club = clubName,
                    clubCode = clubCode,
                    clubColorHex = colorHex,
                    position = pos.name,
                    priceTnd = m(priceMillions),
                    fantasyPoints = null,
                    lastWeekPoints = null,
                    goals = null,
                    assists = null,
                    cleanSheets = null,
                    yellowCards = null,
                    verificationStatus = VERIFY_LABEL,
                    verificationNote = note,
                    shirtNumber = null,
                )
            }
        return makeList(gks, Position.GK) +
            makeList(defs, Position.DEF) +
            makeList(mids, Position.MID) +
            makeList(fwds, Position.FWD)
    }

    val players: List<PlayerEntity> =
        // 1. Espérance Sportive de Tunis (20)
        buildClubPlayers(
            clubName = "Espérance Sportive de Tunis",
            clubCode = "EST",
            colorHex = 0xFFD9A326,
            prefix = "est",
            gks = listOf(
                "Amenallah Memmiche" to 7.5,  // Superstar
                "Bechir Ben Saïd" to 6.0,     // Excellent
                "Montassar Essid" to 2.0,     // Remplaçant
            ),
            defs = listOf(
                "Mohamed Ben Ali" to 7.0,     // Excellent latéral offensif
                "Ilyes Larar" to 4.0,         // Bon
                "Marouane Sahraoui" to 6.0,   // Excellent
                "Hamza Jelassi" to 6.5,       // Excellent
                "Mohamed Dräger" to 8.0,      // Superstar latéral offensif
            ),
            mids = listOf(
                "Hamza Rafia" to 9.0,         // Superstar
                "Khaïri M'dawi" to 4.0,       // Moyen
                "Khalil Ghanichi" to 5.0,     // Bon
                "Jesús Castillo" to 7.5,      // Excellent
                "Moez Hadj Ali" to 6.0,       // Bon
                "Chiheb Jebali" to 7.0,       // Excellent
            ),
            fwds = listOf(
                "Imed Ferjani" to 4.0,        // Moyen
                "Florian Danho" to 7.5,       // Excellent
                "Lucas Ribeiro" to 8.5,       // Excellent
                "Youcef Belaïli" to 11.5,     // Superstar
                "Achref Jabri" to 6.0,        // Bon
                "Hazem Mestouri" to 7.0,      // Excellent
            ),
        ) +
            // 2. Club Africain (20)
            buildClubPlayers(
                clubName = "Club Africain",
                clubCode = "CA",
                colorHex = 0xFFC62828,
                prefix = "ca",
                gks = listOf(
                    "Moez Chamakh" to 3.5,    // Bon
                    "Ghaith Yefreni" to 5.5,  // Excellent
                    "Malek Saada" to 2.0,     // Remplaçant
                ),
                defs = listOf(
                    "Ghassen Mahersi" to 4.0, // Bon
                    "Yassine Bouabid" to 6.0, // Excellent
                    "Ammar Abdlhak" to 3.0,   // Moyen
                    "Ghaith Zaalouni" to 5.5, // Bon latéral offensif
                    "Houssem Ben Ali" to 6.5, // Excellent latéral offensif
                ),
                mids = listOf(
                    "Alain Kanté" to 5.5,     // Bon
                    "Mohamed Sadek" to 4.0,   // Moyen
                    "Bassem Srarfi" to 7.5,   // Excellent
                    "Haykel Chikhaoui" to 7.0,// Excellent
                    "Saidou Khan" to 5.5,     // Bon
                    "Mootez Zaddem" to 6.0,   // Bon
                ),
                fwds = listOf(
                    "Hamza Khadraoui" to 5.5, // Bon
                    "Oussema Bouguerra" to 7.5,// Excellent
                    "Philippe Kinzumbi" to 7.0,// Excellent
                    "Bilel Aït Malek" to 6.0, // Bon
                    "Aymen Harzi" to 6.5,     // Excellent / bon+
                    "Sadok Kadida" to 4.0,    // Moyen
                ),
                notesByName = mapOf(
                    "Alain Kanté" to "À vérifier : nom également présent dans la liste du CA Bizertin • Prix estimé",
                ),
            ) +
            // 3. Étoile Sportive du Sahel (21)
            buildClubPlayers(
                clubName = "Étoile Sportive du Sahel",
                clubCode = "ESS",
                colorHex = 0xFFB71C1C,
                prefix = "ess",
                gks = listOf(
                    "Khaled Youssef" to 3.0,  // Bon
                    "Sabri Ben Hessen" to 5.0,// Excellent
                    "Raed Gazzeh" to 4.0,     // Bon
                    "Mohamed Landolsi" to 2.0,// Remplaçant
                ),
                defs = listOf(
                    "Wajdi Kechrida" to 6.5,  // Excellent latéral offensif
                    "Mohamed Bouzaabia" to 3.5,// Bon-
                    "Philippe Lanquetin" to 4.0,// Bon
                    "Najeh Ferjani" to 3.0,   // Moyen
                    "Babacar Diarra" to 4.5,  // Bon
                    "Azmi Ghouma" to 5.5,     // Bon latéral offensif
                    "Houssem Dagdoug" to 6.0, // Excellent latéral offensif
                ),
                mids = listOf(
                    "Ambrose Ochigbo" to 5.0, // Bon
                    "Abdallah Amri" to 6.0,   // Bon
                    "Ousmane Diakhate" to 5.5,// Bon
                ),
                fwds = listOf(
                    "Achref Ben Dhiaf" to 4.0,// Moyen
                    "Mohamed Chaabani" to 3.5,// Moyen
                    "Ayoub Fajari" to 4.0,    // Moyen
                    "Nizar Smichi" to 5.0,    // Bon
                    "Sunday Megwo" to 5.5,    // Bon
                    "Kingsley Eduwo" to 7.5,  // Excellent
                    "Moussa Senghor" to 5.0,  // Bon
                ),
            ) +
            // 4. Olympique Béja (17)
            buildClubPlayers(
                clubName = "Olympique Béja",
                clubCode = "OB",
                colorHex = 0xFFAD1457,
                prefix = "ob",
                gks = listOf(
                    "Hamdi Chairet" to 3.5,   // Bon
                    "Chaheen Samawi" to 2.0,  // Remplaçant
                    "Ahmed Fattnassi" to 2.0, // Remplaçant
                ),
                defs = listOf(
                    "Nassim Hosni" to 3.0,    // Moyen
                    "Mahrez Ben Rajeh" to 4.0,// Bon
                    "Islam Chelghoumi" to 3.0,// Moyen
                    "Hamza Mabrouk" to 2.5,   // Moyen
                    "Mohamed Marzouki" to 2.5,// Moyen
                ),
                mids = listOf(
                    "Majd Hadhli" to 3.5,     // Moyen
                    "Rabie Hamri" to 4.0,     // Moyen
                    "Mohamed Nefzi" to 3.5,   // Moyen
                    "Alfa Sidibé" to 4.0,     // Moyen
                ),
                fwds = listOf(
                    "Mohamed Hedi Haddouchi" to 4.0,// Moyen
                    "Hussein Gafsi" to 3.5,   // Moyen
                    "Obeid Mekni" to 4.0,     // Moyen
                    "Bachir Hosni" to 3.0,    // Moyen
                    "Oussama Sayari" to 3.5,  // Moyen
                ),
            ) +
            // 5. Club Athlétique Bizertin (17)
            buildClubPlayers(
                clubName = "Club Athlétique Bizertin",
                clubCode = "CAB",
                colorHex = 0xFFCFD8DC,
                prefix = "cab",
                gks = listOf(
                    "Kais Amdouni" to 4.0,    // Bon
                    "Achref Krir" to 3.5,     // Bon
                ),
                defs = listOf(
                    "Rayen Rahimi" to 3.5,    // Moyen/Bon
                    "Abdo Sidi" to 3.0,       // Moyen
                    "Yasser Mechirgui" to 3.0,// Moyen
                    "Firas Akermi" to 4.0,    // Bon
                    "Malek Dokkali" to 3.0,   // Moyen
                ),
                mids = listOf(
                    "Achref Ferchichi" to 3.5,// Moyen
                    "Rayen Mechirgui" to 3.5, // Moyen
                    "Alain Kanté" to 5.0,     // Bon
                    "Ibrahim Sissoko" to 4.0, // Moyen
                    "Iyed Madani" to 4.0,     // Moyen
                ),
                fwds = listOf(
                    "Khalil Balbouz" to 5.0,  // Bon
                    "Ahmed Omri" to 4.0,      // Moyen
                    "Moumar Diop" to 5.0,     // Bon
                    "Youssef Fellahi" to 3.5, // Moyen
                    "Zied Alaoui" to 3.5,     // Moyen
                ),
                notesByName = mapOf(
                    "Alain Kanté" to "À vérifier : nom également présent dans la liste du Club Africain • Prix estimé",
                ),
            ) +
            // 6. Stade Tunisien (29)
            buildClubPlayers(
                clubName = "Stade Tunisien",
                clubCode = "ST",
                colorHex = 0xFF2E7D32,
                prefix = "st",
                gks = listOf(
                    "Mehdi Ben Mrad" to 2.0,  // Remplaçant
                    "Atef Dkhili" to 5.0,     // Excellent
                    "Noureddine Farhati" to 4.0,// Bon
                ),
                defs = listOf(
                    "Aziz Saihi" to 4.0,      // Bon
                    "Chamseddine Jrid" to 2.5,// Moyen
                    "Mounir Jelassi" to 4.0,  // Bon
                    "Rayed Derbali" to 3.0,   // Moyen
                    "Skander Sghaier" to 4.5, // Bon
                    "Hedi Khalfa" to 5.5,     // Bon latéral offensif
                    "Hassine Refai" to 3.0,   // Moyen
                ),
                mids = listOf(
                    "Papa Diop" to 5.0,       // Bon
                    "Youssef Saafi" to 4.0,   // Moyen
                    "Zakaria El Ayeb" to 5.0, // Bon
                    "Salifou Tapsoba" to 4.5, // Bon
                    "Moncef Gharbi" to 4.0,   // Moyen
                    "Boubacar Camara" to 4.0, // Moyen
                    "Mohamed Amine Khemissi" to 3.5,// Moyen
                    "Baraket Hmidi" to 4.0,   // Moyen
                    "Yusuf Touré" to 5.0,     // Bon
                    "Mame Thioune" to 4.5,    // Bon
                    "Youssouf Oumarou" to 6.0,// Bon
                ),
                fwds = listOf(
                    "Amadou Dia N'Diaye" to 5.5,// Bon
                    "Fakhreddine Ben Youssef" to 7.0,// Excellent
                    "Abderrahman Hanchi" to 3.5,// Moyen
                    "Amine Haboubi" to 5.0,   // Bon
                    "Malek Chouikh" to 3.5,   // Moyen
                    "Youssef Dhaflaoui" to 3.5,// Moyen
                    "Riad Ouafi" to 3.0,      // Moyen
                    "Bienvenu Vigninou" to 4.0,// Moyen
                ),
                notesByName = mapOf(
                    "Rayed Derbali" to "À vérifier : orthographe proche de Rayen Derbali (CS Sfaxien) • Prix estimé",
                ),
            ) +
            // 7. Club Sportif Sfaxien (31)
            buildClubPlayers(
                clubName = "Club Sportif Sfaxien",
                clubCode = "CSS",
                colorHex = 0xFF37474F,
                prefix = "css",
                gks = listOf(
                    "Aymen Dahmen" to 8.0,    // Superstar
                    "Mohamed Hedi Gaaloul" to 3.5,// Bon
                    "Mohamed Ali Jamiaa" to 2.0,// Remplaçant
                    "Abdessalem Hallaoui" to 4.0,// Bon
                ),
                defs = listOf(
                    "Ali Maaloul" to 8.5,     // Superstar latéral offensif
                    "Hamza Mathlouthi" to 7.0,// Excellent
                    "Youssef Habchia" to 4.0, // Bon
                    "Kévin Mondeko" to 6.0,   // Excellent
                    "Rayen Derbali" to 3.0,   // Moyen
                    "Mohamed Salah Mhadhebi" to 5.0,// Bon
                    "Mohamed Amine Ben Ali" to 3.0,// Moyen
                    "Hichem Baccar" to 6.5,   // Excellent latéral offensif
                    "Abdessalem Akid" to 3.0, // Moyen
                ),
                mids = listOf(
                    "Mohamed Trabelsi" to 5.0,// Bon
                    "Jacques Mbé" to 6.0,     // Bon
                    "Travis Mutyaba" to 7.0,  // Excellent
                    "Ghaith Sghaier" to 4.0,  // Moyen
                    "Hasamadou Ouédraogo" to 5.0,// Bon
                    "Louay Trayi" to 3.5,     // Moyen
                    "Hakim Mutebi" to 4.5,    // Moyen/Bon
                    "Mohamed Amine Ben Ncir" to 3.5,// Moyen
                    "Rayan Chaabane" to 3.0,  // Moyen
                    "Mohamed Absi" to 3.5,    // Moyen
                ),
                fwds = listOf(
                    "Iyed Belwafi" to 4.0,    // Moyen
                    "Emmanuel Ogbole" to 5.5, // Bon
                    "Walid Dhouib" to 3.5,    // Moyen
                    "Mohamed Mehdi Kachouri" to 3.5,// Moyen
                    "Bouara Diarra" to 4.0,   // Moyen
                    "Josna Epifani Loulendo" to 4.0,// Moyen
                    "Mohamed Amine Aidi" to 3.5,// Moyen
                    "Noomen Rahmani" to 3.0,  // Moyen
                ),
                notesByName = mapOf(
                    "Rayen Derbali" to "À vérifier : orthographe proche de Rayed Derbali (Stade Tunisien) • Prix estimé",
                ),
            ) +
            // 8. Jeunesse Sportive d'El Omrane (37)
            buildClubPlayers(
                clubName = "Jeunesse Sportive d'El Omrane",
                clubCode = "JSO",
                colorHex = 0xFF00838F,
                prefix = "jso",
                gks = listOf(
                    "Wassim Karoui" to 3.0,   // Bon
                    "Seif Nahdi" to 2.0,      // Remplaçant
                    "Oussema Hanzouli" to 2.0,// Remplaçant
                ),
                defs = listOf(
                    "Kabil Othmani" to 2.5,   // Moyen
                    "Samer Marouani" to 2.0,  // Moyen
                    "Moustapha Souissi" to 3.0,// Moyen
                    "Chigozie Eruchukwu" to 3.5,// Moyen/Bon
                    "Sami Hammami" to 3.0,    // Moyen
                    "Omar Zouaghi" to 2.5,    // Moyen
                    "Bilel Mgannem" to 2.0,   // Moyen
                    "Haroune Kouki" to 2.5,   // Moyen
                    "Yassine Mizouni" to 3.0, // Moyen
                    "Youssef Dakhlaoui" to 2.0,// Moyen
                    "Aziz Gharbi" to 2.5,     // Moyen
                    "Mohamed Bayram Grami" to 2.0,// Moyen
                    "Elyes Mejri" to 2.5,     // Moyen
                ),
                mids = listOf(
                    "Aly Casmir Chinonso" to 4.0,// Moyen
                    "Souhaieb Abdelli" to 3.5,// Moyen
                    "Anouar Jouini" to 3.5,   // Moyen
                    "Ghaith Ben Hamida" to 3.0,// Moyen
                    "Firas Mahdouani" to 3.0, // Moyen
                    "Mohamed Amine Ben Amor" to 5.5,// Bon (profil expérimenté)
                    "Yassine Nahdi" to 3.0,   // Moyen
                    "Ahmed Aziz Abdouli" to 3.0,// Moyen
                    "Ghaith Ben Hassine" to 3.0,// Moyen
                    "Iheb Ben Rejeb" to 3.0,  // Moyen
                    "Saber Hammami" to 3.5,   // Moyen
                    "Asta Aly Konaté" to 4.0, // Moyen
                ),
                fwds = listOf(
                    "Bilel Touati" to 4.0,    // Moyen
                    "Ouday Belhaj" to 3.5,    // Moyen
                    "Chiheb Zoughlami" to 5.0,// Bon
                    "Lionel Mondesir" to 4.0, // Moyen
                    "Malek Jammel" to 3.0,    // Moyen
                    "Mohamed Askri" to 3.0,   // Moyen
                    "Hosni Guezmir" to 3.5,   // Moyen
                    "Safwen Bejaoui" to 3.0,  // Moyen
                    "Achref Matoussi" to 3.0, // Moyen
                ),
            ) +
            AdditionalClubsPlayers.players

    val defaultUserTeam = UserTeamEntity(
        id = 1,
        teamName = "Mon Équipe Fantasy",
        managerName = "Entraîneur",
        budgetTotalTnd = BudgetFormatter.TOTAL_BUDGET_TND,
        formationName = Formation.F_433.name,
        captainPlayerId = "est_fwd_04", // Youcef Belaïli (11.5M)
        viceCaptainPlayerId = "est_mid_01", // Hamza Rafia (9.0M)
        freeTransfersRemaining = 3,
        updatedAt = System.currentTimeMillis(),
    )

    // 15-player squad total = 94 000 000 TND (6 000 000 TND restant sur 100 000 000 TND)
    // GK:  7.5 + 3.5 = 11.0M
    // DEF: 7.0 + 8.5 + 6.5 + 5.5 + 3.0 = 30.5M
    // MID: 9.0 + 7.5 + 5.0 + 3.5 + 3.5 = 28.5M
    // FWD: 11.5 + 7.0 + 5.5 = 24.0M
    val defaultTeamMembers = listOf(
        // Starters (11) for 4-3-3: 1 GK, 4 DEF, 3 MID, 3 FWD
        TeamMemberEntity("est_gk_01", true, 0),   // Amenallah Memmiche (7.5M)
        TeamMemberEntity("usmo_def_01", true, 1), // Mahmoud Ghorbel (6.5M, USMo)
        TeamMemberEntity("css_def_01", true, 2),  // Ali Maaloul (8.5M)
        TeamMemberEntity("ess_def_01", true, 3),  // Wajdi Kechrida (6.5M)
        TeamMemberEntity("ca_def_04", true, 4),   // Ghaith Zaalouni (5.5M)
        TeamMemberEntity("est_mid_01", true, 5),  // Hamza Rafia (9.0M)
        TeamMemberEntity("ca_mid_03", true, 6),   // Bassem Srarfi (7.5M)
        TeamMemberEntity("st_mid_03", true, 7),   // Zakaria El Ayeb (5.0M)
        TeamMemberEntity("est_fwd_04", true, 8),  // Youcef Belaïli (11.5M) - C
        TeamMemberEntity("st_fwd_02", true, 9),   // Fakhreddine Ben Youssef (7.0M)
        TeamMemberEntity("ca_fwd_01", true, 10),  // Hamza Khadraoui (5.5M)
        // Bench (4): 1 GK, 1 DEF, 2 MID
        TeamMemberEntity("cab_gk_02", false, 11), // Achref Krir (3.5M)
        TeamMemberEntity("ob_def_01", false, 12), // Nassim Hosni (3.0M)
        TeamMemberEntity("cab_mid_01", false, 13),// Achref Ferchichi (3.5M)
        TeamMemberEntity("jso_mid_02", false, 14),// Souhaieb Abdelli (3.5M)
    )

    val matchweeks: List<MatchweekEntity> = Season2026Fixtures.matchweeks

    val fixtures: List<FixtureEntity> = Season2026Fixtures.fixtures

    val leaderboardEntries = listOf(
        LeaderboardEntryEntity("lb_user", 1, 1, 1, "Mon Équipe Fantasy", "Entraîneur", "Ligue Tunisienne", 0, 0, true),
    )

    val officialPricesById: Map<String, Long?> by lazy {
        players.associate { it.id to it.priceTnd }
    }

    fun officialPriceFor(playerId: String): Long? = officialPricesById[playerId]
}
