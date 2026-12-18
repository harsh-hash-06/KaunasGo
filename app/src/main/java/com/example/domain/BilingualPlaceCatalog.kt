package com.example.domain

import com.example.data.firestore.SavedPlace
import com.example.data.model.PlaceLocation
import com.example.data.model.TransitStop
import java.text.Normalizer
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Enriches authentic Kaunas GTFS stops from `kaunas_gtfs_seed.json` with verified
 * English translations, Lithuanian spelling variants, and diacritic-insensitive search
 * matching, without inventing fake places or altering real coordinates.
 */
object BilingualPlaceCatalog {

    private data class PlaceTranslationEntry(
        val nameEn: String,
        val aliases: List<String> = emptyList(),
    )

    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonAlnumRegex = Regex("[^a-z0-9]+")
    private val platformSuffixRegex = Regex("\\s+([A-F]|-[12])$")

    /**
     * Exact curated translations for real GTFS stop bases present in `kaunas_gtfs_seed.json`.
     * Keys are normalized via [normalizeForSearch] after stripping trailing GTFS platform letters.
     */
    private val exactEntries: Map<String, PlaceTranslationEntry> = listOf(
        "gelezinkelio stotis" to PlaceTranslationEntry(
            nameEn = "Kaunas Railway Station",
            aliases = listOf(
                "Kauno geležinkelio stotis",
                "Railway Station",
                "Train Station",
                "Kaunas Train Station",
                "Central Railway Station",
                "Stotis",
            ),
        ),
        "autobusų stotis" to PlaceTranslationEntry(
            nameEn = "Kaunas Bus Station",
            aliases = listOf(
                "Kauno autobusų stotis",
                "Bus Station",
                "Kaunas Coach Station",
                "Coach Station",
                "Central Bus Station",
                "Bus Terminal",
            ),
        ),
        "kauno oro uostas" to PlaceTranslationEntry(
            nameEn = "Kaunas Airport",
            aliases = listOf(
                "Airport",
                "Kaunas International Airport",
                "KUN Airport",
                "Karmelava Airport",
                "Oro uostas",
            ),
        ),
        "oro uosto g." to PlaceTranslationEntry(
            nameEn = "Airport Street",
            aliases = listOf("Airport St.", "Airport Road", "Oro uosto gatvė"),
        ),
        "kauno pilis" to PlaceTranslationEntry(
            nameEn = "Kaunas Castle",
            aliases = listOf(
                "Castle",
                "Old Town Castle",
                "Kaunas Old Town",
                "Senamiestis",
            ),
        ),
        "laisves aleja" to PlaceTranslationEntry(
            nameEn = "Freedom Avenue",
            aliases = listOf(
                "Liberty Avenue",
                "Laisves Alley",
                "Laisves Aleja",
                "Kaunas City Centre",
                "City Center",
                "City Centre",
                "Centras",
            ),
        ),
        "vilniaus g." to PlaceTranslationEntry(
            nameEn = "Vilnius Street",
            aliases = listOf(
                "Vilnius St.",
                "Kaunas Old Town",
                "Old Town",
                "Senamiestis",
                "Vilniaus gatvė",
            ),
        ),
        "klinikos" to PlaceTranslationEntry(
            nameEn = "Kaunas Clinics (LSMU Hospital)",
            aliases = listOf(
                "Kauno klinikos",
                "Clinics",
                "Kaunas Clinics",
                "LSMU Hospital",
                "University Hospital",
                "Hospital",
            ),
        ),
        "kauno ligonine" to PlaceTranslationEntry(
            nameEn = "Kaunas Hospital",
            aliases = listOf("Hospital", "Kaunas City Hospital"),
        ),
        "onkologijos ligonine" to PlaceTranslationEntry(
            nameEn = "Oncology Hospital",
            aliases = listOf("Kaunas Oncology Hospital", "Hospital"),
        ),
        "romainiu ligonine" to PlaceTranslationEntry(
            nameEn = "Romainiai Hospital",
            aliases = listOf("Romainiai Tuberculosis Hospital", "Hospital"),
        ),
        "slaugos ligonine" to PlaceTranslationEntry(
            nameEn = "Nursing Hospital",
            aliases = listOf("Care Hospital", "Hospital"),
        ),
        "k. griniaus ligonine" to PlaceTranslationEntry(
            nameEn = "K. Grinius Hospital",
            aliases = listOf("Kazys Grinius Hospital", "Hospital"),
        ),
        "akiu klinika" to PlaceTranslationEntry(
            nameEn = "Eye Clinic",
            aliases = listOf("Ophthalmology Clinic", "Clinic"),
        ),
        "kauno ix forto muziejus" to PlaceTranslationEntry(
            nameEn = "Kaunas Ninth Fort Museum",
            aliases = listOf(
                "Ninth Fort Museum",
                "9th Fort Museum",
                "IX Fort",
                "9th Fort",
                "9-ojo forto muziejus",
            ),
        ),
        "9-ojo forto muziejus" to PlaceTranslationEntry(
            nameEn = "Ninth Fort Museum",
            aliases = listOf(
                "9th Fort Museum",
                "Kaunas Ninth Fort Museum",
                "IX Fort",
                "9th Fort",
                "Kauno IX forto muziejus",
            ),
        ),
        "atominio bunkerio muziejus" to PlaceTranslationEntry(
            nameEn = "Atomic Bunker Museum",
            aliases = listOf("KGB Atomic Bunker", "Bunker Museum", "Museum"),
        ),
        "s. neries muziejus" to PlaceTranslationEntry(
            nameEn = "Salomeja Neris Museum",
            aliases = listOf("S. Neris Museum", "Museum"),
        ),
        "botanikos sodas" to PlaceTranslationEntry(
            nameEn = "Kaunas Botanical Garden",
            aliases = listOf(
                "Botanical Garden",
                "VDU Botanical Garden",
                "Kauno botanikos sodas",
            ),
        ),
        "zoologijos sodas" to PlaceTranslationEntry(
            nameEn = "Kaunas Zoo",
            aliases = listOf(
                "Lithuanian Zoo",
                "Zoological Garden",
                "Zoo",
                "Kauno zoologijos sodas",
            ),
        ),
        "aleksoto funikulierius" to PlaceTranslationEntry(
            nameEn = "Aleksotas Funicular",
            aliases = listOf(
                "Funicular",
                "Aleksotas Hill",
                "Aleksotas Observation Deck",
            ),
        ),
        "muzikinis teatras" to PlaceTranslationEntry(
            nameEn = "Kaunas State Musical Theatre",
            aliases = listOf(
                "Musical Theatre",
                "Musical Theater",
                "Kauno muzikinis teatras",
            ),
        ),
        "nacionalinis kauno dramos teatras" to PlaceTranslationEntry(
            nameEn = "National Kaunas Drama Theatre",
            aliases = listOf(
                "Drama Theatre",
                "Drama Theater",
                "Kaunas Drama Theatre",
            ),
        ),
        "vdu zemes ukio akademija" to PlaceTranslationEntry(
            nameEn = "VMU Agriculture Academy",
            aliases = listOf(
                "Vytautas Magnus University Agriculture Academy",
                "Agriculture Academy",
                "VDU Agriculture Academy",
                "Akademija",
            ),
        ),
        "vdu klasikinio ugdymo licejus" to PlaceTranslationEntry(
            nameEn = "VMU Classical Education Lyceum",
            aliases = listOf("VDU Lyceum"),
        ),
        "ktu inzinerijos licejus" to PlaceTranslationEntry(
            nameEn = "KTU Engineering Lyceum",
            aliases = listOf("KTU Lyceum", "Kaunas University of Technology Lyceum"),
        ),
        "universiteto bendrabuciai" to PlaceTranslationEntry(
            nameEn = "University Dormitories",
            aliases = listOf("Student Dormitories", "Dormitories"),
        ),
        "universiteto g." to PlaceTranslationEntry(
            nameEn = "University Street",
            aliases = listOf("University St."),
        ),
        "akademijos miestelis" to PlaceTranslationEntry(
            nameEn = "Academy Campus",
            aliases = listOf("University Campus", "Akademija"),
        ),
        "kauno kolegija" to PlaceTranslationEntry(
            nameEn = "Kaunas University of Applied Sciences",
            aliases = listOf("Kaunas College", "Kauno Kolegija"),
        ),
        "draugystes parkas" to PlaceTranslationEntry(
            nameEn = "Friendship Park",
            aliases = listOf("Park"),
        ),
        "kleboniskio misko parkas" to PlaceTranslationEntry(
            nameEn = "Kleboniskis Forest Park",
            aliases = listOf("Forest Park", "Kleboniskis Park"),
        ),
        "sajungos aikste" to PlaceTranslationEntry(
            nameEn = "Union Square",
            aliases = listOf("Sajunga Square"),
        ),
        "cecenijos aikste" to PlaceTranslationEntry(
            nameEn = "Chechnya Square",
            aliases = listOf("Cecenia Square"),
        ),
        "vytauto didziojo tiltas" to PlaceTranslationEntry(
            nameEn = "Vytautas the Great Bridge",
            aliases = listOf("Aleksotas Bridge", "Old Town Bridge"),
        ),
        "simono daukanto tiltas" to PlaceTranslationEntry(
            nameEn = "Simonas Daukantas Bridge",
            aliases = listOf("Nemunas Island Bridge", "Zalgiris Arena Bridge", "Zalgiris Arena"),
        ),
        "m. k. ciurlionio tiltas" to PlaceTranslationEntry(
            nameEn = "M. K. Ciurlionis Bridge",
            aliases = listOf("Ciurlionis Bridge"),
        ),
        "p. vileisio tiltas" to PlaceTranslationEntry(
            nameEn = "Petras Vileisis Bridge",
            aliases = listOf("Vilijampole Bridge"),
        ),
        "pesciuju tiltas" to PlaceTranslationEntry(
            nameEn = "Pedestrian Bridge",
            aliases = listOf("Footbridge"),
        ),
        "gelezinkelio tiltas" to PlaceTranslationEntry(
            nameEn = "Railway Bridge",
            aliases = listOf("Train Bridge"),
        ),
        "varniu tiltas" to PlaceTranslationEntry(
            nameEn = "Varniai Bridge",
        ),
        "karaliaus mindaugo pr." to PlaceTranslationEntry(
            nameEn = "King Mindaugas Avenue",
            aliases = listOf("King Mindaugas Ave.", "Mindaugas Avenue"),
        ),
        "savanoriu pr." to PlaceTranslationEntry(
            nameEn = "Volunteers Avenue",
            aliases = listOf("Savanoriai Avenue", "Savanoriu Ave."),
        ),
        "taikos pr." to PlaceTranslationEntry(
            nameEn = "Peace Avenue",
            aliases = listOf("Taikos Ave.", "Taikos prospektas"),
        ),
        "pramones pr." to PlaceTranslationEntry(
            nameEn = "Industry Avenue",
            aliases = listOf("Pramones Ave.", "Pramones prospektas"),
        ),
        "gedimino g." to PlaceTranslationEntry(
            nameEn = "Gediminas Street",
            aliases = listOf("Gediminas St.", "Gedimino gatvė"),
        ),
        "vytauto g." to PlaceTranslationEntry(
            nameEn = "Vytautas Street",
            aliases = listOf("Vytautas St.", "Vytauto gatvė"),
        ),
        "k. petrausko" to PlaceTranslationEntry(
            nameEn = "K. Petrauskas Street",
            aliases = listOf("Petrauskas St.", "Azuolynas", "Oak Grove Park", "K. Petrausko gatvė"),
        ),
        "urmas" to PlaceTranslationEntry(
            nameEn = "Urmas Market",
            aliases = listOf("Urmas Shopping Town", "Urmo turgus"),
        ),
        "urmo turgus" to PlaceTranslationEntry(
            nameEn = "Urmas Market",
            aliases = listOf("Urmas Shopping Town", "Urmas"),
        ),
        "urmo turgaus aikstele" to PlaceTranslationEntry(
            nameEn = "Urmas Market Square",
            aliases = listOf("Urmas Market", "Urmas Parking"),
        ),
        "mega" to PlaceTranslationEntry(
            nameEn = "Mega Shopping Centre",
            aliases = listOf("Mega Mall", "Mega Shopping Center"),
        ),
        "turgaviete" to PlaceTranslationEntry(
            nameEn = "Central Market",
            aliases = listOf("Market", "Turgus"),
        ),
        "kalnieciu turgaviete" to PlaceTranslationEntry(
            nameEn = "Kalnieciai Market",
            aliases = listOf("Kalnieciai Bazaar"),
        ),
        "vilijampoles turgaviete" to PlaceTranslationEntry(
            nameEn = "Vilijampole Market",
        ),
        "aleksoto poliklinika" to PlaceTranslationEntry(
            nameEn = "Aleksotas Polyclinic",
            aliases = listOf("Aleksotas Clinic"),
        ),
        "silainiu poliklinika" to PlaceTranslationEntry(
            nameEn = "Silainiai Polyclinic",
            aliases = listOf("Silainiai Clinic"),
        ),
        "sanciu poliklinika" to PlaceTranslationEntry(
            nameEn = "Sanciai Polyclinic",
            aliases = listOf("Sanciai Clinic"),
        ),
        "kalnieciu poliklinika" to PlaceTranslationEntry(
            nameEn = "Kalnieciai Polyclinic",
            aliases = listOf("Kalnieciai Clinic"),
        ),
        "baznycia" to PlaceTranslationEntry(
            nameEn = "Church",
        ),
        "svc. jezaus sirdies baznycia" to PlaceTranslationEntry(
            nameEn = "Sacred Heart of Jesus Church",
            aliases = listOf("Sanciai Church"),
        ),
        "skubios pagalbos centras" to PlaceTranslationEntry(
            nameEn = "Emergency Care Centre",
            aliases = listOf("Emergency Center"),
        ),
        "biuru centras" to PlaceTranslationEntry(
            nameEn = "Office Centre",
            aliases = listOf("Business Center"),
        ),
        "technologiju mokymo centras" to PlaceTranslationEntry(
            nameEn = "Technology Training Centre",
            aliases = listOf("Technology Training Center"),
        ),
        "ramuciu kulturos centras" to PlaceTranslationEntry(
            nameEn = "Ramuciai Culture Centre",
            aliases = listOf("Ramuciai Cultural Center"),
        ),
        "centrine g." to PlaceTranslationEntry(
            nameEn = "Central Street",
            aliases = listOf("Central St."),
        ),
        "parko g." to PlaceTranslationEntry(
            nameEn = "Park Street",
            aliases = listOf("Park St."),
        ),
        "tilto g." to PlaceTranslationEntry(
            nameEn = "Bridge Street",
            aliases = listOf("Bridge St."),
        ),
        "gelezinkelio pervaza" to PlaceTranslationEntry(
            nameEn = "Railway Crossing",
            aliases = listOf("Train Crossing"),
        ),
        "studentu skveras" to PlaceTranslationEntry(
            nameEn = "Students Square",
            aliases = listOf("Student Square"),
        ),
        "studentu g." to PlaceTranslationEntry(
            nameEn = "Students Street",
            aliases = listOf("Student Street", "Studentu St."),
        ),
    ).associate { (key, value) -> normalizeForSearch(key) to value }

