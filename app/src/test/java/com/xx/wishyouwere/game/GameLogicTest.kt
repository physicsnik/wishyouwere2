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

    @Test
    fun testPopularityWeightsAndWeightedShuffle() {
        fun card(id: String, diff: Int) = com.xx.wishyouwere.data.PostcardEntry(
            id = id,
            city = "City $id",
            country = "Country",
            iso2 = "XX",
            lat = 0.0,
            lon = 0.0,
            continent = "Europe",
            difficulty = diff,
        )

        val w1 = com.xx.wishyouwere.data.PostcardRepository.popularityWeight(card("a", 1))
        val w2 = com.xx.wishyouwere.data.PostcardRepository.popularityWeight(card("b", 2))
        val w3 = com.xx.wishyouwere.data.PostcardRepository.popularityWeight(card("c", 3))
        val w4 = com.xx.wishyouwere.data.PostcardRepository.popularityWeight(card("d", 4))
        assertTrue(w1 > w2 && w2 > w3 && w3 > w4)

        val catalog = (0 until 60).map { i -> card("c-$i", diff = (i % 3) + 1) }

        // Determinism and no duplicates / no drops
        val runA = com.xx.wishyouwere.data.PostcardRepository.weightedShuffle(catalog, kotlin.random.Random(1234L))
        val runB = com.xx.wishyouwere.data.PostcardRepository.weightedShuffle(catalog, kotlin.random.Random(1234L))
        assertEquals(runA.map { it.id }, runB.map { it.id })
        assertEquals(catalog.size, runA.map { it.id }.toSet().size)

        // Statistical check: more popular tiers appear more frequently in top-5 and earlier overall
        val top5Counts = IntArray(4)
        val indexSums = LongArray(4)
        val itemCounts = LongArray(4)
        val rng = kotlin.random.Random(42L)
        repeat(400) {
            val ordered = com.xx.wishyouwere.data.PostcardRepository.weightedShuffle(catalog, rng)
            ordered.forEachIndexed { idx, entry ->
                indexSums[entry.difficulty] += idx
                itemCounts[entry.difficulty] += 1
                if (idx < 5) top5Counts[entry.difficulty] += 1
            }
        }
        assertTrue("Expected tier 1 (${top5Counts[1]}) > tier 2 (${top5Counts[2]})", top5Counts[1] > top5Counts[2])
        assertTrue("Expected tier 2 (${top5Counts[2]}) > tier 3 (${top5Counts[3]})", top5Counts[2] > top5Counts[3])
        val avgIdx1 = indexSums[1].toDouble() / itemCounts[1]
        val avgIdx2 = indexSums[2].toDouble() / itemCounts[2]
        val avgIdx3 = indexSums[3].toDouble() / itemCounts[3]
        assertTrue("Expected avgIdx1 ($avgIdx1) < avgIdx2 ($avgIdx2) < avgIdx3 ($avgIdx3)", avgIdx1 < avgIdx2 && avgIdx2 < avgIdx3)
    }

    @Test
    fun testDailyDeckFrontLoadsPopularDestinations() {
        val catalog = (0 until 60).map { i ->
            com.xx.wishyouwere.data.PostcardEntry(
                id = "c-${i.toString().padStart(2, '0')}",
                city = "City $i",
                country = "Country $i",
                iso2 = "XX",
                lat = 0.0,
                lon = 0.0,
                continent = "Europe",
                difficulty = (i % 3) + 1,
            )
        }
        val epoch = java.time.LocalDate.of(2026, 12, 25)
        var earlyIconicCount = 0
        var lateIconicCount = 0
        val uniqueSeen = mutableSetOf<String>()
        for (seed in 100L until 120L) {
            for (day in 0L until 12L) {
                val (_, deck) = com.xx.wishyouwere.data.PostcardRepository.pickDailyDeck(
                    cards = catalog,
                    date = epoch.plusDays(day),
                    epochDate = epoch,
                    cardsPerIssue = 5,
                    installationSeed = seed,
                )
                if (seed == 100L) uniqueSeen.addAll(deck.map { it.id })
                if (day < 3L) earlyIconicCount += deck.count { it.difficulty == 1 }
                if (day >= 9L) lateIconicCount += deck.count { it.difficulty == 1 }
            }
        }
        // Full 12-day cycle covers all 60 cards exactly once
        assertEquals(60, uniqueSeen.size)
        // Popular destinations appear significantly more in early days than late days
        assertTrue("Expected early ($earlyIconicCount) > late ($lateIconicCount)", earlyIconicCount > lateIconicCount)
    }

    @Test
    fun testPopularityFiltersScaleSelection() {
        fun card(id: String, diff: Int) = com.xx.wishyouwere.data.PostcardEntry(
            id = id,
            city = "City $id",
            country = "Country",
            iso2 = "XX",
            lat = 0.0,
            lon = 0.0,
            continent = "Europe",
            difficulty = diff,
        )

        val catalog = (0 until 60).map { i -> card("f-$i", diff = (i % 3) + 1) }

        val wClassic1 = com.xx.wishyouwere.data.PostcardRepository.popularityWeight(card("a", 1), com.xx.wishyouwere.data.PopularityFilter.CLASSIC_HITS)
        val wBalanced1 = com.xx.wishyouwere.data.PostcardRepository.popularityWeight(card("a", 1), com.xx.wishyouwere.data.PopularityFilter.BALANCED)
        val wGems1 = com.xx.wishyouwere.data.PostcardRepository.popularityWeight(card("a", 1), com.xx.wishyouwere.data.PopularityFilter.HIDDEN_GEMS)
        val wGems3 = com.xx.wishyouwere.data.PostcardRepository.popularityWeight(card("c", 3), com.xx.wishyouwere.data.PopularityFilter.HIDDEN_GEMS)
        assertTrue(wClassic1 > wBalanced1)
        assertTrue(wGems3 > wGems1)

        var classicTop5Tier1 = 0
        var balancedTop5Tier1 = 0
        var gemsTop5Tier3 = 0
        var gemsTop5Tier1 = 0
        val rng = kotlin.random.Random(99L)
        repeat(300) {
            val classic = com.xx.wishyouwere.data.PostcardRepository.weightedShuffle(catalog, rng, com.xx.wishyouwere.data.PopularityFilter.CLASSIC_HITS).take(5)
            val balanced = com.xx.wishyouwere.data.PostcardRepository.weightedShuffle(catalog, rng, com.xx.wishyouwere.data.PopularityFilter.BALANCED).take(5)
            val gems = com.xx.wishyouwere.data.PostcardRepository.weightedShuffle(catalog, rng, com.xx.wishyouwere.data.PopularityFilter.HIDDEN_GEMS).take(5)
            classicTop5Tier1 += classic.count { it.difficulty == 1 }
            balancedTop5Tier1 += balanced.count { it.difficulty == 1 }
            gemsTop5Tier3 += gems.count { it.difficulty == 3 }
            gemsTop5Tier1 += gems.count { it.difficulty == 1 }
        }
        assertTrue("Expected Classic Hits ($classicTop5Tier1) > Balanced ($balancedTop5Tier1) for Tier 1", classicTop5Tier1 > balancedTop5Tier1)
        assertTrue("Expected Hidden Gems Tier 3 ($gemsTop5Tier3) > Tier 1 ($gemsTop5Tier1)", gemsTop5Tier3 > gemsTop5Tier1)
        assertEquals(com.xx.wishyouwere.data.PopularityFilter.HIDDEN_GEMS, com.xx.wishyouwere.data.PopularityFilter.fromKey("gems"))
        assertEquals(com.xx.wishyouwere.data.PopularityFilter.BALANCED, com.xx.wishyouwere.data.PopularityFilter.fromKey("unknown"))
    }

    @Test
    fun testWeakestCardsDrillPrioritizesLowestScoresAndPadsFromToughestRegion() {
        val cards = listOf(
            com.xx.wishyouwere.data.PostcardEntry("eu-1", city = "Paris", country = "France", iso2 = "FR", lat = 48.8, lon = 2.3, continent = "Europe"),
            com.xx.wishyouwere.data.PostcardEntry("eu-2", city = "Rome", country = "Italy", iso2 = "IT", lat = 41.9, lon = 12.5, continent = "Europe"),
            com.xx.wishyouwere.data.PostcardEntry("af-1", city = "Cairo", country = "Egypt", iso2 = "EG", lat = 30.0, lon = 31.2, continent = "Africa"),
            com.xx.wishyouwere.data.PostcardEntry("af-2", city = "Lagos", country = "Nigeria", iso2 = "NG", lat = 6.5, lon = 3.4, continent = "Africa"),
            com.xx.wishyouwere.data.PostcardEntry("af-3", city = "Nairobi", country = "Kenya", iso2 = "KE", lat = -1.3, lon = 36.8, continent = "Africa"),
            com.xx.wishyouwere.data.PostcardEntry("af-4", city = "Dakar", country = "Senegal", iso2 = "SN", lat = 14.7, lon = -17.4, continent = "Africa"),
            com.xx.wishyouwere.data.PostcardEntry("as-1", city = "Tokyo", country = "Japan", iso2 = "JP", lat = 35.6, lon = 139.6, continent = "Asia"),
        )
        val album = mapOf(
            "eu-1" to com.xx.wishyouwere.data.AlbumRecord("eu-1", "cartoon", bestScore = 980, bestDistanceKm = 15.0, lastPlayedDate = "2026-12-30"),
            "af-1" to com.xx.wishyouwere.data.AlbumRecord("af-1", "cartoon", bestScore = 320, bestDistanceKm = 4200.0, lastPlayedDate = "2026-12-30"),
            "af-2" to com.xx.wishyouwere.data.AlbumRecord("af-2", "cartoon", bestScore = 510, bestDistanceKm = 2900.0, lastPlayedDate = "2026-12-30"),
        )

        assertEquals(2, com.xx.wishyouwere.data.PostcardRepository.weakestCardsCount(album))

        val drill = com.xx.wishyouwere.data.PostcardRepository.buildWeakestCardsDeck(
            cards = cards,
            album = album,
            count = 4,
            random = kotlin.random.Random(7L),
        )
        assertEquals(4, drill.size)
        // Lowest-scoring cards must lead the drill
        assertEquals("af-1", drill[0].id)
        assertEquals("af-2", drill[1].id)
        // Remaining 2 slots should pad from Africa (the player's toughest continent)
        assertTrue(drill.subList(2, 4).all { it.continent == "Africa" })
    }

    @Test
    fun testArchiveReplayDoesNotModifyStreak() {
        val archiveOutcome = com.xx.wishyouwere.data.GameStorage.resolveStreakUpdate(
            currentStreak = 6,
            lastCompletedDate = "2026-12-30",
            dateIso = "2026-12-26",
            completed = true,
            isArchiveReplay = true,
            availableFreezes = 2,
        )
        assertEquals(6, archiveOutcome.nextStreak)
        assertEquals("2026-12-30", archiveOutcome.nextLastCompletedDate)
        assertEquals(2, archiveOutcome.nextFreezes)

        // Normal completion on consecutive day advances streak and earns milestone freeze on day 5
        val normalOutcome = com.xx.wishyouwere.data.GameStorage.resolveStreakUpdate(
            currentStreak = 4,
            lastCompletedDate = "2026-12-30",
            dateIso = "2026-12-31",
            completed = true,
            isArchiveReplay = false,
            availableFreezes = 1,
        )
        assertEquals(5, normalOutcome.nextStreak)
        assertEquals("2026-12-31", normalOutcome.nextLastCompletedDate)
        assertEquals(2, normalOutcome.nextFreezes)
    }

    @Test
    fun testSeasonalCollectionsAndPromotedTiersInAssetCatalogs() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        fun readAsset(fileName: String): com.xx.wishyouwere.data.PostcardCatalog {
            val candidates = listOf(
                java.io.File("src/main/assets/$fileName"),
                java.io.File("app/src/main/assets/$fileName"),
            )
            val file = candidates.firstOrNull { it.exists() }
                ?: error("Asset $fileName not found from ${java.io.File(".").absolutePath}")
            return json.decodeFromString(com.xx.wishyouwere.data.PostcardCatalog.serializer(), file.readText())
        }

        val cartoon = readAsset("postcards.json").cards
        val wiki = readAsset("postcards_wikimedia.json").cards
        assertTrue(cartoon.size >= 300)
        assertTrue(wiki.size >= 100)

        // Every seasonal collection must have plenty of matching destinations in both catalogs
        com.xx.wishyouwere.data.SeasonalCollection.entries.forEach { collection ->
            val cCount = cartoon.count { collection.matches(it) }
            val wCount = wiki.count { collection.matches(it) }
            assertTrue("Cartoon ${collection.title} had only $cCount cards", cCount >= collection.targetStamps)
            assertTrue("Wikimedia ${collection.title} had only $wCount cards", wCount >= collection.targetStamps)
        }

        // Verify promoted iconic landmarks are Tier 1 in both catalogs
        val promotedCities = setOf("Machu Picchu", "Marrakech", "Milan", "Reykjavík")
        promotedCities.forEach { city ->
            val cCard = cartoon.firstOrNull { it.city == city }
            assertNotNull("Expected $city in postcards.json", cCard)
            assertEquals("Expected $city to be Tier 1 in postcards.json", 1, cCard!!.difficulty)

            val wCard = wiki.firstOrNull { it.city == city }
            if (wCard != null) {
                assertEquals("Expected $city to be Tier 1 in postcards_wikimedia.json", 1, wCard.difficulty)
            }
        }
    }

    @Test
    fun testFootprintPinColorThresholdsAndOnlineReactions() {
        assertEquals(com.xx.wishyouwere.ui.theme.ForestGreen, com.xx.wishyouwere.ui.components.footprintPinColor(950))
        assertEquals(com.xx.wishyouwere.ui.theme.ForestGreen, com.xx.wishyouwere.ui.components.footprintPinColor(900))
        assertEquals(com.xx.wishyouwere.ui.theme.AmberGold, com.xx.wishyouwere.ui.components.footprintPinColor(750))
        assertEquals(com.xx.wishyouwere.ui.theme.AmberGold, com.xx.wishyouwere.ui.components.footprintPinColor(650))
        assertEquals(com.xx.wishyouwere.ui.theme.StampTerracotta, com.xx.wishyouwere.ui.components.footprintPinColor(649))

        assertTrue(com.xx.wishyouwere.data.ONLINE_ROOM_REACTIONS.size >= 6)
        com.xx.wishyouwere.data.ONLINE_ROOM_REACTIONS.forEach { emoji ->
            assertTrue(emoji.isNotBlank())
            // Must fit within firestore.rules size() <= 16 constraint
            assertTrue(emoji.length <= 16)
        }
    }
}

