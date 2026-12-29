package com.example.news

import java.text.Normalizer

enum class NewsCategory(val labelFr: String) {
    ALL("TOUT"),
    PLAYERS("JOUEURS"),
    CLUBS("CLUBS"),
    TRANSFERS("TRANSFERTS"),
    INJURIES("BLESSURES"),
    BREAKING("BREAKING NEWS"),
}

enum class NewsVerificationStatus(val labelFr: String) {
    CONFIRMED("OFFICIEL / CONFIRMÉ"),
    RUMOR("RUMEUR"),
    PRESS("SOURCE PRESSE"),
}

data class NewsArticle(
    val id: String,
    val title: String,
    val description: String,
    val sourceName: String,
    val sourceUrl: String,
    val imageUrl: String?,
    val publishedAtMillis: Long,
    val category: NewsCategory,
    val verificationStatus: NewsVerificationStatus,
    val isBreaking: Boolean,
    val clubCode: String? = null,
)

object NewsClassifier {

    private fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
    }

    private val clubMatchers: List<Pair<String, List<String>>> = listOf(
        "CAB" to listOf("ca bizertin", "bizertin", "bizerte", "cab "),
        "EST" to listOf("esperance", "taraji", "est "),
        "CA" to listOf("club africain", "ca "),
        "ESS" to listOf("etoile du sahel", "etoile sportive du sahel", "ess "),
        "CSS" to listOf("club sportif sfaxien", "cs sfaxien", "sfaxien", "css "),
        "ST" to listOf("stade tunisien"),
        "USMO" to listOf("us monastir", "monastir", "usmo"),
        "OB" to listOf("olympique de beja", "olympique beja", "beja"),
        "USBG" to listOf("ben guerdane", "usbg"),
        "ESZ" to listOf("zarzis", "esz "),
        "ESM" to listOf("metlaoui", "esm "),
        "ASM" to listOf("as marsa", "la marsa", "avenir sportif de la marsa"),
        "CSHL" to listOf("hammam-lif", "hammam lif", "cshl"),
        "ESHS" to listOf("hammam-sousse", "hammam sousse", "eshs"),
        "JSO" to listOf("omrane", "js omrane", "jso "),
        "PSSE" to listOf("soliman", "as soliman", "psse"),
    )

    private val footballKeywords = listOf(
        "ligue 1", "ligue1", "ftf", "championnat de tunisie", "supercoupe",
        "coupe de tunisie", "football", "mercato", "transfert", "entraineur",
        "blessure", "suspension", "arbitrage", "derby", "journee", "buteur",
        "contrat", "prolongation", "esperance", "club africain", "etoile du sahel",
        "cs sfaxien", "stade tunisien", "us monastir", "ca bizertin", "ben guerdane",
        "es zarzis", "es metlaoui", "olympique de beja", "as marsa", "js omrane",
        "as soliman", "hammam-lif", "hammam-sousse", "caf", "ligue des champions",
    )

    private val injuryKeywords = listOf(
        "blessure", "blesse", "forfait", "absent", "indisponible", "operation",
        "chirurgie", "reeducation", "suspendu", "suspension", "carton rouge",
        "sanction", "infirmerie", "incertain", "disponibilite", "entorse",
        "dechirure", "ligament",
    )

    private val transferKeywords = listOf(
        "mercato", "transfert", "recrutement", "recrue", "signature", "signe",
        "contrat", "prolongation", "prolonge", "pret", "depart", "arrivee",
        "resiliation", "resilie", "courtise", "cible", "libre", "renfort",
    )

    private val playerKeywords = listOf(
        "joueur", "attaquant", "milieu", "defenseur", "gardien", "buteur",
        "capitaine", "entrainement", "convocation", "convoque", "selection",
        "groupe", "liste", "reprise",
    )

    private val confirmedKeywords = listOf(
        "officiel", "officiellement", "communique", "ftf", "confirme",
        "annonce", "signe", "prolonge", "nomme", "designe", "suspendu",
        "sanction", "resultat", "vainqueur", "s'impose", "match nul", "fixe",
        "devoile", "termine", "qualifie",
    )

    private val rumorKeywords = listOf(
        "rumeur", "piste", "courtise", "interesserait", "pourrait",
        "vers un", "approches", "pourparlers", "selon des sources",
        "en discussion", "souhaiterait", "envisage", "possible",
    )

    private val breakingKeywords = listOf(
        "urgent", "breaking", "officiel :", "limoge", "demission",
        "rupture", "grave blessure", "forfait", "sanction", "exclu",
        "supercoupe", "derby", "crise", "suspendu",
    )

    fun isRelevantToTunisianFootball(title: String, description: String, rssCategory: String): Boolean {
        val cat = normalize(rssCategory)
        val text = normalize("$title $description ")
        if (cat.contains("football")) return true
        return footballKeywords.any { text.contains(it) } ||
            clubMatchers.any { (_, terms) -> terms.any { text.contains(it) } }
    }

    fun detectClubCode(title: String, description: String): String? {
        val text = " ${normalize("$title $description")} "
        return clubMatchers.firstOrNull { (_, terms) -> terms.any { text.contains(it) } }?.first
    }

    fun classifyCategory(title: String, description: String): NewsCategory {
        val text = normalize("$title $description")
        return when {
            injuryKeywords.any { text.contains(it) } -> NewsCategory.INJURIES
            transferKeywords.any { text.contains(it) } -> NewsCategory.TRANSFERS
            playerKeywords.any { text.contains(it) } -> NewsCategory.PLAYERS
            else -> NewsCategory.CLUBS
        }
    }

    fun classifyVerification(title: String, description: String): NewsVerificationStatus {
        val text = normalize("$title $description")
        return when {
            rumorKeywords.any { text.contains(it) } -> NewsVerificationStatus.RUMOR
            confirmedKeywords.any { text.contains(it) } -> NewsVerificationStatus.CONFIRMED
            else -> NewsVerificationStatus.PRESS
        }
    }

    fun isBreaking(title: String, description: String, publishedAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val ageMs = nowMillis - publishedAtMillis
        if (ageMs > 48L * 60L * 60L * 1000L) return false
        val text = normalize("$title $description")
        return breakingKeywords.any { text.contains(it) }
    }
}
