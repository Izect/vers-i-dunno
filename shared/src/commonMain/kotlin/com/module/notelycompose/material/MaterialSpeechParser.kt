package com.module.notelycompose.material

import androidx.compose.runtime.Immutable

@Immutable
data class PartialMaterialItem(
    val materialName: String? = null,
    val length: Float? = null,
    val width: Float? = null,
    val height: Float? = null,
    val thickness: Float? = null
)

object MaterialSpeechParser {

    private val KNOWN_MATERIALS = listOf(
        "ordinary portland cement (type 1)", "portland pozzolan cement (type 1p)", "masonry cement", "white cement", "washed sand (s1 / vibro sand)", "crushed gravel (g1 / 3/4\")", "pea gravel (3/8\")", "base course / escombro",
        "waterproofing admixtures (integral powder/liquid)", "waterproofing membranes (elastomeric)", "waterproofing membranes (cementitious)",
        "polyethylene sheet (6-mil vapor barrier)",
        "deformed steel bars (grade 33)", "deformed steel bars (grade 40)", "deformed steel bars (grade 60)", "plain round bars",
        "10 mm rebar", "12 mm rebar", "16 mm rebar", "20 mm rebar", "25 mm rebar", "28 mm rebar", "32 mm rebar",
        "#16 gi tie wire", "welded wire mesh", "rebar chairs / concrete spacers",
        "4-inch chb (400 x 200 x 100 mm)", "5-inch chb (400 x 200 x 125 mm)", "6-inch chb (400 x 200 x 150 mm)", "8-inch chb (400 x 200 x 200 mm)",
        "standard stretcher blocks", "corner / l-blocks", "half-blocks", "u-blocks / lintel blocks",
        "load-bearing chb (high-psi)", "decorative / louvre breeze blocks",
        "phenolic boards (1/2\" or 3/4\", 4' x 8')", "marine plywood (1/4\", 1/2\", 3/4\", 4' x 8')", "coco lumber / good lumber (2\"x2\", 2\"x3\", 2\"x4\")",
        "steel scaffolding (h-frames, cross braces, catwalks)", "shoring jacks",
        "common wire nails (cwn)", "concrete nails", "form oil / release agent",
        "wide flange (w-beams)", "i-beams", "channel bars (c-channels)", "angle bars",
        "tubular steel (square & rectangular tubes)", "c-purlins", "z-purlins", "metal decking (steel deck)",
        "base plates", "gusset plates", "anchor bolts", "welding rods (e6011 / e6013)", "structural bolts",
        "pre-painted gi / galvalume long-span sheets (rib-type, corrugated, tile-span)", "upvc / asa synthetic roof sheets",
        "polycarbonate sheets (solid & twin-wall)", "asphalt shingles", "clay/concrete roof tiles",
        "ridge rolls", "valley gutters", "end/wall flashings", "fascia boards (fiber cement or gi)",
        "roof insulation (double-sided pe aluminum foam, fiberglass wool)",
        "tekscrews with epdm washers", "blind rivets", "elastomeric roof sealant",
        "fiber cement boards (hardiflex - 3.5 mm, 4.5 mm, 6 mm)",
        "gypsum boards (standard, moisture-resistant green board, fire-rated pink board)",
        "pvc ceiling panels / spandrel", "acoustic ceiling tiles (2' x 2', 2' x 4')", "t-runner grids",
        "metal furring system (carrying channels, double furring, wall angles, w-clips, rod hangers)",
        "drywall / fiber cement screws", "mesh tape", "joint compound / skim coat", "cornice moldings",
        "ppr pipes & fittings (pn20)", "upvc blue waterline pipes & fittings", "upvc sanitary pipes & fittings",
        "gate valves", "ball valves", "check valves", "angle valves",
        "water meter", "booster pump", "pressure tank", "floor drains", "roof drains",
        "pvc solvent cement", "teflon tape", "septic tank (3-chamber)", "grease trap", "catch basins with gratings",
        "upvc electrical conduits", "metal conduits (emt, imc, rsc)", "flexible metallic conduit (fmc)",
        "utility boxes (2\"x4\")", "junction boxes (4\"x4\")", "pull boxes",
        "thhn / thwn stranded copper wires (2.0 mm2, 3.5 mm2, 5.5 mm2, 8.0 mm2+)",
        "grounding wire", "copper-clad grounding rod", "panel board / load center", "circuit breakers (mccb, mcb, gfci)",
        "switches", "duplex convenience outlets", "aircon outlets", "weatherproof outlets",
        "electrical tape", "wire connectors",
        "aluminum frame windows (sliding, awning, casement, fixed)", "upvc frame windows", "steel casement windows",
        "glass panels (clear, tinted, reflective, frosted/obscure, tempered safety glass)",
        "window screens", "security grills", "silicone sealants",
        "exterior / main doors (solid hardwood, steel security door, tempered glass door)",
        "interior doors (hollow-core flush, molded hdf panel, pvc/upvc bathroom door)",
        "door jambs (solid wood, wpc)", "door casings",
        "door hardware (hinges, lever/cylindrical locksets, deadbolts, door closers, barrel bolts, door stoppers)",
        "water closet (toilet)", "bidet spray", "tissue holder",
        "lavatory (sink)", "faucet", "p-trap", "vanity mirror",
        "shower head", "mixer valve", "glass shower enclosure",
        "towel bars", "soap dishes", "grab bars",
        "kitchen sink", "gooseneck faucet", "strainer",
        "laundry tub (lababo)", "hose bibbs",
        "recessed led downlights (pinlights)", "led panels", "t8 tube battens", "strip lights",
        "pendant lights", "chandeliers", "track lights", "wall sconces",
        "outdoor weatherproof lamps", "floodlights", "emergency lights", "exit signs",
        "ceiling fans", "wall fans", "exhaust fans", "air-conditioning units",
        "built-in kitchen cabinets (base, overhead, pantry, island)",
        "countertops (granite, quartz, solid surface, tiled concrete)",
        "built-in wardrobe closets", "linen cabinets", "storage units",
        "built-in workbenches", "wall shelving", "whiteboards/pinboards", "reception desks",
        "sofa set", "armchairs", "coffee table", "side tables", "tv console",
        "dining table", "dining chairs/benches",
        "bed frames", "mattresses", "nightstands", "dresser/vanity table",
        "work tables / drafting tables", "ergonomic chairs", "stools", "steel storage racks", "filing cabinets",
        "hard hats (safety helmets)", "steel-toe safety shoes / boots", "high-visibility reflective safety vests",
        "safety glasses", "welding masks/goggles", "leather/rubber gloves", "ear plugs/muffs",
        "full-body safety harnesses with double lanyards & lifelines", "perimeter gi sheet enclosure / fencing",
        "guardrails", "toe boards", "safety nets", "excavation/hole covers",
        "warning barrier tape", "osh safety signage",
        "abc fire extinguishers", "first-aid kit", "stretcher", "emergency contact board"
    )

