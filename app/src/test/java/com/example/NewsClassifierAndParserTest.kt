package com.example

import com.example.news.NewsCategory
import com.example.news.NewsClassifier
import com.example.news.NewsRepository
import com.example.news.NewsVerificationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NewsClassifierAndParserTest {

    @Test
    fun detectClubCode_matchesTunisianClubs() {
        assertEquals("EST", NewsClassifier.detectClubCode("Espérance de Tunis : reprise de l'entraînement", ""))
        assertEquals("CA", NewsClassifier.detectClubCode("Club Africain prépare le derby", ""))
        assertEquals("ESS", NewsClassifier.detectClubCode("Étoile du Sahel : retour d'un cadre", ""))
        assertEquals("CSS", NewsClassifier.detectClubCode("CS Sfaxien en stage", ""))
        assertEquals("USMO", NewsClassifier.detectClubCode("US Monastir annonce une nouvelle recrue", ""))
        assertEquals("CAB", NewsClassifier.detectClubCode("CA Bizertin : préparation terminée", ""))
    }

    @Test
    fun classifyCategory_distinguishesInjuriesTransfersPlayersClubs() {
        assertEquals(
            NewsCategory.INJURIES,
            NewsClassifier.classifyCategory("Blessure de l'attaquant avant le match", "Forfait confirmé pour deux semaines"),
        )
        assertEquals(
            NewsCategory.TRANSFERS,
            NewsClassifier.classifyCategory("Mercato : signature officielle d'un milieu", "Prolongation de contrat"),
        )
        assertEquals(
            NewsCategory.PLAYERS,
            NewsClassifier.classifyCategory("Reprise de l'entraînement pour le groupe", "Convocation des joueurs"),
        )
        assertEquals(
            NewsCategory.CLUBS,
            NewsClassifier.classifyCategory("Assemblée générale du club", "Bilan administratif de la saison"),
        )
    }

    @Test
    fun classifyVerification_distinguishesConfirmedRumorAndPress() {
        assertEquals(
            NewsVerificationStatus.CONFIRMED,
            NewsClassifier.classifyVerification("Officiel : la FTF confirme le calendrier", "Communiqué officiel"),
        )
        assertEquals(
            NewsVerificationStatus.RUMOR,
            NewsClassifier.classifyVerification("Mercato : un attaquant courtisé par l'EST", "Selon des sources, des pourparlers pourraient débuter"),
        )
        assertEquals(
            NewsVerificationStatus.PRESS,
            NewsClassifier.classifyVerification("Aperçu de la prochaine journée de Ligue 1", "Les équipes préparent leurs rencontres"),
        )
    }

    @Test
    fun isBreaking_respectsFreshnessAndUrgency() {
        val now = 1_767_000_000_000L
        assertTrue(NewsClassifier.isBreaking("Officiel : forfait majeur avant le derby", "", now - 3_600_000L, now))
        assertFalse(NewsClassifier.isBreaking("Officiel : forfait majeur avant le derby", "", now - 72L * 3_600_000L, now))
        assertFalse(NewsClassifier.isBreaking("Reprise calme à l'entraînement", "", now - 3_600_000L, now))
    }

    @Test
    fun parseRssXml_extractsMosaiqueStyleArticleAndImage() {
        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <title>Mosaïque FM</title>
                <item>
                  <title>Officiel : l'Espérance de Tunis prolonge son capitaine</title>
                  <description><![CDATA[<p>Le club annonce une prolongation officielle avant la reprise de la Ligue 1.</p>]]></description>
                  <link>https://www.mosaiquefm.net/fr/football/12345/est-prolongation</link>
                  <pubDate>Mon, 28 Dec 2026 10:30:00 +0100</pubDate>
                  <category><![CDATA[Football]]></category>
                  <media:content url="https://content.mosaiquefm.net/uploads/test.webp" type="image/webp" />
                </item>
                <item>
                  <title>Météo en Tunisie : ciel dégagé</title>
                  <description>Températures douces sur tout le pays.</description>
                  <link>https://www.mosaiquefm.net/fr/national/999/meteo</link>
                  <pubDate>Mon, 28 Dec 2026 09:00:00 +0100</pubDate>
                  <category><![CDATA[National]]></category>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val parsed = NewsRepository.parseRssXml(sampleXml, "Mosaïque FM", filterStrictly = true)
        assertEquals(1, parsed.size)
        val item = parsed.first()
        assertEquals("EST", item.clubCode)
        assertEquals(NewsCategory.TRANSFERS, item.category)
        assertEquals(NewsVerificationStatus.CONFIRMED, item.verificationStatus)
        assertEquals("Mosaïque FM", item.sourceName)
        assertEquals("https://content.mosaiquefm.net/uploads/test.webp", item.imageUrl)
        assertEquals("https://www.mosaiquefm.net/fr/football/12345/est-prolongation", item.sourceUrl)
    }
}
