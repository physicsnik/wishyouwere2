package com.xx.wishyouwere.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ln
import kotlin.random.Random

enum class PopularityFilter(
    val key: String,
    val label: String,
    val shortLabel: String,
    val emoji: String,
    val subtitle: String,
) {
    CLASSIC_HITS(
        key = "classic",
        label = "Classic Hits",
        shortLabel = "Classic",
        emoji = "⭐",
        subtitle = "Mostly world-famous icons",
    ),
    BALANCED(
        key = "balanced",
        label = "Balanced",
        shortLabel = "Balanced",
        emoji = "⚖️",
        subtitle = "Popular first, full atlas",
    ),
    HIDDEN_GEMS(
        key = "gems",
        label = "Hidden Gems",
        shortLabel = "Gems",
        emoji = "💎",
        subtitle = "Boost rare & remote spots",
    );

    companion object {
        fun fromKey(key: String?): PopularityFilter =
            entries.firstOrNull { it.key == key } ?: BALANCED
    }
}

enum class SeasonalCollection(
    val id: String,
    val title: String,
    val emoji: String,
    val seasonTag: String,
    val subtitle: String,
    val badgeTitle: String,
    val targetStamps: Int = 5,
    val themeTokens: Set<String> = emptySet(),
    val countries: Set<String> = emptySet(),
) {
    WINTER_LIGHTS(
        id = "winter_lights",
        title = "Winter Lights",
        emoji = "❄️",
        seasonTag = "WINTER EDITION",
        subtitle = "Snowy peaks, fjords & glowing lanterns",
        badgeTitle = "Winter Lights Seal",
        targetStamps = 5,
        themeTokens = setOf("snow", "glacier", "fjord", "alpine", "alps", "winter", "arctic", "northern", "peaks", "mountain", "mountains", "ice", "aurora", "lanterns"),
        countries = setOf("Switzerland", "Iceland", "Norway", "Finland", "Austria", "Canada", "Greenland"),
    ),
    MEDITERRANEAN_SUMMER(
        id = "med_summer",
        title = "Mediterranean Summer",
        emoji = "☀️",
        seasonTag = "SUMMER EDITION",
        subtitle = "Sunlit coasts, cliffs & terracotta rooftops",
        badgeTitle = "Mediterranean Sun Seal",
        targetStamps = 5,
        countries = setOf("Greece", "Italy", "Spain", "Portugal", "Croatia", "France", "Turkey", "Malta", "Monaco", "Montenegro", "Cyprus", "Tunisia", "Morocco"),
    ),
    ANCIENT_WONDERS(
        id = "ancient_wonders",
        title = "Ancient Wonders",
        emoji = "🏺",
        seasonTag = "HERITAGE EDITION",
        subtitle = "Timeless ruins, temples & desert citadels",
        badgeTitle = "Timeless Heritage Seal",
        targetStamps = 5,
        themeTokens = setOf("ruins", "temple", "ancient", "pyramids", "citadel", "castle", "heritage", "colonial", "desert", "dunes", "canyon"),
        countries = setOf("Egypt", "Jordan", "Peru", "Cambodia", "India", "Greece", "Mexico", "Uzbekistan"),
    ),
    TROPICAL_HORIZONS(
        id = "tropical_horizons",
        title = "Tropical Horizons",
        emoji = "🌺",
        seasonTag = "ISLAND EDITION",
        subtitle = "Turquoise lagoons, waterfalls & palms",
        badgeTitle = "Island Voyager Seal",
        targetStamps = 5,
        themeTokens = setOf("beach", "lagoon", "island", "tropical", "reef", "palms", "waterfall", "jungle", "bay"),
        countries = setOf("Thailand", "Indonesia", "Philippines", "Fiji", "French Polynesia", "Maldives", "Seychelles", "Mauritius", "Saint Lucia", "Cuba", "Bahamas", "Samoa", "Cook Islands", "Tanzania"),
    );

    fun matches(card: PostcardEntry): Boolean {
        if (countries.any { it.equals(card.country, ignoreCase = true) }) return true
        return card.themes.any { t -> themeTokens.contains(t.lowercase()) }
    }
}

