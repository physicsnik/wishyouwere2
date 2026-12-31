package com.xx.wishyouwere.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit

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

    fun dailyIssue(mode: PostcardMode, date: LocalDate = LocalDate.now()): Pair<ScheduledIssue, List<PostcardEntry>> {
        val cards = allCards(mode)
        val epoch = runCatching { LocalDate.parse(schedule.epochDate) }.getOrDefault(LocalDate.of(2026, 12, 25))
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
            val shuffledPool = pool.shuffled(kotlin.random.Random(cycleSeed))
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

    fun randomPracticeDeck(mode: PostcardMode, count: Int = 5): List<PostcardEntry> {
        return allCards(mode).shuffled().take(count)
    }

    fun practiceDeckByRegion(mode: PostcardMode, region: String?, count: Int = 5): List<PostcardEntry> {
        val all = allCards(mode)
        val filtered = all.filter { matchesRegion(it.continent, region) }
        return (if (filtered.isNotEmpty()) filtered else all).shuffled().take(count)
    }

    fun journeyDeck(mode: PostcardMode, expedition: com.xx.wishyouwere.game.JourneyExpedition): List<PostcardEntry> {
        val all = allCards(mode)
        val used = mutableSetOf<String>()
        val picked = mutableListOf<PostcardEntry>()
        for (country in expedition.seedCountries) {
            val match = all.filter { it.country.equals(country, ignoreCase = true) && !used.contains(it.id) }.randomOrNull()
            if (match != null) {
                picked.add(match)
                used.add(match.id)
            }
        }
        if (picked.size < 7) {
            val extra = all.filterNot { used.contains(it.id) }.shuffled().take(7 - picked.size)
            picked.addAll(extra)
        }
        return picked.take(7)
    }

    fun weeklyTournamentDeck(mode: PostcardMode, date: LocalDate = LocalDate.now()): List<PostcardEntry> {
        return com.xx.wishyouwere.game.WeeklyTournament.buildSharedDeck(allCards(mode), date)
    }

    fun survivalDeck(mode: PostcardMode): List<PostcardEntry> {
        return allCards(mode).shuffled().take(40)
    }

    fun themedDeck(mode: PostcardMode, pack: ThemedDeckPack, count: Int = 5): List<PostcardEntry> {
        val all = allCards(mode)
        val filtered = if (pack.isExpert) {
            all.filter { it.difficulty >= 3 }
        } else {
            all.filter { card ->
                card.themes.any { t -> pack.themeTokens.contains(t.lowercase()) }
            }
        }
        return (if (filtered.size >= count) filtered else all).shuffled().take(count)
    }

    fun deckFromSeed(mode: PostcardMode, seedStr: String, count: Int = 5): List<PostcardEntry> {
        val cards = allCards(mode).sortedBy { it.id }
        if (cards.isEmpty()) return emptyList()
        val seedNum = seedStr.trim().uppercase().hashCode().toLong()
        val rng = java.util.Random(seedNum)
        return cards.shuffled(rng).take(count)
    }

    fun generateSeedCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars.random() }.joinToString("")
    }
}
