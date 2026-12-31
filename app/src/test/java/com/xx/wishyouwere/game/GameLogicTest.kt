package com.xx.wishyouwere.game

import org.junit.Assert.*
import org.junit.Test

class GameLogicTest {

    @Test
    fun testHaversineDistanceZero() {
        val dist = GeoMath.haversineKm(48.8566, 2.3522, 48.8566, 2.3522)
        assertEquals(0.0, dist, 0.001)
    }

    @Test
    fun testHaversineDistanceKnown() {
        // Paris (48.8566, 2.3522) to London (51.5074, -0.1278) is roughly 343 km
        val dist = GeoMath.haversineKm(48.8566, 2.3522, 51.5074, -0.1278)
        assertTrue(dist in 340.0..350.0)
    }

    @Test
    fun testLatLonNormalization() {
        val (nx, ny) = GeoMath.latLonToNormalized(0.0, 0.0)
        assertTrue(nx in 0f..1f)
        assertTrue(ny in 0f..1f)

        val latLon = GeoMath.normalizedToLatLon(nx, ny)
        assertEquals(0.0, latLon.lat, 0.1)
        assertEquals(0.0, latLon.lon, 0.1)
    }

    @Test
    fun testScoringDistance() {
        // Distance <= 25km gives max score (1000)
        assertEquals(1000, Scoring.scoreFromDistanceKm(10.0))
        assertEquals(1000, Scoring.scoreFromDistanceKm(25.0))

        // Further distance gives lower score
        val scoreFar = Scoring.scoreFromDistanceKm(5000.0)
        assertTrue(scoreFar < 500)
        assertTrue(scoreFar >= 0)
    }

    @Test
    fun testRatingEmoji() {
        assertEquals("🟩", Scoring.ratingEmoji(950))
        assertEquals("🟨", Scoring.ratingEmoji(750))
        assertEquals("🟧", Scoring.ratingEmoji(500))
        assertEquals("⬜", Scoring.ratingEmoji(100))
    }

    @Test
    fun testFormatDistance() {
        val kmStr = Scoring.formatDistance(5.4, useMiles = false)
        assertTrue(kmStr.contains("km"))

        val miStr = Scoring.formatDistance(5.4, useMiles = true)
        assertTrue(miStr.contains("mi"))
    }

    @Test
    fun testBearingAndCompass() {
        // Paris to North Pole should be North
        val bearing = GeoMath.initialBearingDeg(48.8566, 2.3522, 90.0, 0.0)
        val comp = GeoMath.compassDirection(bearing)
        assertEquals("N", comp)
    }

    @Test
    fun testSingleCardShareText() {
        val text = Scoring.buildSingleCardShareText("Paris", "France", 980, 12.4, useMiles = false)
        assertTrue(text.contains("Paris"))
        assertTrue(text.contains("France"))
        assertTrue(text.contains("980 / 1000 pts"))
    }

    @Test
    fun testChallengeSeedFormatting() {
        val seed1 = "PARIS5"
        val seed2 = "paris5"
        assertEquals(seed1.trim().uppercase().hashCode(), seed2.trim().uppercase().hashCode())
    }

    @Test
    fun testOnlineRoomPinCode() {
        val pin = (1000..9999).random().toString()
        assertEquals(4, pin.length)
        assertTrue(pin.toInt() in 1000..9999)
    }

    @Test
    fun testAudioEffectsToggle() {
        AudioEffects.isSoundEnabled = false
        assertFalse(AudioEffects.isSoundEnabled)
        AudioEffects.isSoundEnabled = true
        assertTrue(AudioEffects.isSoundEnabled)
    }

    @Test
    fun testExpertModeBonusScoring() {
        assertEquals(Scoring.MAX_EXPERT_CARD_SCORE, Scoring.scoreFromDistanceKm(10.0, isExpertMode = true))
        val std = Scoring.scoreFromDistanceKm(600.0, isExpertMode = false)
        val exp = Scoring.scoreFromDistanceKm(600.0, isExpertMode = true)
        assertTrue(exp > std)
    }