    private val NUMBER_WORDS = mapOf(
        "zero" to "0", "one" to "1", "two" to "2", "three" to "3",
        "four" to "4", "five" to "5", "six" to "6", "seven" to "7",
        "eight" to "8", "nine" to "9", "ten" to "10", "eleven" to "11",
        "twelve" to "12", "thirteen" to "13", "fourteen" to "14",
        "fifteen" to "15", "sixteen" to "16", "seventeen" to "17",
        "eighteen" to "18", "nineteen" to "19", "twenty" to "20",
        "thirty" to "30", "forty" to "40", "fifty" to "50",
        "sixty" to "60", "seventy" to "70", "eighty" to "80", "ninety" to "90",
        "hundred" to "100", "thousand" to "1000",
        "half" to "0.5", "quarter" to "0.25"
    )

    /**
     * Parses spoken or written text into a [MaterialItem].
     * Returns null if the text does not contain a valid material, length, width,
     * and either height or thickness.
     */
    fun parse(transcription: String): MaterialItem? {
        val rawText = transcription.trim()
        if (rawText.isBlank()) return null

        val normalized = normalizeSpokenText(rawText)

        // Try extracting dimensions
        var length = extractDimension(normalized, listOf("length", "len", "long"))
        var width = extractDimension(normalized, listOf("width", "wid", "wide"))
        var height = extractDimension(normalized, listOf("height", "ht", "high"))
        var thickness = extractDimension(normalized, listOf("thickness", "thick", "thk"))

        // Check for "X by Y by Z" or "X x Y x Z" format if dimensions were not all found
        if (length <= 0f || width <= 0f || (height <= 0f && thickness <= 0f)) {
            val byRegex = Regex("(?i)(\\d+(?:\\.\\d+)?)\\s*(?:x|by)\\s*(\\d+(?:\\.\\d+)?)(?:\\s*(?:x|by)\\s*(\\d+(?:\\.\\d+)?))?")
            val byMatch = byRegex.find(normalized)
            if (byMatch != null) {
                if (length <= 0f) {
                    length = byMatch.groupValues[1].toFloatOrNull() ?: 0f
                }
                if (width <= 0f) {
                    width = byMatch.groupValues[2].toFloatOrNull() ?: 0f
                }
                if (height <= 0f && thickness <= 0f && byMatch.groupValues.size > 3 && byMatch.groupValues[3].isNotBlank()) {
                    height = byMatch.groupValues[3].toFloatOrNull() ?: 0f
                }
            }
        }

        // Validate dimensions: Must have at least one non-zero dimension
        if (length <= 0f && width <= 0f && height <= 0f && thickness <= 0f) {
            return null
        }

        val materialName = extractMaterialName(normalized, rawText)
        if (materialName.isBlank() || materialName.equals("Unknown Material", ignoreCase = true)) {
            return null
        }

        return MaterialItem(
            materialName = materialName,
            length = length,
            width = width,
            height = height,
            thickness = thickness
        )
    }

