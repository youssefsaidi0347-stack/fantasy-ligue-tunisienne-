package com.example.data.local

import com.example.data.model.Position

/**
 * Mise à jour vérifiée de la base de données des joueurs — Ligue 1 tunisienne 2026-2027.
 *
 * Garanties :
 * - Aucun joueur existant supprimé (tous les 433 identifiants initiaux restent valides).
 * - Aucun prix officiel existant modifié.
 * - Aucun joueur fictif ou doublon ajouté.
 * - Statut de disponibilité renseigné uniquement lorsqu'il est vérifié (« Disponible », « Blessé », « Suspendu » ou « À vérifier »).
 */
object Verified2026RosterUpdates {

    const val STATUS_AVAILABLE = "Disponible"
    const val STATUS_INJURED = "Blessé"
    const val STATUS_SUSPENDED = "Suspendu"
    const val STATUS_VERIFY = "À vérifier"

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

    private fun newPlayer(
        id: String,
        name: String,
        club: String,
        clubCode: String,
        colorHex: Long,
        position: Position,
        priceMillions: Double,
        status: String,
        note: String,
        shirtNumber: Int? = null,
    ): PlayerEntity = PlayerEntity(
        id = id,
        name = name,
        shortName = shortDisplayName(name),
        club = club,
        clubCode = clubCode,
        clubColorHex = colorHex,
        position = position.name,
        priceTnd = m(priceMillions),
        fantasyPoints = null,
        lastWeekPoints = null,
        goals = null,
        assists = null,
        cleanSheets = null,
        yellowCards = null,
        verificationStatus = status,
        verificationNote = note,
        shirtNumber = shirtNumber,
    )

    data class RosterMetadataCorrection(
        val playerId: String,
        val club: String,
        val clubCode: String,
        val clubColorHex: Long,
        val position: String,
        val verificationStatus: String,
        val verificationNote: String,
    )

    /**
     * Corrections vérifiées sans modification d'ID ni de prix officiel.
     */
    val metadataCorrections: Map<String, RosterMetadataCorrection> = mapOf(
        // Raed Bouchniba : latéral droit confirmé à l'US Monastir (contrat juin 2028) — poste corrigé MID -> DEF
        "usmo_mid_03" to RosterMetadataCorrection(
            playerId = "usmo_mid_03",
            club = "US Monastir",
            clubCode = "USMo",
            clubColorHex = 0xFF1565C0,
            position = Position.DEF.name,
            verificationStatus = STATUS_AVAILABLE,
            verificationNote = "Vérifié 2026-2027 : latéral droit US Monastir (contrat juin 2028) • Poste corrigé MIL → DEF • Prix officiel conservé",
        ),
        // Zakaria El Ayeb : transféré du Stade Tunisien à l'ESS fin nov. 2026 (qualifiable janv. 2027)
        "st_mid_03" to RosterMetadataCorrection(
            playerId = "st_mid_03",
            club = "Étoile Sportive du Sahel",
            clubCode = "ESS",
            clubColorHex = 0xFFB71C1C,
            position = Position.MID.name,
            verificationStatus = STATUS_VERIFY,
            verificationNote = "Vérifié 2026-2027 : signé à l'ESS fin nov. 2026 (qualifiable janv. 2027) • Prix officiel conservé",
        ),
        // Ayman Ben Mohamed : résiliation de contrat avec l'US Monastir en nov. 2026
        "usmo_def_05" to RosterMetadataCorrection(
            playerId = "usmo_def_05",
            club = "US Monastir",
            clubCode = "USMo",
            clubColorHex = 0xFF1565C0,
            position = Position.DEF.name,
            verificationStatus = STATUS_VERIFY,
            verificationNote = "À vérifier : contrat résilié avec l'US Monastir en nov. 2026 (agent libre) • Conservé pour préserver les équipes",
        ),
        // Mokhtar Ifaoui : prêté à l'US Ben Guerdane par l'EST (contrat EST juin 2029)
        "usbg_gk_01" to RosterMetadataCorrection(
            playerId = "usbg_gk_01",
            club = "US Ben Guerdane",
            clubCode = "USBG",
            clubColorHex = 0xFFF9A825,
            position = Position.GK.name,
            verificationStatus = STATUS_AVAILABLE,
            verificationNote = "Vérifié 2026-2027 : prêté à l'US Ben Guerdane (sous contrat EST jusqu'en 2029) • Source : Flashscore / Mosaïque FM",
        ),
        // Florian Danho : toujours à l'EST mais cité dans les rumeurs de départ hivernal
        "est_fwd_02" to RosterMetadataCorrection(
            playerId = "est_fwd_02",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            clubColorHex = 0xFFD9A326,
            position = Position.FWD.name,
            verificationStatus = STATUS_VERIFY,
            verificationNote = "Rumeur de départ mercato hivernal janv. 2027 (à vérifier) • Prix officiel conservé",
        ),
        // Noms EST présentant une proximité orthographique avec des recrues officielles 2026-2027
        "est_mid_02" to RosterMetadataCorrection(
            playerId = "est_mid_02",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            clubColorHex = 0xFFD9A326,
            position = Position.MID.name,
            verificationStatus = STATUS_VERIFY,
            verificationNote = "À vérifier : orthographe proche de Khaireddine Meddaoui (prolongé jusqu'en juin 2029) • Prix officiel conservé",
        ),
        "est_mid_05" to RosterMetadataCorrection(
            playerId = "est_mid_05",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            clubColorHex = 0xFFD9A326,
            position = Position.MID.name,
            verificationStatus = STATUS_VERIFY,
            verificationNote = "À vérifier : distinct de Mohamed Belhadj Mahmoud (#20) • Prix officiel conservé",
        ),
        "est_fwd_01" to RosterMetadataCorrection(
            playerId = "est_fwd_01",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            clubColorHex = 0xFFD9A326,
            position = Position.FWD.name,
            verificationStatus = STATUS_VERIFY,
            verificationNote = "À vérifier : orthographe proche d'Imad Faraj (recrue été 2026) • Prix officiel conservé",
        ),
    )