    @Test
    fun testShareTextForPracticeAndSpeedRun() {
        val sample = listOf(
            com.xx.wishyouwere.data.CardGuessResult(
                cardId = "fr-paris-01",
                guessLat = 48.8,
                guessLon = 2.3,
                distanceKm = 12.0,
                score = 1000,
                modeKey = "cartoon",
            ),
        )
        val practiceText = Scoring.buildShareText(
            issueNumber = null,
            mode = com.xx.wishyouwere.data.PostcardMode.CARTOON,
            results = sample,
            useMiles = false,
            deckTitle = "Speed Run ⚡",
            totalCards = 10,
        )
        assertTrue(practiceText.contains("Speed Run"))
        assertTrue(practiceText.contains("1000 / 10000"))
        assertFalse(practiceText.contains("#1"))
    }

    @Test
    fun testBonusTriviaEngineProducesFourDistinctOptions() {
        val cards = listOf(
            com.xx.wishyouwere.data.PostcardEntry("a", city = "Kyoto", region = "Kansai", country = "Japan", iso2 = "JP", lat = 35.0, lon = 135.7, continent = "Asia"),
            com.xx.wishyouwere.data.PostcardEntry("b", city = "Lisbon", region = "Estremadura", country = "Portugal", iso2 = "PT", lat = 38.7, lon = -9.1, continent = "Europe"),
            com.xx.wishyouwere.data.PostcardEntry("c", city = "Cusco", region = "Andes", country = "Peru", iso2 = "PE", lat = -13.5, lon = -71.9, continent = "Americas"),
            com.xx.wishyouwere.data.PostcardEntry("d", city = "Sydney", region = "New South Wales", country = "Australia", iso2 = "AU", lat = -33.8, lon = 151.2, continent = "Oceania"),
            com.xx.wishyouwere.data.PostcardEntry("e", city = "Seoul", region = "Gyeonggi", country = "South Korea", iso2 = "KR", lat = 37.5, lon = 127.0, continent = "Asia"),
            com.xx.wishyouwere.data.PostcardEntry("f", city = "Hanoi", region = "Red River Delta", country = "Vietnam", iso2 = "VN", lat = 21.0, lon = 105.8, continent = "Asia"),
            com.xx.wishyouwere.data.PostcardEntry("g", city = "Bangkok", region = "Central Plains", country = "Thailand", iso2 = "TH", lat = 13.7, lon = 100.5, continent = "Asia"),
        )
        cards.forEach { card ->
            val q = BonusTriviaEngine.generateForCard(card, cards)
            assertEquals(4, q.options.size)
            assertEquals(4, q.options.toSet().size)
            assertTrue(q.correctIndex in 0..3)
        }
    }

    @Test
    fun testDailyIssuesRandomizedPerInstallation() {
        val catalog = (1..50).map { i ->
            com.xx.wishyouwere.data.PostcardEntry(
                id = "card-${i.toString().padStart(2, '0')}",
                city = "City $i",
                country = "Country $i",
                iso2 = "XX",
                lat = 0.0,
                lon = 0.0,
                continent = "Europe",
            )
        }
        val date = java.time.LocalDate.of(2026, 12, 30)

        val (issueA1, deckA1) = com.xx.wishyouwere.data.PostcardRepository.pickDailyDeck(
            cards = catalog,
            date = date,
            installationSeed = 111111L,
        )
        val (issueA2, deckA2) = com.xx.wishyouwere.data.PostcardRepository.pickDailyDeck(
            cards = catalog,
            date = date,
            installationSeed = 111111L,
        )
        val (_, deckB) = com.xx.wishyouwere.data.PostcardRepository.pickDailyDeck(
            cards = catalog,
            date = date,
            installationSeed = 999999L,
        )

        // Same installation + same day -> identical deck
        assertEquals(issueA1.cardIds, issueA2.cardIds)
        assertEquals(deckA1.map { it.id }, deckA2.map { it.id })
        assertEquals(5, deckA1.size)

        // Different installation -> randomized different deck
        assertNotEquals(deckA1.map { it.id }, deckB.map { it.id })

        // Consecutive days in a full cycle (10 days x 5 cards = 50 cards) never repeat cards
        val epoch = java.time.LocalDate.of(2026, 12, 25)
        val seenIds = mutableSetOf<String>()
        for (dayOffset in 0L until 10L) {
            val (_, dayDeck) = com.xx.wishyouwere.data.PostcardRepository.pickDailyDeck(
                cards = catalog,
                date = epoch.plusDays(dayOffset),
                epochDate = epoch,
                installationSeed = 111111L,
            )
            seenIds.addAll(dayDeck.map { it.id })
        }
        assertEquals(50, seenIds.size)
    }