enum class ThemedDeckPack(
    val id: String,
    val title: String,
    val emoji: String,
    val subtitle: String,
    val themeTokens: Set<String>,
    val isExpert: Boolean = false,
) {
    COASTAL_ISLANDS(
        id = "coastal",
        title = "Coastal & Islands",
        emoji = "🏝️",
        subtitle = "Harbors, lagoons & cliffs",
        themeTokens = setOf("coastal", "island", "beach", "harbor", "bay", "lagoon", "cliffs", "palms", "reef"),
    ),
    PEAKS_VOLCANOES(
        id = "peaks",
        title = "Peaks & Volcanoes",
        emoji = "🏔️",
        subtitle = "Alps, ridges & craters",
        themeTokens = setOf("mountains", "mountain", "peaks", "alps", "volcano", "glacier", "fjord", "hills", "snow"),
    ),
    HERITAGE_CITIES(
        id = "heritage",
        title = "Heritage & Cities",
        emoji = "🏛️",
        subtitle = "Old towns, bridges & spires",
        themeTokens = setOf("heritage", "colonial", "architecture", "skyline", "urban", "bridge", "citadel", "castle", "temple"),
    ),
    WATERS_DESERTS(
        id = "waters_deserts",
        title = "Deserts & Waters",
        emoji = "🏜️",
        subtitle = "Dunes, rivers & waterfalls",
        themeTokens = setOf("desert", "dunes", "river", "lake", "waterfall", "canyon", "oasis", "savanna"),
    ),
    EXPERT_HARDCORE(
        id = "expert",
        title = "Expert Mode",
        emoji = "🔥",
        subtitle = "No clues · +20% bonus",
        themeTokens = emptySet(),
        isExpert = true,
    ),
}

class PostcardRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private val cartoonCatalog: PostcardCatalog by lazy { loadCatalog("postcards.json") }
    private val wikimediaCatalog: PostcardCatalog by lazy { loadCatalog("postcards_wikimedia.json") }
    private val schedule: DailySchedule by lazy { loadSchedule("daily_schedule.json") }

    private fun loadCatalog(assetName: String): PostcardCatalog {
        val raw = context.assets.open(assetName).bufferedReader().use { it.readText() }
        return json.decodeFromString(PostcardCatalog.serializer(), raw)
    }

    private fun loadSchedule(assetName: String): DailySchedule {
        val raw = context.assets.open(assetName).bufferedReader().use { it.readText() }
        return json.decodeFromString(DailySchedule.serializer(), raw)
    }

    fun allCards(mode: PostcardMode): List<PostcardEntry> = when (mode) {
        PostcardMode.CARTOON -> cartoonCatalog.cards
        PostcardMode.WIKIMEDIA -> wikimediaCatalog.cards
    }

    fun cardById(mode: PostcardMode, id: String): PostcardEntry? =
        allCards(mode).firstOrNull { it.id == id }

    private val storage: GameStorage by lazy { GameStorage(context) }

    fun scheduleEpochDate(): LocalDate =
        runCatching { LocalDate.parse(schedule.epochDate) }.getOrDefault(LocalDate.of(2026, 12, 25))

    fun dailyIssue(mode: PostcardMode, date: LocalDate = LocalDate.now()): Pair<ScheduledIssue, List<PostcardEntry>> {
        val cards = allCards(mode)
        val epoch = scheduleEpochDate()
        return pickDailyDeck(
            cards = cards,
            date = date,
            epochDate = epoch,
            cardsPerIssue = schedule.cardsPerIssue,
            installationSeed = storage.getInstallationSeed(),
        )
    }

    companion object {
        private val ISSUE_TITLES = listOf(
            "Postcards from Four Horizons",
            "Salt, Stone & Twilight",
            "Harbors, Ridges & Old Towns",
            "Letters Across the Meridian",
            "Sunlit Spires & Distant Coasts",
            "Compass & Cobblestone",
            "Winds Over Six Continents",
            "Golden Hour Dispatches",
            "Islands, Peaks & Crossroads",
            "Postmarks from Afar",
            "Atlas of Hidden Corners",
            "Dawn Over the Archipelago",
            "Canyons, Bridges & Bays",
            "Airmail from the Equator",
            "Lanterns, Cliffs & Valleys",
            "Voyages in Five Stamps",
        )

        fun pickDailyDeck(
            cards: List<PostcardEntry>,
            date: LocalDate,
            epochDate: LocalDate = LocalDate.of(2026, 12, 25),
            cardsPerIssue: Int = 5,
            installationSeed: Long,
        ): Pair<ScheduledIssue, List<PostcardEntry>> {
            val pool = cards.sortedBy { it.id }
            val count = cardsPerIssue.coerceAtMost(pool.size).coerceAtLeast(0)
            val dayDelta = ChronoUnit.DAYS.between(epochDate, date)
            val issueNum = (dayDelta + 1).coerceAtLeast(1).toInt()
            val dateIso = date.toString()

            if (count == 0) {
                return ScheduledIssue(issueNum, dateIso, ISSUE_TITLES.first(), emptyList()) to emptyList()
            }

            // Partition the entire catalog into non-overlapping daily slices per cycle
            // so all cards appear once in a unique per-installation order before repeating.
            val issuesPerCycle = (pool.size / count).coerceAtLeast(1)
            val zeroBasedDay = Math.floorMod(dayDelta, Long.MAX_VALUE)
            val cycleIndex = zeroBasedDay / issuesPerCycle
            val slotInCycle = (zeroBasedDay % issuesPerCycle).toInt()

            val cycleSeed = installationSeed xor (cycleIndex * 0x9E3779B97F4A7C15uL.toLong())
            val shuffledPool = weightedShuffle(pool, Random(cycleSeed))
            val startIdx = slotInCycle * count
            val picked = shuffledPool.subList(startIdx, (startIdx + count).coerceAtMost(shuffledPool.size))

            val titleSeed = installationSeed xor dateIso.hashCode().toLong()
            val titleIdx = Math.floorMod(titleSeed, ISSUE_TITLES.size.toLong()).toInt()
            val issue = ScheduledIssue(
                issueNumber = issueNum,
                date = dateIso,
                title = ISSUE_TITLES[titleIdx],
                cardIds = picked.map { it.id },
            )
            return issue to picked
        }

        /**
         * Relative selection weight derived from destination popularity tier (catalog difficulty:
         * 1 = iconic/world-famous, 2 = well-known, 3 = hidden gem) and optional [filter].
         */
        fun popularityWeight(
            card: PostcardEntry,
            filter: PopularityFilter = PopularityFilter.BALANCED,
        ): Double = when (filter) {
            PopularityFilter.CLASSIC_HITS -> when (card.difficulty) {
                1 -> 12.0
                2 -> 2.0
                3 -> 0.35
                else -> if (card.difficulty < 1) 12.0 else 0.2
            }
            PopularityFilter.BALANCED -> when (card.difficulty) {
                1 -> 6.0
                2 -> 2.5
                3 -> 1.0
                else -> if (card.difficulty < 1) 6.0 else 0.7
            }
            PopularityFilter.HIDDEN_GEMS -> when (card.difficulty) {
                1 -> 1.0
                2 -> 2.5
                3 -> 6.0
                else -> if (card.difficulty < 1) 0.7 else 6.0
            }
        }

        /**
         * Orders [cards] via Efraimidis-Spirakis weighted sampling without replacement
         * (key = -ln(U) / weight, sorted ascending). More popular destinations appear
         * more frequently in top-N decks and earlier across full cycles, while every
         * card keeps a non-zero chance of appearing with no duplicates.
         */
        fun weightedShuffle(
            cards: List<PostcardEntry>,
            random: Random = Random.Default,
            filter: PopularityFilter = PopularityFilter.BALANCED,
        ): List<PostcardEntry> {
            if (cards.size <= 1) return cards
            return cards
                .map { card ->
                    val weight = popularityWeight(card, filter).coerceAtLeast(0.01)
                    val u = random.nextDouble().coerceIn(1e-12, 1.0)
                    card to (-ln(u) / weight)
                }
                .sortedBy { it.second }
                .map { it.first }
        }

        /**
         * Builds a targeted "Review Misses" drill from the player's lowest-scoring /
         * farthest-off stamped postcards, falling back to unstamped cards from their
         * toughest continent when fewer than [count] misses exist.
         */
        fun buildWeakestCardsDeck(
            cards: List<PostcardEntry>,
            album: Map<String, AlbumRecord>,
            count: Int = 5,
            random: Random = Random.Default,
        ): List<PostcardEntry> {
            if (cards.isEmpty() || count <= 0) return emptyList()
            val cardById = cards.associateBy { it.id }
            val stampedEntries = album.values
                .mapNotNull { rec -> cardById[rec.cardId]?.let { it to rec } }
                .sortedWith(
                    compareBy<Pair<PostcardEntry, AlbumRecord>> { it.second.bestScore }
                        .thenByDescending { it.second.bestDistanceKm }
                        .thenBy { it.first.id },
                )

            val misses = stampedEntries.filter { it.second.bestScore < 850 }
            val picked = misses.take(count).map { it.first }.toMutableList()
            if (picked.size < count) {
                val usedIds = picked.map { it.id }.toSet()
                // Find toughest continent so padding drills weak regions first
                val toughestContinent = stampedEntries
                    .groupBy { it.first.continent }
                    .mapValues { (_, list) -> list.map { it.second.bestScore }.average() }
                    .minByOrNull { it.value }
                    ?.key
                val remaining = cards.filterNot { usedIds.contains(it.id) || album.containsKey(it.id) }
                val sameRegion = if (toughestContinent != null) {
                    weightedShuffle(remaining.filter { it.continent.equals(toughestContinent, ignoreCase = true) }, random)
                } else {
                    emptyList()
                }
                for (c in sameRegion) {
                    if (picked.size >= count) break
                    picked.add(c)
                }
                if (picked.size < count) {
                    val already = picked.map { it.id }.toSet()
                    val fallback = weightedShuffle(cards.filterNot { already.contains(it.id) }, random)
                    picked.addAll(fallback.take(count - picked.size))
                }
            }
            return picked.take(count)
        }

        fun weakestCardsCount(album: Map<String, AlbumRecord>): Int =
            album.values.count { it.bestScore < 850 }

        fun unstampedCardsCount(cards: List<PostcardEntry>, album: Map<String, AlbumRecord>): Int =
            cards.count { !album.containsKey(it.id) }

        /**
         * Builds a practice deck prioritizing destinations the player has not yet stamped in their Passport,
         * falling back to lowest-scoring cards if every destination has already been visited.
         */
        fun buildUnstampedExplorerDeck(
            cards: List<PostcardEntry>,
            album: Map<String, AlbumRecord>,
            count: Int = 5,
            filter: PopularityFilter = PopularityFilter.BALANCED,
            random: Random = Random.Default,
        ): List<PostcardEntry> {
            val unstamped = cards.filterNot { album.containsKey(it.id) }
            val picked = weightedShuffle(unstamped, random = random, filter = filter).take(count).toMutableList()
            if (picked.size < count) {
                val pickedIds = picked.map { it.id }.toSet()
                val fallback = cards
                    .filterNot { pickedIds.contains(it.id) }
                    .sortedBy { album[it.id]?.bestScore ?: 0 }
                    .take(count - picked.size)
                picked.addAll(fallback)
            }
            return picked.take(count)
        }

        fun seasonalProgress(
            cards: List<PostcardEntry>,
            album: Map<String, AlbumRecord>,
            collection: SeasonalCollection,
        ): Pair<Int, Int> {
            val matching = cards.filter { collection.matches(it) }
            val stamped = matching.count { album.containsKey(it.id) }
            return stamped to collection.targetStamps.coerceAtMost(matching.size.coerceAtLeast(1))
        }

        fun matchesRegion(continent: String, region: String?): Boolean {
            if (region.isNullOrBlank() || region.equals("All", ignoreCase = true)) return true
            if (region.equals("Americas", ignoreCase = true)) {
                return continent.equals("North America", ignoreCase = true) ||
                    continent.equals("South America", ignoreCase = true) ||
                    continent.equals("Americas", ignoreCase = true)
            }
            return continent.equals(region, ignoreCase = true)
        }
    }

    fun randomPracticeDeck(
        mode: PostcardMode,
        count: Int = 5,
        filter: PopularityFilter = PopularityFilter.BALANCED,
    ): List<PostcardEntry> {
        return weightedShuffle(allCards(mode), filter = filter).take(count)
    }

    fun practiceDeckByRegion(
        mode: PostcardMode,
        region: String?,
        count: Int = 5,
        filter: PopularityFilter = PopularityFilter.BALANCED,
    ): List<PostcardEntry> {
        val all = allCards(mode)
        val filtered = all.filter { matchesRegion(it.continent, region) }
        return weightedShuffle(if (filtered.isNotEmpty()) filtered else all, filter = filter).take(count)
    }

    fun weakestCardsDeck(
        mode: PostcardMode,
        album: Map<String, AlbumRecord>,
        count: Int = 5,
    ): List<PostcardEntry> {
        return buildWeakestCardsDeck(allCards(mode), album, count = count)
    }

    fun unstampedExplorerDeck(
        mode: PostcardMode,
        album: Map<String, AlbumRecord>,
        count: Int = 5,
        filter: PopularityFilter = PopularityFilter.BALANCED,
    ): List<PostcardEntry> {
        return buildUnstampedExplorerDeck(allCards(mode), album, count = count, filter = filter)
    }

    fun seasonalDeck(
        mode: PostcardMode,
        collection: SeasonalCollection,
        count: Int = 5,
        filter: PopularityFilter = PopularityFilter.BALANCED,
    ): List<PostcardEntry> {
        val all = allCards(mode)
        val matching = all.filter { collection.matches(it) }
        val pool = if (matching.size >= count) matching else all
        return weightedShuffle(pool, filter = filter).take(count)
    }

    fun journeyDeck(mode: PostcardMode, expedition: com.xx.wishyouwere.game.JourneyExpedition): List<PostcardEntry> {
        val all = allCards(mode)
        val used = mutableSetOf<String>()
        val picked = mutableListOf<PostcardEntry>()
        for (country in expedition.seedCountries) {
            val candidates = all.filter { it.country.equals(country, ignoreCase = true) && !used.contains(it.id) }
            val match = weightedShuffle(candidates).firstOrNull()
            if (match != null) {
                picked.add(match)
                used.add(match.id)
            }
        }
        if (picked.size < 7) {
            val extra = weightedShuffle(all.filterNot { used.contains(it.id) }).take(7 - picked.size)
            picked.addAll(extra)
        }
        return picked.take(7)
    }

    fun weeklyTournamentDeck(mode: PostcardMode, date: LocalDate = LocalDate.now()): List<PostcardEntry> {
        return com.xx.wishyouwere.game.WeeklyTournament.buildSharedDeck(allCards(mode), date)
    }

    fun survivalDeck(
        mode: PostcardMode,
        filter: PopularityFilter = PopularityFilter.BALANCED,
    ): List<PostcardEntry> {
        return weightedShuffle(allCards(mode), filter = filter)
            .take(com.xx.wishyouwere.game.SurvivalRules.SURVIVAL_DECK_SIZE)
    }

    fun themedDeck(
        mode: PostcardMode,
        pack: ThemedDeckPack,
        count: Int = 5,
        filter: PopularityFilter = PopularityFilter.BALANCED,
    ): List<PostcardEntry> {
        val all = allCards(mode)
        val filtered = if (pack.isExpert) {
            all.filter { it.difficulty >= 3 }
        } else {
            all.filter { card ->
                card.themes.any { t -> pack.themeTokens.contains(t.lowercase()) }
            }
        }
        return weightedShuffle(if (filtered.size >= count) filtered else all, filter = filter).take(count)
    }

    fun deckFromSeed(mode: PostcardMode, seedStr: String, count: Int = 5): List<PostcardEntry> {
        val cards = allCards(mode).sortedBy { it.id }
        if (cards.isEmpty()) return emptyList()
        val seedNum = seedStr.trim().uppercase().hashCode().toLong()
        return weightedShuffle(cards, Random(seedNum)).take(count)
    }

    fun generateSeedCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars.random() }.joinToString("")
    }
}