    /**
     * Extracts whatever fields have been recognized so far in real-time
     * while the user is still speaking.
     */
    fun parsePartial(transcription: String): PartialMaterialItem {
        val rawText = transcription.trim()
        if (rawText.isBlank()) return PartialMaterialItem()

        val normalized = normalizeSpokenText(rawText)

        var length = extractDimension(normalized, listOf("length", "len", "long")).takeIf { it > 0f }
        var width = extractDimension(normalized, listOf("width", "wid", "wide")).takeIf { it > 0f }
        var height = extractDimension(normalized, listOf("height", "ht", "high")).takeIf { it > 0f }
        var thickness = extractDimension(normalized, listOf("thickness", "thick", "thk")).takeIf { it > 0f }

        // Also check for "X by Y by Z" format if dimensions were not all found
        if (length == null || width == null) {
            val byRegex = Regex("(?i)(\\d+(?:\\.\\d+)?)\\s*(?:x|by)\\s*(\\d+(?:\\.\\d+)?)(?:\\s*(?:x|by)\\s*(\\d+(?:\\.\\d+)?))?")
            val byMatch = byRegex.find(normalized)
            if (byMatch != null) {
                if (length == null) length = byMatch.groupValues[1].toFloatOrNull()
                if (width == null) width = byMatch.groupValues[2].toFloatOrNull()
                if (height == null && thickness == null && byMatch.groupValues.size > 3 && byMatch.groupValues[3].isNotBlank()) {
                    height = byMatch.groupValues[3].toFloatOrNull()
                }
            }
        }

        val materialName = extractMaterialName(normalized, rawText).takeIf {
            it.isNotBlank() && !it.equals("Unknown Material", ignoreCase = true)
        }

        return PartialMaterialItem(
            materialName = materialName,
            length = length,
            width = width,
            height = height,
            thickness = thickness
        )
    }

    fun formatDimension(value: Float?): String {
        if (value == null || value <= 0f) return ""
        return if (value % 1f == 0f) "${value.toInt()}" else "$value"
    }

    fun isValid(item: MaterialItem?): Boolean {
        if (item == null) return false
        return item.materialName.isNotBlank() &&
                !item.materialName.equals("Unknown Material", ignoreCase = true) &&
                (item.length > 0f || item.width > 0f || item.height > 0f || item.thickness > 0f)
    }