    private data class SuffixRule(
        val ltSuffixNorm: String,
        val enSuffix: String,
        val extraAliases: List<String> = emptyList(),
    )

    private val suffixRules: List<SuffixRule> = listOf(
        SuffixRule("gelezinkelio stotis", "Railway Station", listOf("Train Station")),
        SuffixRule("autobusu stotis", "Bus Station", listOf("Coach Station")),
        SuffixRule("oro uostas", "Airport"),
        SuffixRule("ligonine", "Hospital"),
        SuffixRule("poliklinika", "Polyclinic", listOf("Clinic")),
        SuffixRule("gimnazija", "Gymnasium", listOf("High School")),
        SuffixRule("progimnazija", "Progymnasium", listOf("School")),
        SuffixRule("vidurine mokykla", "Secondary School", listOf("School")),
        SuffixRule("mokykla", "School"),
        SuffixRule("muziejus", "Museum"),
        SuffixRule("baznycia", "Church"),
        SuffixRule("kapines", "Cemetery"),
        SuffixRule("turgaviete", "Market"),
        SuffixRule("turgus", "Market"),
        SuffixRule("aikstele", "Square"),
        SuffixRule("aikste", "Square"),
        SuffixRule("parkas", "Park"),
        SuffixRule("tiltas", "Bridge"),
        SuffixRule("sodas", "Garden"),
        SuffixRule("aleja", "Avenue", listOf("Alley")),
    )

