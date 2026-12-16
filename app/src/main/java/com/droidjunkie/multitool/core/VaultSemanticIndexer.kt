package com.droidjunkie.multitool.core

import com.droidjunkie.multitool.data.PasswordVaultEntity
import com.droidjunkie.multitool.data.ReceiptEntity
import com.droidjunkie.multitool.data.ReferenceDocEntity
import com.droidjunkie.multitool.data.SanitizedLinkEntity
import com.droidjunkie.multitool.data.TotpAccountEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln

data class ExtractedEntities(
    val category: String,
    val amounts: List<String>,
    val dates: List<String>,
    val vinsOrSerials: List<String>,
    val bundleKey: String
)

data class SemanticSearchHit(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val score: Double,
    val sourceKind: String // INLINE_CALC, RECEIPT, DOC, LINK, TOTP, PASSWORD, OBD
)

data class AssetBundleSummary(
    val bundleName: String,
    val category: String,
    val itemCount: Int,
    val totalValue: Double,
    val previewTitles: List<String>
)

/**
 * Pure-Kotlin offline TF-IDF / BM25 semantic organizer, bilingual synonym matcher, entity extractor,
 * Project/Asset bundle grouper, and instant inline resolver (math, units, hex/bin, epoch, OBD-II).
 */
object VaultSemanticIndexer {

    private val bilingualSynonyms: Map<String, Set<String>> = mapOf(
        "car" to setOf("car", "auto", "automotive", "vehicle", "oil", "tire", "brake", "vin", "autozone", "coche", "carro", "voiture", "авто"),
        "warranty" to setOf("warranty", "return", "receipt", "invoice", "guarantee", "garantia", "garantie", "recibo", "reçu", "гарантия", "чек"),
        "tax" to setOf("tax", "deduction", "irs", "w2", "1099", "impuesto", "steuer", "налог", "invoice"),
        "password" to setOf("password", "pass", "seed", "2fa", "totp", "key", "token", "login", "credential", "contraseña", "motdepasse", "пароль"),
        "medical" to setOf("medical", "pharmacy", "rx", "clinic", "dental", "doctor", "health", "farmacia", "аптека"),
        "home" to setOf("home", "hardware", "depot", "lowe", "tool", "repair", "plumbing", "electric", "hogar", "haus")
    )

    private val amountRegex = Regex("""(?:\$|€|£|¥)\s?\d+(?:[.,]\d{2})?""")
    private val dateRegex = Regex("""\b(?:\d{4}-\d{2}-\d{2}|\d{1,2}/\d{1,2}/\d{2,4})\b""")
    private val vinRegex = Regex("""\b[A-HJ-NPR-Z0-9]{17}\b""")
    private val serialRegex = Regex("""\b(?:SN|S/N|SER)[:#\-\s]?[A-Z0-9\-]{6,18}\b""", RegexOption.IGNORE_CASE)

    fun extractEntities(text: String, merchantHint: String = ""): ExtractedEntities {
        val combined = "$merchantHint $text"
        val lower = combined.lowercase(Locale.US)
        val amounts = amountRegex.findAll(combined).map { it.value }.distinct().toList()
        val dates = dateRegex.findAll(combined).map { it.value }.distinct().toList()
        val vins = vinRegex.findAll(combined).map { it.value }.toList()
        val serials = serialRegex.findAll(combined).map { it.value }.toList()

        val category = when {
            bilingualSynonyms["car"]!!.any { lower.contains(it) } || vins.isNotEmpty() -> "Automotive"
            bilingualSynonyms["tax"]!!.any { lower.contains(it) } -> "Tax"
            bilingualSynonyms["password"]!!.any { lower.contains(it) } -> "Credentials"
            bilingualSynonyms["warranty"]!!.any { lower.contains(it) } || serials.isNotEmpty() -> "Warranty"
            else -> "Personal"
        }

        val bundleKey = when {
            vins.isNotEmpty() -> "Vehicle ${vins.first().takeLast(6)}"
            merchantHint.isNotBlank() && category == "Automotive" -> "Auto • ${merchantHint.take(18)}"
            category == "Warranty" && merchantHint.isNotBlank() -> "Warranty • ${merchantHint.take(18)}"
            else -> "$category Bundle"
        }

        return ExtractedEntities(
            category = category,
            amounts = amounts,
            dates = dates,
            vinsOrSerials = (vins + serials).distinct(),
            bundleKey = bundleKey
        )
    }