    private fun normalizeSpokenText(text: String): String {
        var result = text.replace(Regex("(?i)\\bpoint\\b"), ".")
        for ((word, num) in NUMBER_WORDS) {
            result = result.replace(Regex("(?i)\\b$word\\b"), num)
        }
        // Fix spaces around decimals: "1 . 5" -> "1.5" or ". 5" -> "0.5"
        result = result.replace(Regex("(\\d+)\\s*\\.\\s*(\\d+)"), "$1.$2")
        result = result.replace(Regex("(^|\\s)\\.\\s*(\\d+)"), "$10.$2")
        return result
    }

    private fun extractDimension(text: String, keywords: List<String>): Float {
        for (keyword in keywords) {
            // Pattern 1: keyword followed by number: "length: 10", "length 10.5", "length-10"
            val regexAfter = Regex("(?i)\\b$keyword\\b[:=\\s-]*(\\d+(?:\\.\\d+)?)")
            val matchAfter = regexAfter.find(text)
            if (matchAfter != null && matchAfter.groupValues.size > 1) {
                val value = matchAfter.groupValues[1].toFloatOrNull()
                if (value != null && value > 0f) return value
            }

            // Pattern 2: number followed by keyword: "10 length", "10.5 long"
            val regexBefore = Regex("(?i)(\\d+(?:\\.\\d+)?)\\s*\\b$keyword\\b")
            val matchBefore = regexBefore.find(text)
            if (matchBefore != null && matchBefore.groupValues.size > 1) {
                val value = matchBefore.groupValues[1].toFloatOrNull()
                if (value != null && value > 0f) return value
            }
        }
        return 0f
    }

    private fun extractMaterialName(normalizedText: String, originalText: String): String {
        // Check for explicit "material <name>" keyword
        val materialKeywordRegex = Regex("(?i)\\b(?:material|mat)\\b[:\\s-]+([a-zA-Z\\s]+?)(?=\\b(?:length|len|width|wid|height|ht|thickness|thick|volume|vol)\\b|\$|[.,])")
        val explicitMatch = materialKeywordRegex.find(normalizedText)
        if (explicitMatch != null && explicitMatch.groupValues[1].isNotBlank()) {
            val candidate = cleanMaterialName(explicitMatch.groupValues[1])
            if (candidate.isNotBlank()) return candidate
        }

        // Check if any known material appears as a phrase
        for (known in KNOWN_MATERIALS) {
            val pattern = Regex("(?i)\\b" + Regex.escape(known) + "\\b")
            if (pattern.containsMatchIn(normalizedText)) {
                return known.replaceFirstChar { it.uppercase() }
            }
        }

        // Try extracting leading words before the first dimension keyword or digit
        val splitBeforeDimension = normalizedText.split(
            Regex("(?i)\\b(?:length|len|width|wid|height|ht|thickness|thick|long|wide|high)\\b|(?<=\\s|^)\\d")
        ).firstOrNull()

        if (!splitBeforeDimension.isNullOrBlank()) {
            val candidate = cleanMaterialName(splitBeforeDimension)
            if (candidate.isNotBlank()) return candidate
        }

        // Try trailing words after dimensions (e.g. "length 10 width 5 height 2 pine")
        val words = normalizedText.split(Regex("[,;\\s]+")).filter { it.isNotBlank() }
        val nonDimensionWords = words.filter { word ->
            !word.matches(Regex("\\d+(?:\\.\\d+)?")) &&
                    !word.matches(Regex("(?i)(?:material|mat|length|len|width|wid|height|ht|thickness|thick|long|wide|high|by|x|volume|vol|is|and|of|the|a|an)"))
        }
        val trailingCandidate = nonDimensionWords.lastOrNull()?.let { cleanMaterialName(it) }
        if (!trailingCandidate.isNullOrBlank()) {
            return trailingCandidate
        }

        return ""
    }

    private fun cleanMaterialName(raw: String): String {
        return raw.replace(Regex("(?i)\\b(?:material|mat|the|a|an|is|of|with|and)\\b"), "")
            .replace(Regex("[,.:;\\-_]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { it.replaceFirstChar { char -> char.uppercase() } }
    }
}