    fun normalizeForSearch(raw: String): String {
        if (raw.isBlank()) return ""
        val decomposed = Normalizer.normalize(raw.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        val noMarks = combiningMarksRegex.replace(decomposed, "")
            .replace('ł', 'l')
            .replace('đ', 'd')
        return nonAlnumRegex.replace(noMarks, " ").trim()
    }

    fun stripPlatformSuffix(name: String): String {
        return name.trim().replace(platformSuffixRegex, "").trim()
    }

    fun translateNameToEnglish(ltName: String): String? {
        val baseLt = stripPlatformSuffix(ltName)
        val norm = normalizeForSearch(baseLt)
        if (norm.isEmpty()) return null

        exactEntries[norm]?.let { return it.nameEn }

        for (rule in suffixRules) {
            if (norm.endsWith(" ${rule.ltSuffixNorm}")) {
                val baseWords = baseLt.split(Regex("\\s+"))
                val suffixWordCount = rule.ltSuffixNorm.split(" ").size
                if (baseWords.size > suffixWordCount) {
                    val prefix = baseWords.dropLast(suffixWordCount).joinToString(" ")
                    return "$prefix ${rule.enSuffix}".trim()
                }
            }
        }

        // Standard Lithuanian street abbreviations at end ("g.", "pr.", "pl.", "al.")
        return when {
            baseLt.endsWith(" g.") -> baseLt.removeSuffix(" g.").trim() + " St."
            baseLt.endsWith(" pr.") -> baseLt.removeSuffix(" pr.").trim() + " Ave."
            baseLt.endsWith(" pl.") -> baseLt.removeSuffix(" pl.").trim() + " Hwy"
            baseLt.endsWith(" al.") -> baseLt.removeSuffix(" al.").trim() + " Ave."
            else -> null
        }
    }

    fun aliasesForStop(ltName: String): List<String> {
        val baseLt = stripPlatformSuffix(ltName)
        val norm = normalizeForSearch(baseLt)
        val out = LinkedHashSet<String>()
        if (!baseLt.equals(ltName.trim(), ignoreCase = true)) {
            out.add(baseLt)
        }
        exactEntries[norm]?.let { entry ->
            out.add(entry.nameEn)
            out.addAll(entry.aliases)
        }
        for (rule in suffixRules) {
            if (norm.endsWith(" ${rule.ltSuffixNorm}")) {
                val baseWords = baseLt.split(Regex("\\s+"))
                val suffixWordCount = rule.ltSuffixNorm.split(" ").size
                if (baseWords.size > suffixWordCount) {
                    val prefix = baseWords.dropLast(suffixWordCount).joinToString(" ")
                    out.add("$prefix ${rule.enSuffix}".trim())
                    rule.extraAliases.forEach { extra -> out.add("$prefix $extra".trim()) }
                }
            }
        }
        when {
            baseLt.endsWith(" g.") -> out.add(baseLt.removeSuffix(" g.").trim() + " Street")
            baseLt.endsWith(" pr.") -> out.add(baseLt.removeSuffix(" pr.").trim() + " Avenue")
            baseLt.endsWith(" pl.") -> out.add(baseLt.removeSuffix(" pl.").trim() + " Highway")
            baseLt.endsWith(" al.") -> {
                val root = baseLt.removeSuffix(" al.").trim()
                out.add("$root Avenue")
                out.add("$root Alley")
            }
        }
        return out.toList()
    }

    fun enrichStop(stop: TransitStop): TransitStop {
        val nameEn = stop.nameEn ?: translateNameToEnglish(stop.name)
        val aliases = if (stop.aliases.isNotEmpty()) {
            (stop.aliases + aliasesForStop(stop.name)).distinct()
        } else {
            aliasesForStop(stop.name)
        }
        return stop.copy(nameEn = nameEn, aliases = aliases)
    }

    fun enrichPlaceLocation(place: PlaceLocation): PlaceLocation {
        val inferredEn = place.nameEn ?: translateNameToEnglish(place.name)
        return if (inferredEn != null && inferredEn != place.nameEn) {
            place.copy(nameEn = inferredEn)
        } else {
            place
        }
    }

    fun enrichSavedPlace(place: SavedPlace, knownStops: List<TransitStop> = emptyList()): SavedPlace {
        val currentLt = place.nameLt.trim()
        val currentEn = place.nameEn.trim()
        if (currentLt.isNotEmpty() && currentEn.isNotEmpty()) return place

        // Try resolving bilingual pair from catalog or nearby GTFS stop
        val matchedStop = knownStops.firstOrNull { stop ->
            haversineMeters(place.latitude, place.longitude, stop.latitude, stop.longitude) <= 120.0 &&
                (
                    normalizeForSearch(stripPlatformSuffix(stop.name)) == normalizeForSearch(stripPlatformSuffix(place.name)) ||
                        normalizeForSearch(stop.nameEn.orEmpty()) == normalizeForSearch(place.name)
                    )
        }?.let(::enrichStop)

        if (matchedStop != null) {
            val baseLt = stripPlatformSuffix(matchedStop.name)
            return place.copy(
                nameLt = currentLt.ifEmpty { baseLt },
                nameEn = currentEn.ifEmpty { matchedStop.nameEn.orEmpty() },
            )
        }

        val normName = normalizeForSearch(stripPlatformSuffix(place.name))
        val byEnLookup = exactEntries.entries.firstOrNull { (_, entry) ->
            normalizeForSearch(entry.nameEn) == normName ||
                entry.aliases.any { normalizeForSearch(it) == normName }
        }
        if (byEnLookup != null) {
            val matchingAddressLt = place.address.substringBefore(" • ").trim()
            val inferredLt = currentLt.ifEmpty {
                matchingAddressLt.takeIf { normalizeForSearch(stripPlatformSuffix(it)) == byEnLookup.key }
                    ?: stripPlatformSuffix(place.address.substringBefore(" • ").trim()).takeIf {
                        it.isNotBlank() && it != "Kaunas" && !it.equals(place.name, ignoreCase = true)
                    }
                    ?: place.name
            }
            return place.copy(
                nameLt = inferredLt,
                nameEn = currentEn.ifEmpty { byEnLookup.value.nameEn },
            )
        }

        val directEn = translateNameToEnglish(place.name)
        return place.copy(
            nameLt = currentLt.ifEmpty { place.name },
            nameEn = currentEn.ifEmpty { directEn.orEmpty() },
        )
    }

    private data class ScoredStop(
        val stop: TransitStop,
        val score: Int,
        val baseNorm: String,
    )

    /**
     * Searches across Lithuanian name, base Lithuanian name, English translation,
     * and aliases with diacritic folding, multi-token matching, and physical-location deduplication.
     */
    fun searchStops(
        stops: List<TransitStop>,
        query: String,
        limit: Int = 60,
        deduplicatePhysicalLocations: Boolean = true,
    ): List<TransitStop> {
        val enriched = stops.map(::enrichStop)
        val qNorm = normalizeForSearch(query)

        val candidates: List<ScoredStop> = if (qNorm.isEmpty()) {
            enriched.map { stop ->
                val base = stripPlatformSuffix(stop.name)
                val baseNorm = normalizeForSearch(base)
                val priority = when {
                    baseNorm in FEATURED_STOP_PRIORITY -> FEATURED_STOP_PRIORITY[baseNorm]!!
                    stop.stopId.startsWith("62_") -> 100
                    else -> 200
                }
                ScoredStop(stop = stop, score = priority, baseNorm = baseNorm)
            }.sortedWith(
                compareBy<ScoredStop> { it.score }
                    .thenBy { platformOrder(it.stop.name) }
                    .thenBy { it.stop.name },
            )
        } else {
            val tokens = qNorm.split(" ").filter { it.isNotBlank() }
            enriched.mapNotNull { stop ->
                val baseLt = stripPlatformSuffix(stop.name)
                val baseNorm = normalizeForSearch(baseLt)
                val fullLtNorm = normalizeForSearch(stop.name)
                val enNorm = normalizeForSearch(stop.nameEn.orEmpty())
                val aliasNorms = stop.aliases.map(::normalizeForSearch).filter { it.isNotEmpty() }

                val allFields = buildList {
                    if (enNorm.isNotEmpty()) add(enNorm)
                    if (baseNorm.isNotEmpty()) add(baseNorm)
                    if (fullLtNorm.isNotEmpty()) add(fullLtNorm)
                    addAll(aliasNorms)
                }

                val matchScore = when {
                    allFields.any { it == qNorm } -> 0
                    allFields.any { it.startsWith(qNorm) } -> 10
                    allFields.any { " $it".contains(" $qNorm") } -> 20
                    allFields.any { it.contains(qNorm) } -> 30
                    tokens.size > 1 -> {
                        val combined = allFields.joinToString(" ")
                        if (tokens.all { tok -> combined.contains(tok) }) 40 else -1
                    }
                    else -> -1
                }
                if (matchScore < 0) return@mapNotNull null

                val cityBonus = if (stop.stopId.startsWith("62_")) 0 else 5
                val platformPenalty = platformOrder(stop.name)
                ScoredStop(
                    stop = stop,
                    score = matchScore + cityBonus + platformPenalty,
                    baseNorm = baseNorm,
                )
            }.sortedWith(
                compareBy<ScoredStop> { it.score }
                    .thenBy { it.stop.name },
            )
        }

        if (!deduplicatePhysicalLocations) {
            return candidates.take(limit).map { it.stop }
        }

        val accepted = ArrayList<TransitStop>(minOf(limit, candidates.size))
        val acceptedClusters = ArrayList<Pair<String, TransitStop>>()

        for (candidate in candidates) {
            val stop = candidate.stop
            val duplicate = acceptedClusters.any { (existingBaseNorm, existingStop) ->
                val sameBase = existingBaseNorm == candidate.baseNorm
                val sameName = normalizeForSearch(existingStop.name) == normalizeForSearch(stop.name)
                val dist = haversineMeters(
                    existingStop.latitude,
                    existingStop.longitude,
                    stop.latitude,
                    stop.longitude,
                )
                (sameBase && dist <= 450.0) || (sameName && dist <= 150.0)
            }
            if (!duplicate) {
                val baseName = stripPlatformSuffix(stop.name)
                val canonicalStop = if (baseName != stop.name) {
                    stop.copy(name = baseName)
                } else {
                    stop
                }
                accepted.add(canonicalStop)
                acceptedClusters.add(candidate.baseNorm to stop)
                if (accepted.size >= limit) break
            }
        }
        return accepted
    }

    fun matchesSamePlace(
        aLat: Double,
        aLon: Double,
        aNameLt: String?,
        aNameEn: String?,
        bLat: Double,
        bLon: Double,
        bNameLt: String?,
        bNameEn: String?,
    ): Boolean {
        if (haversineMeters(aLat, aLon, bLat, bLon) <= 120.0) {
            val aNames = listOfNotNull(aNameLt, aNameEn)
                .map { normalizeForSearch(stripPlatformSuffix(it)) }
                .filter { it.isNotEmpty() }
            val bNames = listOfNotNull(bNameLt, bNameEn)
                .map { normalizeForSearch(stripPlatformSuffix(it)) }
                .filter { it.isNotEmpty() }
            if (aNames.isEmpty() || bNames.isEmpty() || aNames.any { it in bNames }) {
                return true
            }
            // Same physical coordinates (< 45m) even if nicknamed
            if (haversineMeters(aLat, aLon, bLat, bLon) <= 45.0) return true
        }
        val aSet = listOfNotNull(aNameLt, aNameEn)
            .map { normalizeForSearch(stripPlatformSuffix(it)) }
            .filter { it.isNotEmpty() }
            .toSet()
        val bSet = listOfNotNull(bNameLt, bNameEn)
            .map { normalizeForSearch(stripPlatformSuffix(it)) }
            .filter { it.isNotEmpty() }
            .toSet()
        if (aSet.any { it in bSet } && haversineMeters(aLat, aLon, bLat, bLon) <= 450.0) {
            return true
        }
        return false
    }

    private fun platformOrder(name: String): Int {
        val trimmed = name.trim()
        return when {
            !platformSuffixRegex.containsMatchIn(trimmed) -> 0
            trimmed.endsWith(" A") -> 1
            trimmed.endsWith(" B") -> 2
            trimmed.endsWith(" C") -> 3
            else -> 4
        }
    }

    private val FEATURED_STOP_PRIORITY: Map<String, Int> = mapOf(
        "gelezinkelio stotis" to 1,
        "kauno pilis" to 2,
        "laisves aleja" to 3,
        "autobusu stotis" to 4,
        "klinikos" to 5,
        "kauno oro uostas" to 6,
        "kauno ix forto muziejus" to 7,
        "botanikos sodas" to 8,
        "zoologijos sodas" to 9,
        "aleksoto funikulierius" to 10,
        "vilniaus g." to 11,
        "mega" to 12,
        "urmas" to 13,
    ).mapKeys { normalizeForSearch(it.key) }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