    fun applyMetadataCorrection(player: PlayerEntity): PlayerEntity {
        val corr = metadataCorrections[player.id] ?: return player
        return player.copy(
            club = corr.club,
            clubCode = corr.clubCode,
            clubColorHex = corr.clubColorHex,
            position = corr.position,
            verificationStatus = corr.verificationStatus,
            verificationNote = corr.verificationNote,
        )
    }

    /**
     * 44 joueurs vérifiés ajoutés pour la saison 2026-2027 (0 doublon).
     */
    val addedPlayers: List<PlayerEntity> = listOf(
        // === EST — Espérance Sportive de Tunis (8) ===
        newPlayer(
            id = "est_def_06",
            name = "Adem Alilet",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            colorHex = 0xFFD9A326,
            position = Position.DEF,
            priceMillions = 7.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur central algérien, arrivé libre sept. 2026 (contrat juin 2028) • Source : TAP / e-s-tunis.com",
        ),
        newPlayer(
            id = "est_def_07",
            name = "Raed Chikhaoui",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            colorHex = 0xFFD9A326,
            position = Position.DEF,
            priceMillions = 5.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur central arrivé de l'US Monastir juil. 2026 (contrat juin 2029) • Source : La Presse",
        ),
        newPlayer(
            id = "est_def_08",
            name = "Nidhal Laifi",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            colorHex = 0xFFD9A326,
            position = Position.DEF,
            priceMillions = 5.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : latéral gauche (ex-Stade Tunisien) • Source : SofaScore / FotMob",
        ),
        newPlayer(
            id = "est_mid_07",
            name = "Abdramane Konaté",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            colorHex = 0xFFD9A326,
            position = Position.MID,
            priceMillions = 6.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu ivoirien (contrat juin 2028) • Source : FotMob / Wikipedia",
        ),
        newPlayer(
            id = "est_mid_08",
            name = "Mohamed Belhadj Mahmoud",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            colorHex = 0xFFD9A326,
            position = Position.MID,
            priceMillions = 7.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu défensif/central arrivé du FC Lugano juil. 2026 (contrat juin 2029) • Source : e-s-tunis.com",
            shirtNumber = 20,
        ),
        newPlayer(
            id = "est_fwd_07",
            name = "Youssef Becha",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            colorHex = 0xFFD9A326,
            position = Position.FWD,
            priceMillions = 6.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : ailier/offensif arrivé du CS Sfaxien juil. 2026 (contrat juin 2029) • Source : TAP / Gnet",
        ),
        newPlayer(
            id = "est_fwd_08",
            name = "Maël Fernandez Monyebe",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            colorHex = 0xFFD9A326,
            position = Position.FWD,
            priceMillions = 4.5,
            status = STATUS_VERIFY,
            note = "Recrue été 2026 (Gazelle FA, contrat juin 2030) • Statut à vérifier • Source : Wikipedia / ActuCameroun",
        ),
        newPlayer(
            id = "est_fwd_09",
            name = "Namory Keita",
            club = "Espérance Sportive de Tunis",
            clubCode = "EST",
            colorHex = 0xFFD9A326,
            position = Position.FWD,
            priceMillions = 4.0,
            status = STATUS_INJURED,
            note = "Blessé : rupture LCA à l'entraînement (nov. 2026) • Arrivé du RC Abidjan sept. 2026 • Source : Kapitalis",
        ),

        // === CA — Club Africain (5) ===
        newPlayer(
            id = "ca_def_06",
            name = "Mamadou Diatta",
            club = "Club Africain",
            clubCode = "CA",
            colorHex = 0xFFC62828,
            position = Position.DEF,
            priceMillions = 5.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur central sénégalais arrivé du Jaraaf août 2026 (contrat juin 2029) • Source : Mosaïque FM",
        ),
        newPlayer(
            id = "ca_def_07",
            name = "Ismaila Simpara",
            club = "Club Africain",
            clubCode = "CA",
            colorHex = 0xFFC62828,
            position = Position.DEF,
            priceMillions = 5.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur central malien (#36) arrivé du Stade Malien août 2026 (contrat juin 2028) • Source : La Presse",
            shirtNumber = 36,
        ),
        newPlayer(
            id = "ca_def_08",
            name = "Mohamed Amine Madani",
            club = "Club Africain",
            clubCode = "CA",
            colorHex = 0xFFC62828,
            position = Position.DEF,
            priceMillions = 6.0,
            status = STATUS_VERIFY,
            note = "Signé fin déc. 2026 (JS Kabylie, contrat juin 2028) • Qualification mercato hivernal janv. 2027 • Source : La Presse / TAP",
        ),
        newPlayer(
            id = "ca_mid_07",
            name = "Osama Elsharimi",
            club = "Club Africain",
            clubCode = "CA",
            colorHex = 0xFFC62828,
            position = Position.MID,
            priceMillions = 5.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu défensif libyen (#32) • Source : Wikipedia / SofaScore",
            shirtNumber = 32,
        ),
        newPlayer(
            id = "ca_fwd_07",
            name = "Taddeus Nkeng",
            club = "Club Africain",
            clubCode = "CA",
            colorHex = 0xFFC62828,
            position = Position.FWD,
            priceMillions = 6.5,
            status = STATUS_VERIFY,
            note = "Arrivé du Stade Malien août 2026 (contrat juin 2029) • Rumeurs de départ fin déc. 2026 • Source : Mosaïque FM / La Presse",
        ),

        // === ESS — Étoile Sportive du Sahel (2) ===
        newPlayer(
            id = "ess_mid_04",
            name = "Mohamed Sangaré",
            club = "Étoile Sportive du Sahel",
            clubCode = "ESS",
            colorHex = 0xFFB71C1C,
            position = Position.MID,
            priceMillions = 5.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu défensif libérien arrivé de Morecambe juil. 2026 (contrat 2 ans) • Source : TAP / Mosaïque FM",
        ),
        newPlayer(
            id = "ess_mid_05",
            name = "Oussama Abid",
            club = "Étoile Sportive du Sahel",
            clubCode = "ESS",
            colorHex = 0xFFB71C1C,
            position = Position.MID,
            priceMillions = 6.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu offensif revenu à l'ESS janv. 2026 • Source : etoiledusahel.com / Mosaïque FM",
        ),

        // === OB — Olympique Béja (4) ===
        newPlayer(
            id = "ob_mid_05",
            name = "Youssef Azib",
            club = "Olympique Béja",
            clubCode = "OB",
            colorHex = 0xFFAD1457,
            position = Position.MID,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : recrue été 2026 • Source : Kawarji",
        ),
        newPlayer(
            id = "ob_mid_06",
            name = "Fayed Ben Hassine",
            club = "Olympique Béja",
            clubCode = "OB",
            colorHex = 0xFFAD1457,
            position = Position.MID,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : effectif OB 2026-2027 • Source : Kawarji",
        ),
        newPlayer(
            id = "ob_fwd_06",
            name = "Mannoubi Haddad",
            club = "Olympique Béja",
            clubCode = "OB",
            colorHex = 0xFFAD1457,
            position = Position.FWD,
            priceMillions = 4.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : retour à l'OB sept. 2026 (contrat 2 ans) • Source : Mosaïque FM / Kawarji",
        ),
        newPlayer(
            id = "ob_fwd_07",
            name = "Max Ravel Djoumekou",
            club = "Olympique Béja",
            clubCode = "OB",
            colorHex = 0xFFAD1457,
            position = Position.FWD,
            priceMillions = 4.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : effectif OB 2026-2027 • Source : Kawarji",
        ),

        // === CAB — Club Athlétique Bizertin (8) ===
        newPlayer(
            id = "cab_def_06",
            name = "Heni Amamou",
            club = "Club Athlétique Bizertin",
            clubCode = "CAB",
            colorHex = 0xFFCFD8DC,
            position = Position.DEF,
            priceMillions = 4.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur central • Source : Kawarji / FootBoom",
        ),
        newPlayer(
            id = "cab_def_07",
            name = "Yassine Arfaoui",
            club = "Club Athlétique Bizertin",
            clubCode = "CAB",
            colorHex = 0xFFCFD8DC,
            position = Position.DEF,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : arrivé du Stade Tunisien été 2026 • Source : lalertefoot / Kawarji",
        ),
        newPlayer(
            id = "cab_def_08",
            name = "Farouk Bougatfa",
            club = "Club Athlétique Bizertin",
            clubCode = "CAB",
            colorHex = 0xFFCFD8DC,
            position = Position.DEF,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : effectif CAB 2026-2027 • Source : Kawarji / FootBoom",
        ),
        newPlayer(
            id = "cab_mid_06",
            name = "Alaeddine Dridi",
            club = "Club Athlétique Bizertin",
            clubCode = "CAB",
            colorHex = 0xFFCFD8DC,
            position = Position.MID,
            priceMillions = 4.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu • Source : Kawarji / FootBoom",
        ),
        newPlayer(
            id = "cab_mid_07",
            name = "Muhamed Lamine Traoré",
            club = "Club Athlétique Bizertin",
            clubCode = "CAB",
            colorHex = 0xFFCFD8DC,
            position = Position.MID,
            priceMillions = 4.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : arrivé de l'AS Douanes été 2026 • Source : lalertefoot / Kawarji",
        ),
        newPlayer(
            id = "cab_fwd_06",
            name = "Zied Berrima",
            club = "Club Athlétique Bizertin",
            clubCode = "CAB",
            colorHex = 0xFFCFD8DC,
            position = Position.FWD,
            priceMillions = 5.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : attaquant • Source : FootballDatabase / Kawarji",
        ),
        newPlayer(
            id = "cab_fwd_07",
            name = "Bilel Mejri",
            club = "Club Athlétique Bizertin",
            clubCode = "CAB",
            colorHex = 0xFFCFD8DC,
            position = Position.FWD,
            priceMillions = 5.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : ailier arrivé d'Al-Akhdar juil. 2026 • Source : Wikipedia / FotMob",
        ),
        newPlayer(
            id = "cab_fwd_08",
            name = "Sada Diallo",
            club = "Club Athlétique Bizertin",
            clubCode = "CAB",
            colorHex = 0xFFCFD8DC,
            position = Position.FWD,
            priceMillions = 4.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : attaquant arrivé de Sagrada Esperança été 2026 • Source : lalertefoot / Kawarji",
        ),

        // === ST — Stade Tunisien (2) ===
        newPlayer(
            id = "st_def_08",
            name = "Abdelaziz Kneni",
            club = "Stade Tunisien",
            clubCode = "ST",
            colorHex = 0xFF2E7D32,
            position = Position.DEF,
            priceMillions = 4.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur central arrivé de l'EST été 2026 • Source : AfricanManager",
        ),
        newPlayer(
            id = "st_def_09",
            name = "Wissem Chaouali",
            club = "Stade Tunisien",
            clubCode = "ST",
            colorHex = 0xFF2E7D32,
            position = Position.DEF,
            priceMillions = 4.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur arrivé d'Al-Ettifaq été 2026 • Source : AfricanManager",
        ),

        // === CSHL — CS Hammam-Lif (7 milieux complétés) ===
        newPlayer(
            id = "cshl_mid_02",
            name = "Habib Gherairi",
            club = "CS Hammam-Lif",
            clubCode = "CSHL",
            colorHex = 0xFF2E7D32,
            position = Position.MID,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu CSHL • Source : Kawarji",
        ),
        newPlayer(
            id = "cshl_mid_03",
            name = "Ahmed Ben Tiba",
            club = "CS Hammam-Lif",
            clubCode = "CSHL",
            colorHex = 0xFF2E7D32,
            position = Position.MID,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu CSHL • Source : Kawarji",
        ),
        newPlayer(
            id = "cshl_mid_04",
            name = "Aziz Boukoba",
            club = "CS Hammam-Lif",
            clubCode = "CSHL",
            colorHex = 0xFF2E7D32,
            position = Position.MID,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu CSHL • Source : Kawarji",
        ),
        newPlayer(
            id = "cshl_mid_05",
            name = "Wael Barhoumi",
            club = "CS Hammam-Lif",
            clubCode = "CSHL",
            colorHex = 0xFF2E7D32,
            position = Position.MID,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu CSHL • Source : Kawarji",
        ),
        newPlayer(
            id = "cshl_mid_06",
            name = "Mohamed Haroun Ben Ali",
            club = "CS Hammam-Lif",
            clubCode = "CSHL",
            colorHex = 0xFF2E7D32,
            position = Position.MID,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu CSHL • Source : Kawarji",
        ),
        newPlayer(
            id = "cshl_mid_07",
            name = "Mohamed Aziz Yaakoubi",
            club = "CS Hammam-Lif",
            clubCode = "CSHL",
            colorHex = 0xFF2E7D32,
            position = Position.MID,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu CSHL • Source : Kawarji",
        ),
        newPlayer(
            id = "cshl_mid_08",
            name = "Rabii Karouia",
            club = "CS Hammam-Lif",
            clubCode = "CSHL",
            colorHex = 0xFF2E7D32,
            position = Position.MID,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu CSHL • Source : Kawarji",
        ),

        // === USBG — US Ben Guerdane (3) ===
        newPlayer(
            id = "usbg_def_06",
            name = "Achraf Bouraoui",
            club = "US Ben Guerdane",
            clubCode = "USBG",
            colorHex = 0xFFF9A825,
            position = Position.DEF,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur (contrat 3 ans) • Source : Mosaïque FM",
        ),
        newPlayer(
            id = "usbg_def_07",
            name = "Islem Tej",
            club = "US Ben Guerdane",
            clubCode = "USBG",
            colorHex = 0xFFF9A825,
            position = Position.DEF,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur arrivé été 2026 • Source : Mosaïque FM",
        ),
        newPlayer(
            id = "usbg_mid_13",
            name = "Mohamed Cherif Camara",
            club = "US Ben Guerdane",
            clubCode = "USBG",
            colorHex = 0xFFF9A825,
            position = Position.MID,
            priceMillions = 4.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : milieu arrivé de la JS Kairouan été 2026 • Source : Mosaïque FM / BeSoccer",
        ),

        // === ESZ — ES Zarzis (1) ===
        newPlayer(
            id = "esz_fwd_08",
            name = "Obeidi Hamdi",
            club = "ES Zarzis",
            clubCode = "ESZ",
            colorHex = 0xFFD32F2F,
            position = Position.FWD,
            priceMillions = 4.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : recrue été 2026 (ex-Olympique Akbou) • Source : lalertefoot",
        ),

        // === ASM — AS Marsa (1) ===
        newPlayer(
            id = "asm_def_10",
            name = "Lehi Uriel Dipama",
            club = "AS Marsa",
            clubCode = "ASM",
            colorHex = 0xFFF9A825,
            position = Position.DEF,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur ivoirien arrivé été 2026 • Source : asmarsa.tn / Kawarji",
        ),

        // === ESM — ES Métlaoui (1) ===
        newPlayer(
            id = "esm_def_11",
            name = "Mohamed Amine Dinari",
            club = "ES Métlaoui",
            clubCode = "ESM",
            colorHex = 0xFFFBC02D,
            position = Position.DEF,
            priceMillions = 3.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : défenseur arrivé sept. 2026 • Source : BeSoccer / AiScore",
        ),

        // === JSO — Jeunesse Sportive d'El Omrane (2) ===
        newPlayer(
            id = "jso_gk_04",
            name = "Chahine Houas",
            club = "Jeunesse Sportive d'El Omrane",
            clubCode = "JSO",
            colorHex = 0xFF00838F,
            position = Position.GK,
            priceMillions = 2.5,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : gardien recruté août 2026 (contrat 5 ans) • Source : Mosaïque FM",
        ),
        newPlayer(
            id = "jso_def_14",
            name = "Saber Ben Messaoud",
            club = "Jeunesse Sportive d'El Omrane",
            clubCode = "JSO",
            colorHex = 0xFF00838F,
            position = Position.DEF,
            priceMillions = 3.0,
            status = STATUS_AVAILABLE,
            note = "Vérifié 2026-2027 : latéral arrivé de l'AS Ariana sept. 2026 • Source : BeSoccer",
        ),
    )
}