    fun buildAssetBundles(
        receipts: List<ReceiptEntity>,
        docs: List<ReferenceDocEntity>
    ): List<AssetBundleSummary> {
        val grouped = linkedMapOf<String, MutableList<Pair<String, Double>>>()
        val categories = mutableMapOf<String, String>()

        for (r in receipts) {
            val e = extractEntities("${r.notes} ${r.rawText}", r.merchant)
            grouped.getOrPut(e.bundleKey) { mutableListOf() }.add(r.merchant to r.totalAmount)
            categories[e.bundleKey] = e.category
        }
        for (d in docs) {
            val e = extractEntities("${d.title} ${d.content.take(400)}", d.category)
            grouped.getOrPut(e.bundleKey) { mutableListOf() }.add(d.title to 0.0)
            categories.putIfAbsent(e.bundleKey, e.category)
        }

        return grouped.map { (name, items) ->
            AssetBundleSummary(
                bundleName = name,
                category = categories[name] ?: "Personal",
                itemCount = items.size,
                totalValue = items.sumOf { it.second },
                previewTitles = items.map { it.first }.distinct().take(3)
            )
        }.sortedByDescending { it.itemCount }
    }

    /**
     * Resolves inline math (e.g. "14.7 * 1.25"), unit conversions ("68F to C", "32mm to in"),
     * hex/binary ("0xFF", "0b101010"), Unix timestamps ("1700000000"), and OBD-II codes ("P0300").
     */
    fun resolveInlineQuery(rawQuery: String): SemanticSearchHit? {
        val q = rawQuery.trim()
        if (q.isEmpty()) return null

        // 1. OBD-II code lookup (e.g. P0300)
        if (Regex("""^[Pp]\d{4}$""").matches(q)) {
            val match = FieldReferenceData.obdCodes.firstOrNull { it.code.equals(q, ignoreCase = true) }
            if (match != null) {
                return SemanticSearchHit(
                    id = "obd_${match.code}",
                    title = "${match.code} — ${match.description}",
                    subtitle = "System: ${match.system}",
                    category = "OBD-II",
                    score = 100.0,
                    sourceKind = "OBD"
                )
            }
        }

        // 2. Hex / Binary conversion
        if (Regex("""^0[xX][0-9a-fA-F]+$""").matches(q)) {
            val v = q.substring(2).toLongOrNull(16)
            if (v != null) {
                return SemanticSearchHit(
                    id = "hex_$q",
                    title = "$q = $v (dec)",
                    subtitle = "Binary: 0b${v.toString(2)}  •  Octal: 0o${v.toString(8)}",
                    category = "Radix",
                    score = 99.0,
                    sourceKind = "INLINE_CALC"
                )
            }
        }
        if (Regex("""^0[bB][01]+$""").matches(q)) {
            val v = q.substring(2).toLongOrNull(2)
            if (v != null) {
                return SemanticSearchHit(
                    id = "bin_$q",
                    title = "$q = $v (dec)",
                    subtitle = "Hex: 0x${v.toString(16).uppercase(Locale.US)}",
                    category = "Radix",
                    score = 99.0,
                    sourceKind = "INLINE_CALC"
                )
            }
        }

        // 3. Unix epoch timestamp (10 or 13 digits)
        if (Regex("""^\d{10}$""").matches(q) || Regex("""^\d{13}$""").matches(q)) {
            val ms = if (q.length == 10) q.toLong() * 1000L else q.toLong()
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
            return SemanticSearchHit(
                id = "epoch_$q",
                title = fmt.format(Date(ms)),
                subtitle = "Unix epoch (${if (q.length == 10) "seconds" else "milliseconds"})",
                category = "Timestamp",
                score = 98.0,
                sourceKind = "INLINE_CALC"
            )
        }

        // 4. Unit conversion: e.g. "68F to C", "32mm to in", "100 km to mi", "10 lb to kg", "50 nm to ftlb"
        val unitRegex = Regex(
            """^(-?\d+(?:\.\d+)?)\s*([a-zA-Z]+)\s+(?:to|in)\s+([a-zA-Z]+)$""",
            RegexOption.IGNORE_CASE
        )
        unitRegex.matchEntire(q)?.let { m ->
            val value = m.groupValues[1].toDoubleOrNull() ?: return@let
            val from = m.groupValues[2].lowercase(Locale.US)
            val to = m.groupValues[3].lowercase(Locale.US)
            val converted = convertUnit(value, from, to)
            if (converted != null) {
                return SemanticSearchHit(
                    id = "unit_$q",
                    title = String.format(Locale.US, "%.4g %s = %.4g %s", value, from.uppercase(), converted, to.uppercase()),
                    subtitle = "Offline instant unit conversion",
                    category = "Converter",
                    score = 97.0,
                    sourceKind = "INLINE_CALC"
                )
            }
        }

        // 5. Simple arithmetic expression (supports +, -, *, /, parentheses)
        if (Regex("""^[\d\s.+\-*/()]+$""").matches(q) && q.any { it in "+-*/" }) {
            val result = evaluateArithmetic(q)
            if (result != null && result.isFinite()) {
                val formatted = if (result % 1.0 == 0.0) result.toLong().toString()
                else String.format(Locale.US, "%.6f", result).trimEnd('0').trimEnd('.')
                return SemanticSearchHit(
                    id = "math_$q",
                    title = "$q = $formatted",
                    subtitle = "Offline instant calculator",
                    category = "Math",
                    score = 96.0,
                    sourceKind = "INLINE_CALC"
                )
            }
        }

        return null
    }