    @Test
    fun testRegionMatchingForPracticeAndAlbum() {
        assertTrue(com.xx.wishyouwere.data.PostcardRepository.matchesRegion("North America", "Americas"))
        assertTrue(com.xx.wishyouwere.data.PostcardRepository.matchesRegion("South America", "Americas"))
        assertFalse(com.xx.wishyouwere.data.PostcardRepository.matchesRegion("Europe", "Americas"))
        assertFalse(com.xx.wishyouwere.data.PostcardRepository.matchesRegion("Asia", "Americas"))
        assertTrue(com.xx.wishyouwere.data.PostcardRepository.matchesRegion("Europe", "Europe"))
        assertTrue(com.xx.wishyouwere.data.PostcardRepository.matchesRegion("Oceania", "All"))
        assertTrue(com.xx.wishyouwere.data.PostcardRepository.matchesRegion("Africa", null))
    }

    @Test
    fun testAlbumCardShareTextIncludesPlayStoreLink() {
        val text = Scoring.buildAlbumCardShareText(
            cardCity = "Kyoto",
            cardCountry = "Japan",
            cardFact = "Home to over 1,600 Buddhist temples.",
            bestScore = 940,
            bestDistanceKm = 18.2,
            useMiles = false,
        )
        assertTrue(text.contains("Kyoto"))
        assertTrue(text.contains("Japan"))
        assertTrue(text.contains("940 / 1000 pts"))
        assertTrue(text.contains("Home to over 1,600 Buddhist temples."))
        assertTrue(text.contains(Scoring.PLAY_STORE_URL))
    }

    @Test
    fun testWeeklyTournamentDeterministicSixCards() {
        val catalog = (1..40).map { i ->
            com.xx.wishyouwere.data.PostcardEntry(
                id = "card-${i.toString().padStart(2, '0')}",
                city = "City $i",
                country = "Country $i",
                iso2 = "XX",
                lat = 0.0,
                lon = 0.0,
                continent = "Europe",
            )
        }
        val monday = java.time.LocalDate.of(2026, 12, 28)
        val friday = java.time.LocalDate.of(2027, 1, 1)
        val nextMonday = java.time.LocalDate.of(2027, 1, 4)

        val deck1 = WeeklyTournament.buildSharedDeck(catalog, monday)
        val deck2 = WeeklyTournament.buildSharedDeck(catalog, friday)
        val deckNext = WeeklyTournament.buildSharedDeck(catalog, nextMonday)

        assertEquals(WeeklyTournament.CARDS_PER_TOURNAMENT, deck1.size)
        assertEquals(deck1.map { it.id }, deck2.map { it.id })
        assertNotEquals(deck1.map { it.id }, deckNext.map { it.id })
    }

    @Test
    fun testProgressiveHintHelperHemisphereAndOffset() {
        val tokyo = com.xx.wishyouwere.data.PostcardEntry(
            id = "jp-tokyo",
            city = "Tokyo",
            country = "Japan",
            iso2 = "JP",
            lat = 35.6762,
            lon = 139.6503,
            continent = "Asia",
        )
        val hint = ProgressiveHintHelper.hemisphereAndContinent(tokyo)
        assertTrue(hint.contains("Asia"))
        assertTrue(hint.contains("Northern"))
        assertTrue(hint.contains("Eastern"))

        val center = ProgressiveHintHelper.offsetRadarCenter(tokyo)
        val distKm = GeoMath.haversineKm(tokyo.lat, tokyo.lon, center.lat, center.lon)
        // Must actually contain Tokyo within the 1,500 km radar circle
        assertTrue(distKm < ProgressiveHintHelper.RADAR_RADIUS_KM)
        assertTrue(distKm > 100.0)
    }

    @Test
    fun testSurvivalRulesConstants() {
        assertEquals(15_000.0, SurvivalRules.INITIAL_FUEL_KM, 0.001)
        assertEquals(1_000.0, SurvivalRules.BULLSEYE_BONUS_FUEL_KM, 0.001)
        assertEquals(25.0, SurvivalRules.BULLSEYE_THRESHOLD_KM, 0.001)
    }

    @Test
    fun testChallengeInviteIncludesSeedAndPlayStoreLink() {
        val invite = Scoring.buildChallengeInviteText("WW-4821", 4320, 5000)
        assertTrue(invite.contains("WW-4821"))
        assertTrue(invite.contains("4320"))
        assertTrue(invite.contains("wishyouwere://challenge?code=WW-4821"))
        assertTrue(invite.contains(Scoring.PLAY_STORE_URL))
    }
}
