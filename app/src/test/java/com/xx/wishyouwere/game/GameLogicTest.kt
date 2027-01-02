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
        val assetsRoot = listOf(
            java.io.File("src/main/assets"),
            java.io.File("app/src/main/assets"),
        ).firstOrNull { it.isDirectory }
            ?: error("Assets directory not found from ${java.io.File(".").absolutePath}")

        fun readCatalog(fileName: String): com.xx.wishyouwere.data.PostcardCatalog {
            val file = java.io.File(assetsRoot, fileName)
            assertTrue("Asset $fileName not found", file.exists())
            return json.decodeFromString(com.xx.wishyouwere.data.PostcardCatalog.serializer(), file.readText())
        }

        val cartoon = readCatalog("postcards.json").cards
        val wiki = readCatalog("postcards_wikimedia.json").cards
        assertEquals(500, cartoon.size)
        assertEquals(500, wiki.size)

        val cartoonIds = cartoon.map { it.id }.toSet()
        val wikiIds = wiki.map { it.id }.toSet()
        assertEquals("Duplicate IDs found in postcards.json", 500, cartoonIds.size)
        assertEquals("Duplicate IDs found in postcards_wikimedia.json", 500, wikiIds.size)
        assertEquals("Cartoon and Wikimedia catalogs should share exact 500 destination IDs", cartoonIds, wikiIds)
        assertTrue("Expected tn-tunis-01 in both catalogs", "tn-tunis-01" in cartoonIds)

        // Every Cartoon card must have both its card and thumbnail WebP bundled on disk
        cartoon.forEach { card ->
            val assetPath = requireNotNull(card.assetPath) { "Missing assetPath for ${card.id}" }
            val thumbPath = requireNotNull(card.thumbPath) { "Missing thumbPath for ${card.id}" }
            val cardFile = java.io.File(assetsRoot, assetPath)
            val thumbFile = java.io.File(assetsRoot, thumbPath)
            assertTrue("Missing card WebP for ${card.id}: $assetPath", cardFile.exists() && cardFile.length() > 0L)
            assertTrue("Missing thumb WebP for ${card.id}: $thumbPath", thumbFile.exists() && thumbFile.length() > 0L)
        }

        // Daily schedule must have 100 unique 5-card issues covering all 500 destinations
        val scheduleFile = java.io.File(assetsRoot, "daily_schedule.json")
        assertTrue("daily_schedule.json not found", scheduleFile.exists())
        val schedule = json.decodeFromString(com.xx.wishyouwere.data.DailySchedule.serializer(), scheduleFile.readText())
        assertEquals(100, schedule.issues.size)
        val scheduledIds = schedule.issues.flatMap { it.cardIds }
        assertEquals(500, scheduledIds.size)
        assertEquals(cartoonIds, scheduledIds.toSet())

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
            assertNotNull("Expected $city in postcards_wikimedia.json", wCard)
            assertEquals("Expected $city to be Tier 1 in postcards_wikimedia.json", 1, wCard!!.difficulty)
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

    @Test
    fun testBonusTriviaEngineAcrossAll500CardsNeverSpoilsRegion() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val assetsRoot = listOf(
            java.io.File("src/main/assets"),
            java.io.File("app/src/main/assets"),
        ).firstOrNull { it.isDirectory }
            ?: error("Assets directory not found")

        val cards = json.decodeFromString(
            com.xx.wishyouwere.data.PostcardCatalog.serializer(),
            java.io.File(assetsRoot, "postcards.json").readText(),
        ).cards
        assertEquals(500, cards.size)

        val categoriesSeen = mutableSetOf<String>()
        cards.forEach { card ->
            val q = BonusTriviaEngine.generateForCard(card, cards)
            assertEquals("Card ${card.id} must have 4 options", 4, q.options.size)
            assertEquals("Card ${card.id} options must be unique", 4, q.options.toSet().size)
            assertTrue("Card ${card.id} correctIndex out of range", q.correctIndex in 0..3)
            assertFalse("Prompt must never ask for region or district: ${q.prompt}", q.prompt.contains("region or district", ignoreCase = true))
            assertFalse("Prompt must never ask which region: ${q.prompt}", q.prompt.contains("which region", ignoreCase = true))
            if (card.region.isNotBlank()) {
                assertNotEquals("Correct answer must not just repeat visible card.region for ${card.id}", card.region, q.options[q.correctIndex])
            }
            when {
                q.prompt.contains("closest to", ignoreCase = true) -> categoriesSeen.add("nearest")
                q.prompt.contains("same latitude line", ignoreCase = true) -> categoriesSeen.add("same_latitude")
                q.prompt.contains("which direction do you head", ignoreCase = true) -> categoriesSeen.add("compass")
                q.prompt.contains("farthest away from", ignoreCase = true) -> categoriesSeen.add("farthest")
                q.prompt.contains("same continent", ignoreCase = true) -> categoriesSeen.add("continent_neighbor")
                q.prompt.contains("latitude zone", ignoreCase = true) -> categoriesSeen.add("latitude_zone")
            }
        }
        assertTrue(
            "Expected all 5 primary geographic question categories across 500 cards, got $categoriesSeen",
            categoriesSeen.size >= 5,
        )
    }

    @Test
    fun testRadarWrappedCentersAcrossAntimeridianEdges() {
        // Interior radar: no wrapping needed
        val interior = com.xx.wishyouwere.ui.components.computeRadarWrappedCentersX(
            centerX = 500f,
            rx = 80f,
            mapLeft = 0f,
            mapWidth = 1000f,
        )
        assertEquals(listOf(500f), interior)

        // East edge overflow (+180°): should draw original right-edge center AND wrapped left-edge center
        val eastEdge = com.xx.wishyouwere.ui.components.computeRadarWrappedCentersX(
            centerX = 960f,
            rx = 80f,
            mapLeft = 0f,
            mapWidth = 1000f,
        )
        assertEquals(2, eastEdge.size)
        assertEquals(960f, eastEdge[0], 0.001f)
        assertEquals(-40f, eastEdge[1], 0.001f)

        // West edge overflow (-180°): should draw original left-edge center AND wrapped right-edge center
        val westEdge = com.xx.wishyouwere.ui.components.computeRadarWrappedCentersX(
            centerX = 40f,
            rx = 80f,
            mapLeft = 0f,
            mapWidth = 1000f,
        )
        assertEquals(2, westEdge.size)
        assertEquals(40f, westEdge[0], 0.001f)
        assertEquals(1040f, westEdge[1], 0.001f)

        // Respects non-zero mapLeft offset
        val offsetWest = com.xx.wishyouwere.ui.components.computeRadarWrappedCentersX(
            centerX = 140f,
            rx = 80f,
            mapLeft = 100f,
            mapWidth = 1000f,
        )
        assertEquals(2, offsetWest.size)
        assertEquals(140f, offsetWest[0], 0.001f)
        assertEquals(1140f, offsetWest[1], 0.001f)
    }

    @Test
    fun testExactPinDetectionAndPassportBonus() {
        assertTrue(Scoring.isExactPin(1000, isExpertMode = false))
        assertFalse(Scoring.isExactPin(999, isExpertMode = false))
        assertFalse(Scoring.isExactPin(925, isExpertMode = false))
        assertFalse(Scoring.isExactPin(1000, isExpertMode = true))
        assertTrue(Scoring.isExactPin(1200, isExpertMode = true))
        assertEquals(50, Scoring.PERFECT_PIN_PASSPORT_BONUS)
    }

    @Test
    fun testSurvival40CardVictoryRulesAndShareText() {
        assertEquals(40, SurvivalRules.SURVIVAL_DECK_SIZE)
        assertEquals(1000, SurvivalRules.SURVIVAL_COMPLETE_BONUS_POINTS)
        assertEquals(2, SurvivalRules.SURVIVAL_COMPLETE_FREEZE_REWARD)
        assertTrue(SurvivalRules.isSurvivalCleared(stampedCount = 40, deckSize = 40))
        assertFalse(SurvivalRules.isSurvivalCleared(stampedCount = 39, deckSize = 40))
        assertFalse(SurvivalRules.isSurvivalCleared(stampedCount = 10, deckSize = 10))

        val sample = listOf(
            com.xx.wishyouwere.data.CardGuessResult(
                cardId = "fr-paris-01",
                guessLat = 48.8,
                guessLon = 2.3,
                distanceKm = 5.0,
                score = 1000,
                modeKey = "cartoon",
            ),
        )
        val victoryShare = Scoring.buildShareText(
            issueNumber = null,
            mode = com.xx.wishyouwere.data.PostcardMode.CARTOON,
            results = sample,
            useMiles = false,
            deckTitle = "Survival · Balanced",
            totalCards = 40,
            isSurvivalCleared = true,
        )
        assertTrue(victoryShare.contains("40/40 Survival Gauntlet Conquered!"))
    }

    @Test
    fun testGreatCircleAntimeridianEdgeInterpolation() {
        // Tokyo -> San Francisco crosses +180° -> -180°
        val eastbound = GeoMath.greatCircleSegments(35.6762, 139.6503, 37.7749, -122.4194, steps = 40)
        assertEquals("Trans-Pacific arc should split cleanly into 2 segments", 2, eastbound.size)
        val exitPt = eastbound[0].last()
        val enterPt = eastbound[1].first()
        assertEquals("Outgoing eastbound segment must terminate exactly on right map edge", 1.0f, exitPt.first, 0.0001f)
        assertEquals("Incoming eastbound segment must begin exactly on left map edge", 0.0f, enterPt.first, 0.0001f)
        assertEquals("Antimeridian edge crossing must match latitude (y)", exitPt.second, enterPt.second, 0.0001f)

        // Reverse direction: San Francisco -> Tokyo crosses -180° -> +180°
        val westbound = GeoMath.greatCircleSegments(37.7749, -122.4194, 35.6762, 139.6503, steps = 40)
        assertEquals(2, westbound.size)
        assertEquals(0.0f, westbound[0].last().first, 0.0001f)
        assertEquals(1.0f, westbound[1].first().first, 0.0001f)
        assertEquals(westbound[0].last().second, westbound[1].first().second, 0.0001f)

        // Non-crossing short arc remains a single continuous segment
        val europe = GeoMath.greatCircleSegments(48.8566, 2.3522, 41.9028, 12.4964, steps = 24)
        assertEquals(1, europe.size)
        assertEquals(25, europe[0].size)
    }

    @Test
    fun testScaleBarSafetyOnTinyViewports() {
        val (tinyW, tinyLabel) = com.xx.wishyouwere.ui.components.computeScaleBarSpec(
            kmPerPx = 1.0,
            maxBarPx = 16f,
            useMiles = false,
        )
        assertTrue("Expected positive bar width on tiny viewport, got $tinyW", tinyW >= 24f)
        assertTrue(tinyLabel.endsWith(" km"))

        val (zeroW, zeroLabel) = com.xx.wishyouwere.ui.components.computeScaleBarSpec(
            kmPerPx = 0.0,
            maxBarPx = 0f,
            useMiles = true,
        )
        assertEquals(48f, zeroW, 0.01f)
        assertEquals("100 mi", zeroLabel)
    }

    @Test
    fun testProceduralVintageAudioSynthesis() {
        val cues = listOf(
            "pinDrop" to AudioEffects.synthesizePinDropPcm(),
            "cardFlip" to AudioEffects.synthesizeCardFlipPcm(),
            "postmarkStamp" to AudioEffects.synthesizePostmarkStampPcm(),
            "hintReveal" to AudioEffects.synthesizeHintRevealPcm(),
            "fuelWarning" to AudioEffects.synthesizeFuelWarningPcm(),
            "achievement" to AudioEffects.synthesizeAchievementPcm(),
            "hotStreak" to AudioEffects.synthesizeHotStreakPcm(),
            "checkpointRefuel" to AudioEffects.synthesizeCheckpointRefuelPcm(),
            "perfectPinFanfare" to AudioEffects.synthesizePerfectPinFanfarePcm(),
            "survivalVictoryFanfare" to AudioEffects.synthesizeSurvivalVictoryFanfarePcm(),
        )
        cues.forEach { (name, pcm) ->
            assertTrue("Expected non-empty PCM buffer for $name", pcm.size >= 500)
            val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
            assertTrue("Expected audible non-zero peak for $name, got $peak", peak > 500)
        }
    }

    @Test
    fun testHotStreakCalculationAndSurvivalCheckpoints() {
        fun res(score: Int) = com.xx.wishyouwere.data.CardGuessResult(
            cardId = "id-$score",
            guessLat = 0.0,
            guessLon = 0.0,
            distanceKm = 50.0,
            score = score,
            modeKey = "cartoon",
        )

        assertEquals(0, Scoring.computeTrailingHotStreak(emptyList()))
        assertEquals(0, Scoring.computeTrailingHotStreak(listOf(res(900), res(920), res(849))))
        assertEquals(3, Scoring.computeTrailingHotStreak(listOf(res(900), res(600), res(850), res(910), res(1000))))
        assertEquals(4, Scoring.computeTrailingHotStreak(listOf(res(880), res(900), res(950), res(1000))))

        assertEquals(0.0, SurvivalRules.checkpointBonusFuelKm(9), 0.001)
        assertEquals(1_000.0, SurvivalRules.checkpointBonusFuelKm(10), 0.001)
        assertEquals(0.0, SurvivalRules.checkpointBonusFuelKm(11), 0.001)
        assertEquals(1_000.0, SurvivalRules.checkpointBonusFuelKm(20), 0.001)
        assertEquals(1_000.0, SurvivalRules.checkpointBonusFuelKm(30), 0.001)
        assertEquals(0.0, SurvivalRules.checkpointBonusFuelKm(40), 0.001)

        // SavedSurvivalSession serialization round-trip
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val saved = SavedSurvivalSession(
            modeKey = "cartoon",
            deckIds = listOf("jp-tokyo-01", "fr-paris-01", "it-rome-01"),
            currentIndex = 1,
            results = listOf(res(940)),
            remainingFuelKm = 13_450.5,
            title = "Survival · Balanced",
            savedDateIso = "2027-01-01",
        )
        val encoded = json.encodeToString(SavedSurvivalSession.serializer(), saved)
        val decoded = json.decodeFromString(SavedSurvivalSession.serializer(), encoded)
        assertEquals(saved, decoded)
    }

    @Test
    fun testContinentAndCountryMasteryHelpers() {
        assertEquals("Uncharted", com.xx.wishyouwere.ui.continentMasteryTier(0f).second)
        assertEquals("Explorer", com.xx.wishyouwere.ui.continentMasteryTier(0.05f).second)
        assertEquals("Bronze", com.xx.wishyouwere.ui.continentMasteryTier(0.15f).second)
        assertEquals("Silver", com.xx.wishyouwere.ui.continentMasteryTier(0.45f).second)
        assertEquals("Gold", com.xx.wishyouwere.ui.continentMasteryTier(0.75f).second)
        assertEquals("Master", com.xx.wishyouwere.ui.continentMasteryTier(1.0f).second)

        val cards = listOf(
            com.xx.wishyouwere.data.PostcardEntry("jp-1", city = "Tokyo", country = "Japan", iso2 = "JP", lat = 35.6, lon = 139.6, continent = "Asia"),
            com.xx.wishyouwere.data.PostcardEntry("jp-2", city = "Kyoto", country = "Japan", iso2 = "JP", lat = 35.0, lon = 135.7, continent = "Asia"),
            com.xx.wishyouwere.data.PostcardEntry("fr-1", city = "Paris", country = "France", iso2 = "FR", lat = 48.8, lon = 2.3, continent = "Europe"),
            com.xx.wishyouwere.data.PostcardEntry("fr-2", city = "Lyon", country = "France", iso2 = "FR", lat = 45.7, lon = 4.8, continent = "Europe"),
            com.xx.wishyouwere.data.PostcardEntry("is-1", city = "Reykjavík", country = "Iceland", iso2 = "IS", lat = 64.1, lon = -21.9, continent = "Europe"),
        )
        val records = mapOf(
            "jp-1" to com.xx.wishyouwere.data.AlbumRecord("jp-1", "cartoon", bestScore = 900, bestDistanceKm = 40.0, lastPlayedDate = "2027-01-01"),
            "jp-2" to com.xx.wishyouwere.data.AlbumRecord("jp-2", "cartoon", bestScore = 1000, bestDistanceKm = 5.0, lastPlayedDate = "2027-01-01"),
            "fr-1" to com.xx.wishyouwere.data.AlbumRecord("fr-1", "cartoon", bestScore = 800, bestDistanceKm = 210.0, lastPlayedDate = "2027-01-01"),
        )

        val mastery = com.xx.wishyouwere.ui.computeCountryMastery(cards, records)
        assertEquals(2, mastery.size) // Iceland unstamped -> omitted
        // Completed country (Japan 2/2) sorts ahead of partial country (France 1/2)
        assertEquals("Japan", mastery[0].country)
        assertTrue(mastery[0].isComplete)
        assertEquals(950, mastery[0].avgScore)
        assertEquals("France", mastery[1].country)
        assertFalse(mastery[1].isComplete)
        assertEquals(1, mastery[1].stampedCount)
        assertEquals(2, mastery[1].totalCount)
    }

    @Test
    fun testHighResAtlasFeaturesAndProgressiveZoom() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val assetsRoot = listOf(
            java.io.File("src/main/assets"),
            java.io.File("app/src/main/assets"),
        ).firstOrNull { it.isDirectory }
            ?: error("Assets directory not found")

        val atlasFile = java.io.File(assetsRoot, "map_atlas_features.json")
        assertTrue("map_atlas_features.json must exist in assets", atlasFile.exists())
        val atlas = json.decodeFromString(
            com.xx.wishyouwere.data.MapAtlasData.serializer(),
            atlasFile.readText(),
        )
        assertTrue("Expected >= 200 country labels, got ${atlas.countries.size}", atlas.countries.size >= 200)
        assertTrue("Expected >= 400 major cities, got ${atlas.cities.size}", atlas.cities.size >= 400)

        // All atlas coordinates must lie within GeoMath map bounds
        atlas.countries.forEach { c ->
            assertTrue("Country ${c.name} lat out of bounds", c.lat in GeoMath.LAT_MIN..GeoMath.LAT_MAX)
            assertTrue("Country ${c.name} lon out of bounds", c.lon in GeoMath.LON_MIN..GeoMath.LON_MAX)
        }
        atlas.cities.forEach { city ->
            assertTrue("City ${city.name} lat out of bounds", city.lat in GeoMath.LAT_MIN..GeoMath.LAT_MAX)
            assertTrue("City ${city.name} lon out of bounds", city.lon in GeoMath.LON_MIN..GeoMath.LON_MAX)
        }

        // Major anchor cities must be present
        val cityNames = atlas.cities.map { it.name }.toSet()
        listOf("Tokyo", "Paris", "London", "New York", "Rome", "Cairo", "Sydney").forEach { expected ->
            assertTrue("Expected major city $expected in atlas", expected in cityNames)
        }

        // Progressive zoom reveal must increase detail monotonically
        val z1 = com.xx.wishyouwere.data.MapAtlasRepository.visibleCitiesForZoom(atlas.cities, 1.0f)
        val z2 = com.xx.wishyouwere.data.MapAtlasRepository.visibleCitiesForZoom(atlas.cities, 2.0f)
        val z4 = com.xx.wishyouwere.data.MapAtlasRepository.visibleCitiesForZoom(atlas.cities, 4.0f)
        val z6 = com.xx.wishyouwere.data.MapAtlasRepository.visibleCitiesForZoom(atlas.cities, 6.0f)
        assertTrue(z1.isEmpty())
        assertTrue(z2.isNotEmpty() && z2.all { it.tier == 1 })
        assertTrue(z4.size > z2.size && z4.all { it.tier <= 2 })
        assertEquals(atlas.cities.size, z6.size)
        assertTrue(com.xx.wishyouwere.ui.components.MAX_MAP_ZOOM >= 16.0f)
    }

    @Test
    fun testScaleBarSpecComputation() {
        val (barPxHigh, labelHigh) = com.xx.wishyouwere.ui.components.computeScaleBarSpec(
            kmPerPx = 0.5,
            maxBarPx = 120f,
            useMiles = false,
        )
        assertTrue("Expected barPx <= 120f, got $barPxHigh", barPxHigh in 10f..120f)
        assertEquals("50 km", labelHigh)

        val (barPxLow, labelLow) = com.xx.wishyouwere.ui.components.computeScaleBarSpec(
            kmPerPx = 25.0,
            maxBarPx = 120f,
            useMiles = false,
        )
        assertTrue("Expected barPx <= 120f, got $barPxLow", barPxLow in 10f..120f)
        assertEquals("2000 km", labelLow)

        val (barPxMiles, labelMiles) = com.xx.wishyouwere.ui.components.computeScaleBarSpec(
            kmPerPx = 2.0,
            maxBarPx = 100f,
            useMiles = true,
        )
        assertTrue("Expected barPx <= 100f, got $barPxMiles", barPxMiles in 10f..100f)
        assertTrue("Expected miles suffix in $labelMiles", labelMiles.endsWith(" mi"))
    }

    @Test
    fun testExplorerMissionsDeterministicAndProgressUpdates() {
        val weekKey = "2027-W01"
        val m1 = ExplorerMissionsEngine.weeklyMissionsForKey(weekKey)
        val m2 = ExplorerMissionsEngine.weeklyMissionsForKey(weekKey)
        assertEquals(3, m1.size)
        assertEquals(m1, m2)
        assertEquals(3, m1.toSet().size)

        var state = ExplorerMissionState(weekKey = weekKey)
        val paris = com.xx.wishyouwere.data.PostcardEntry(
            id = "fr-paris",
            city = "Paris",
            country = "France",
            iso2 = "FR",
            lat = 48.85,
            lon = 2.35,
            continent = "Europe",
        )
        // Stamp 10 exact pins in Europe -> any active regional/volume/exact mission for Europe/volume/exact progresses cleanly
        repeat(10) {
            state = ExplorerMissionsEngine.applyStampedCard(state, paris, score = 1000, isExpertMode = false)
        }
        state = ExplorerMissionsEngine.applyHotStreak(state)

        val statuses = ExplorerMissionsEngine.evaluate(state)
        assertEquals(3, statuses.size)
        statuses.forEach { st ->
            assertTrue("Progress must not exceed target", st.progress <= st.mission.target)
            if (st.mission == ExplorerMissionType.STAMP_8 ||
                st.mission == ExplorerMissionType.HIGH_ACCURACY_5 ||
                st.mission == ExplorerMissionType.EXACT_PINS_2 ||
                st.mission == ExplorerMissionType.HOT_STREAK_1 ||
                st.mission == ExplorerMissionType.VISIT_EUROPE_3
            ) {
                assertTrue("Expected ${st.mission.id} to be complete", st.isComplete)
                assertTrue("Expected ${st.mission.id} to be claimable", st.canClaim)
            }
        }
    }

    @Test
    fun testExpandedEightJourneyExpeditions() {
        val expeditions = JourneyExpedition.entries
        assertEquals(8, expeditions.size)
        assertEquals(8, expeditions.map { it.id }.toSet().size)
        expeditions.forEach { exp ->
            assertEquals("Expedition ${exp.id} must have 7 country stops", 7, exp.seedCountries.size)
            assertTrue(exp.title.isNotBlank())
            assertTrue(exp.subtitle.isNotBlank())
        }
    }

    @Test
    fun testUnstampedExplorerDeckPrioritizesUnvisitedCards() {
        val cards = listOf(
            com.xx.wishyouwere.data.PostcardEntry("c1", city = "Paris", country = "France", iso2 = "FR", lat = 48.8, lon = 2.3, continent = "Europe"),
            com.xx.wishyouwere.data.PostcardEntry("c2", city = "Rome", country = "Italy", iso2 = "IT", lat = 41.9, lon = 12.5, continent = "Europe"),
            com.xx.wishyouwere.data.PostcardEntry("c3", city = "Tokyo", country = "Japan", iso2 = "JP", lat = 35.6, lon = 139.6, continent = "Asia"),
            com.xx.wishyouwere.data.PostcardEntry("c4", city = "Cairo", country = "Egypt", iso2 = "EG", lat = 30.0, lon = 31.2, continent = "Africa"),
            com.xx.wishyouwere.data.PostcardEntry("c5", city = "Lima", country = "Peru", iso2 = "PE", lat = -12.0, lon = -77.0, continent = "South America"),
            com.xx.wishyouwere.data.PostcardEntry("c6", city = "Sydney", country = "Australia", iso2 = "AU", lat = -33.8, lon = 151.2, continent = "Oceania"),
        )
        val album = mapOf(
            "c1" to com.xx.wishyouwere.data.AlbumRecord("c1", "cartoon", bestScore = 950, bestDistanceKm = 15.0, lastPlayedDate = "2027-01-01"),
            "c2" to com.xx.wishyouwere.data.AlbumRecord("c2", "cartoon", bestScore = 880, bestDistanceKm = 90.0, lastPlayedDate = "2027-01-01"),
            "c3" to com.xx.wishyouwere.data.AlbumRecord("c3", "cartoon", bestScore = 910, bestDistanceKm = 60.0, lastPlayedDate = "2027-01-01"),
        )

        assertEquals(3, com.xx.wishyouwere.data.PostcardRepository.unstampedCardsCount(cards, album))

        val deck = com.xx.wishyouwere.data.PostcardRepository.buildUnstampedExplorerDeck(
            cards = cards,
            album = album,
            count = 5,
            filter = com.xx.wishyouwere.data.PopularityFilter.BALANCED,
            random = kotlin.random.Random(42L),
        )
        assertEquals(5, deck.size)
        // First 3 cards must be the 3 unstamped destinations (c4, c5, c6)
        assertEquals(setOf("c4", "c5", "c6"), deck.take(3).map { it.id }.toSet())
        // All 5 must be distinct
        assertEquals(5, deck.map { it.id }.toSet().size)
    }

    @Test
    fun testWikimediaBuildingAndLandscapePhotoFilter() {
        // Rejects portraits, tourists, crowds, and events across title, categories, and description
        assertFalse(
            com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
                title = "File:Tourist_posing_near_Eiffel_Tower.jpg",
                categories = "Tourists in Paris|Eiffel Tower",
            ).accepted,
        )
        assertFalse(
            com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
                title = "File:IMG_2041.jpg",
                categories = "People of Vienna|Streets in Vienna",
                description = "Two smiling women walking down the street",
            ).accepted,
        )
        assertFalse(
            com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
                title = "File:Mayor_speech_in_Kyoto.jpg",
                categories = "Politicians of Japan",
            ).accepted,
        )

        // Accepts authentic buildings & landscapes and does NOT falsely block substring overlaps like Manhattan/Roman/Oman
        val manhattan = com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
            title = "File:Lower_Manhattan_skyline_from_Brooklyn_Bridge.jpg",
            categories = "Skylines of New York City|Architecture of Manhattan",
        )
        assertTrue("Manhattan skyline must be accepted", manhattan.accepted)
        assertTrue("Expected positive scenic match count", manhattan.scenicScoreCount >= 2)

        val roman = com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
            title = "File:Roman_Colosseum_sunset_view.jpg",
            categories = "Ancient Roman architecture|Landscapes of Rome",
        )
        assertTrue("Roman Colosseum must be accepted", roman.accepted)
        assertTrue(roman.scenicScoreCount >= 2)

        val oman = com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
            title = "File:Wadi_Shab_canyon_Oman_landscape.jpg",
            categories = "Canyons of Oman|Landscapes of Oman",
        )
        assertTrue("Oman canyon landscape must be accepted", oman.accepted)
        assertTrue(oman.scenicScoreCount >= 2)
    }

    @Test
    fun testWikimediaUnrelatedObjectAndDestinationGroundingFilter() {
        val romeCtx = com.xx.wishyouwere.data.WikimediaPhotoFilter.buildDestinationContext(
            city = "Rome",
            region = "Lazio",
            country = "Italy",
            searchQuery = "Colosseum Rome Italy ancient sunset",
            themes = listOf("ruins", "historic"),
        )

        // Rejects unrelated objects, museum artifacts, vehicles, wildlife, flora close-ups, signs & interiors
        assertFalse(
            "Parked car should be rejected",
            com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
                title = "File:Fiat_500_car_parked_in_Rome.jpg",
                categories = "Automobiles in Rome",
                destinationContext = romeCtx,
            ).accepted,
        )
        assertFalse(
            "Museum pottery exhibit should be rejected",
            com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
                title = "File:Roman_pottery_vase_on_display.jpg",
                categories = "Ceramics in the National Museum of Rome",
                destinationContext = romeCtx,
            ).accepted,
        )
        assertFalse(
            "Pigeon / bird photo should be rejected",
            com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
                title = "File:Pigeon_sitting_on_bench_Rome.jpg",
                categories = "Birds of Italy",
                destinationContext = romeCtx,
            ).accepted,
        )
        assertFalse(
            "Close-up flower photo should be rejected",
            com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
                title = "File:Red_rose_flower_close_up_Rome.jpg",
                categories = "Flora of Rome",
                destinationContext = romeCtx,
            ).accepted,
        )
        assertFalse(
            "Street sign photo should be rejected",
            com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
                title = "File:Via_dei_Fori_Imperiali_street_sign.jpg",
                categories = "Street signs in Rome",
                destinationContext = romeCtx,
            ).accepted,
        )
        assertFalse(
            "Indoor interior detail should be rejected",
            com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
                title = "File:Interior_of_chapel_Rome.jpg",
                categories = "Interiors of churches in Rome",
                destinationContext = romeCtx,
            ).accepted,
        )

        // Accepts landmark directly tied to destination and scores title + metadata destination grounding
        val colosseum = com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
            title = "File:Colosseum_in_Rome_sunset_view.jpg",
            categories = "Colosseum|Architecture of Rome|Landscapes of Italy",
            destinationContext = romeCtx,
        )
        assertTrue("Destination landmark must be accepted", colosseum.accepted)
        assertTrue("Expected title destination match", colosseum.titleDestinationMatchCount >= 2)
        assertTrue("Expected scenic score >= 2", colosseum.scenicScoreCount >= 2)
        assertTrue("Expected country match", colosseum.countryMatch)

        // Unrelated generic skyline from another place has zero destination match
        val wrongCity = com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
            title = "File:Modern_glass_tower_skyline.jpg",
            categories = "Skyscrapers|Architecture",
            destinationContext = romeCtx,
        )
        assertEquals(0, wrongCity.titleDestinationMatchCount)
        assertEquals(0, wrongCity.metadataDestinationMatchCount)
        assertFalse(wrongCity.countryMatch)

        // Smart card-specific exemption: Lisbon Alfama tram allows "tram" for that card, while still blocking cars/food
        val lisbonCtx = com.xx.wishyouwere.data.WikimediaPhotoFilter.buildDestinationContext(
            city = "Lisbon",
            region = "Alfama",
            country = "Portugal",
            searchQuery = "Alfama tram Lisbon yellow street",
            themes = listOf("tram", "tiles", "coastal"),
        )
        val alfamaTram = com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
            title = "File:Tram_28_Alfama_Lisbon_street_view.jpg",
            categories = "Trams in Lisbon|Alfama|Architecture of Lisbon",
            destinationContext = lisbonCtx,
        )
        assertTrue("Iconic Alfama tram must be allowed for Lisbon tram card", alfamaTram.accepted)
        assertTrue(alfamaTram.titleDestinationMatchCount >= 2)

        // Accent-insensitive destination matching: São Paulo matches Sao_Paulo
        val spCtx = com.xx.wishyouwere.data.WikimediaPhotoFilter.buildDestinationContext(
            city = "São Paulo",
            region = "São Paulo",
            country = "Brazil",
            searchQuery = "Octavio Frias de Oliveira Bridge Sao Paulo Brazil",
        )
        val spBridge = com.xx.wishyouwere.data.WikimediaPhotoFilter.evaluateCandidate(
            title = "File:Ponte_Octavio_Frias_de_Oliveira_Sao_Paulo_skyline.jpg",
            categories = "Bridges in Sao Paulo|Skylines of Brazil",
            destinationContext = spCtx,
        )
        assertTrue(spBridge.accepted)
        assertTrue("Accent-normalized destination match expected", spBridge.titleDestinationMatchCount >= 2)
    }
}