    fun searchVault(
        query: String,
        receipts: List<ReceiptEntity>,
        docs: List<ReferenceDocEntity>,
        links: List<SanitizedLinkEntity>,
        totps: List<TotpAccountEntity>,
        passwords: List<PasswordVaultEntity>
    ): List<SemanticSearchHit> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val results = mutableListOf<SemanticSearchHit>()
        resolveInlineQuery(trimmed)?.let { results += it }

        val queryTokens = expandWithSynonyms(tokenize(trimmed))
        if (queryTokens.isEmpty()) return results

        data class IndexedDoc(
            val id: String,
            val title: String,
            val subtitle: String,
            val category: String,
            val sourceKind: String,
            val tokens: List<String>
        )

        val corpus = buildList {
            receipts.forEach { r ->
                val ent = extractEntities("${r.notes} ${r.rawText}", r.merchant)
                add(
                    IndexedDoc(
                        id = "receipt_${r.id}",
                        title = "${r.merchant} (${r.currency}${String.format(Locale.US, "%.2f", r.totalAmount)})",
                        subtitle = "${r.date} • ${ent.category} • ${r.notes.ifBlank { r.rawText.take(60) }}",
                        category = ent.category,
                        sourceKind = "RECEIPT",
                        tokens = tokenize("${r.merchant} ${r.date} ${r.notes} ${r.rawText} ${ent.category}")
                    )
                )
            }
            docs.forEach { d ->
                add(
                    IndexedDoc(
                        id = "doc_${d.id}",
                        title = d.title,
                        subtitle = "${d.category} • ${d.content.take(70)}",
                        category = d.category,
                        sourceKind = "DOC",
                        tokens = tokenize("${d.title} ${d.category} ${d.content}")
                    )
                )
            }
            links.forEach { l ->
                add(
                    IndexedDoc(
                        id = "link_${l.id}",
                        title = l.cleanedUrl,
                        subtitle = "Removed ${l.removedParamsCount} trackers",
                        category = "Link",
                        sourceKind = "LINK",
                        tokens = tokenize("${l.cleanedUrl} ${l.originalUrl}")
                    )
                )
            }
            totps.forEach { t ->
                add(
                    IndexedDoc(
                        id = "totp_${t.id}",
                        title = "${t.issuer} (${t.accountName})",
                        subtitle = "Offline 2FA TOTP • ${t.digits} digits",
                        category = "Credentials",
                        sourceKind = "TOTP",
                        tokens = tokenize("${t.issuer} ${t.accountName} 2fa totp password")
                    )
                )
            }
            passwords.forEach { p ->
                add(
                    IndexedDoc(
                        id = "pw_${p.id}",
                        title = p.label,
                        subtitle = "${p.kind} • ${p.username.ifBlank { p.category }}",
                        category = p.category,
                        sourceKind = "PASSWORD",
                        tokens = tokenize("${p.label} ${p.username} ${p.category} ${p.notes} password seed")
                    )
                )
            }
        }

        if (corpus.isEmpty()) return results

        val n = corpus.size.toDouble()
        val avgDl = corpus.map { it.tokens.size }.average().coerceAtLeast(1.0)
        val k1 = 1.5
        val b = 0.75

        val df = mutableMapOf<String, Int>()
        corpus.forEach { doc ->
            doc.tokens.toSet().forEach { tok -> df[tok] = (df[tok] ?: 0) + 1 }
        }

        for (doc in corpus) {
            val tf = doc.tokens.groupingBy { it }.eachCount()
            val dl = doc.tokens.size.toDouble().coerceAtLeast(1.0)
            var score = 0.0
            for (qt in queryTokens) {
                // Exact or prefix token match
                val matchedFreq = tf.entries
                    .filter { (tok, _) -> tok == qt || tok.startsWith(qt) }
                    .sumOf { it.value }
                if (matchedFreq > 0) {
                    val docFreq = (df[qt] ?: 1).toDouble()
                    val idf = ln(((n - docFreq + 0.5) / (docFreq + 0.5)) + 1.0)
                    val bm25 = idf * ((matchedFreq * (k1 + 1.0)) / (matchedFreq + k1 * (1.0 - b + b * (dl / avgDl))))
                    score += bm25
                }
            }
            if (score > 0.0) {
                results += SemanticSearchHit(
                    id = doc.id,
                    title = doc.title,
                    subtitle = doc.subtitle,
                    category = doc.category,
                    score = score,
                    sourceKind = doc.sourceKind
                )
            }
        }

        return results.sortedByDescending { it.score }.take(12)
    }

    private fun tokenize(raw: String): List<String> =
        raw.lowercase(Locale.US)
            .split(Regex("""[^a-z0-9\p{L}]+"""))
            .filter { it.length >= 2 }

    private fun expandWithSynonyms(tokens: List<String>): Set<String> {
        val out = tokens.toMutableSet()
        for (t in tokens) {
            bilingualSynonyms.values.forEach { group ->
                if (t in group) out.addAll(group)
            }
        }
        return out
    }

    private fun convertUnit(v: Double, from: String, to: String): Double? = when ("$from->$to") {
        "f->c" -> (v - 32.0) * 5.0 / 9.0
        "c->f" -> (v * 9.0 / 5.0) + 32.0
        "mm->in" -> v / 25.4
        "in->mm" -> v * 25.4
        "cm->in" -> v / 2.54
        "in->cm" -> v * 2.54
        "km->mi" -> v * 0.621371
        "mi->km" -> v / 0.621371
        "m->ft" -> v * 3.28084
        "ft->m" -> v / 3.28084
        "kg->lb", "kg->lbs" -> v * 2.20462
        "lb->kg", "lbs->kg" -> v / 2.20462
        "nm->ftlb" -> v * 0.737562
        "ftlb->nm" -> v / 0.737562
        "psi->bar" -> v * 0.0689476
        "bar->psi" -> v / 0.0689476
        "l->gal" -> v * 0.264172
        "gal->l" -> v / 0.264172
        else -> null
    }

    // Minimal recursive-descent arithmetic evaluator (safe, zero eval/script engine)
    private fun evaluateArithmetic(expr: String): Double? = runCatching {
        var pos = -1
        var ch = -1
        val str = expr.replace(" ", "")
        fun nextChar() {
            ch = if (++pos < str.length) str[pos].code else -1
        }
        fun eat(charToEat: Int): Boolean {
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }
        lateinit var parseExpression: () -> Double
        lateinit var parseTerm: () -> Double
        lateinit var parseFactor: () -> Double

        parseFactor = {
            if (eat('+'.code)) {
                parseFactor()
            } else if (eat('-'.code)) {
                -parseFactor()
            } else {
                val startPos = pos
                val x = if (eat('('.code)) {
                    val inner = parseExpression()
                    require(eat(')'.code))
                    inner
                } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    str.substring(startPos, pos).toDouble()
                } else {
                    error("Unexpected char")
                }
                x
            }
        }
        parseTerm = {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*'.code) -> x * parseFactor()
                    eat('/'.code) -> x / parseFactor()
                    else -> break
                }
            }
            x
        }
        parseExpression = {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseTerm()
                    eat('-'.code) -> x - parseTerm()
                    else -> break
                }
            }
            x
        }
        nextChar()
        val result = parseExpression()
        require(pos >= str.length)
        result
    }.getOrNull()
}
