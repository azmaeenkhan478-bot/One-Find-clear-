package com.example.ai

import android.os.Build
import com.example.data.BatterySnapshot
import com.example.data.InstalledAppEntry
import com.example.data.RamSnapshot
import com.example.data.StorageSnapshot
import com.example.data.formatBytes
import java.util.Locale
import kotlin.math.pow
import kotlin.math.sqrt

data class OfflineConversationContext(
    val lastTopicId: String? = null,
    val lastTranslatedTerm: String? = null,
    val lastMathResult: Double? = null
)

class OfflineAiAssistantEngine {

    private var contextState = OfflineConversationContext()

    fun resetContext() {
        contextState = OfflineConversationContext()
    }

    fun generateReply(
        userInput: String,
        storage: StorageSnapshot,
        ram: RamSnapshot,
        battery: BatterySnapshot,
        installedApps: List<InstalledAppEntry>
    ): String {
        val raw = userInput.trim()
        val lower = raw.lowercase(Locale.US)
        val isBengali = containsBengali(raw) || lower.contains("bengali") || lower.contains("bangla")

        // 1. Strict Developer / Creator Identity Check
        if (matchesCreatorQuery(lower)) {
            return if (containsBengali(raw)) {
                "One Find Clear was created by Azmain Khan.\n\nএই অ্যাপটির ডেভেলপার ও নির্মাতা হলেন Azmain Khan।"
            } else {
                "One Find Clear was created by Azmain Khan."
            }
        }

        // 2. Assistant Identity
        if (lower.contains("what is your name") ||
            lower.contains("who are you") ||
            lower.contains("your name") ||
            raw.contains("তোমার নাম")
        ) {
            return if (containsBengali(raw)) {
                "আমি One Find Clear Offline AI Assistant — ইন্টারনেট ছাড়াই গণিত, অনুবাদ, দৈনন্দিন প্রশ্ন, সাধারণ জ্ঞান ও ফোনের তথ্য দিয়ে আপনাকে সাহায্য করি।"
            } else {
                "I am the One Find Clear Offline AI Assistant. I work completely offline to help with daily questions, math, English–Bengali translation, study tips, and live phone diagnostics."
            }
        }

        // 3. Greetings & Small Talk
        detectGreeting(raw, lower)?.let { return it }

        // 4. Contextual Follow-Up ("tell me more", "example", "explain more")
        if (isFollowUpRequest(lower) && contextState.lastTopicId != null) {
            val topic = OfflineKnowledgeBase.topics.firstOrNull { it.id == contextState.lastTopicId }
            if (topic != null) {
                return if (containsBengali(raw)) topic.followUpBengali else topic.followUpEnglish
            }
        }

        // 5. Simple Mathematics & Storage Unit Converter
        tryEvaluateMathOrConversion(raw, lower, isBengali)?.let { return it }

        // 6. Simple English <-> Bengali Translation
        tryTranslate(raw, lower)?.let { return it }

        // 7. Live Phone Information & Diagnostics
        if (matchesPhoneInfoQuery(lower, raw)) {
            return buildOfflinePhoneReport(storage, ram, battery, installedApps, containsBengali(raw))
        }

        // 8. Curated Daily Life, Education, General Knowledge & App Help Topics
        val matchedTopic = OfflineKnowledgeBase.topics.firstOrNull { topic ->
            topic.keywords.any { kw -> lower.contains(kw) || raw.contains(kw) }
        }
        if (matchedTopic != null) {
            contextState = contextState.copy(lastTopicId = matchedTopic.id)
            return if (containsBengali(raw)) matchedTopic.bengaliAnswer else matchedTopic.englishAnswer
        }

        // 9. Physics / Chemistry / Math formula quick fallback
        if (lower.contains("formula") || lower.contains("pythagoras") || lower.contains("area of circle") || lower.contains("photosynthesis")) {
            return "Offline Study Quick Reference:\n• Circle Area = πr²  |  Circumference = 2πr\n• Pythagoras: a² + b² = c²\n• Speed = Distance / Time  |  Force = Mass × Acceleration (F = ma)\n• Photosynthesis: 6CO₂ + 6H₂O + Light → C₆H₁₂O₆ + 6O₂"
        }

        // 10. Helpful Offline Guidance Fallback (no fake cloud claim)
        return if (containsBengali(raw)) {
            "আমি অফলাইন মোডে আছি। ইন্টারনেট ছাড়াই আপনি আমাকে জিজ্ঞাসা করতে পারেন:\n• গণিত (যেমন: 245 * 18 + sqrt(144) বা 20% of 500)\n• ইংরেজি–বাংলা অনুবাদ (যেমন: Translate to Bengali: Technology)\n• ফোনের স্টোরেজ, র‍্যাম ও ব্যাটারি তথ্য\n• পড়াশোনা, সাধারণ জ্ঞান ও One Find Clear ব্যবহার নির্দেশিকা।\n\nআরও বিস্তারিত উত্তর বা ওয়েব সার্চের জন্য উপরের Online AI বাটনে সুইচ করুন।"
        } else {
            "I'm running in Offline AI Mode (no internet required). Try asking me:\n• Math & conversions (e.g., `245 * 18 + sqrt(144)`, `20% of 500`, `2048 MB to GB`)\n• English ↔ Bengali translation (e.g., `Translate to Bengali: How are you?`)\n• Live Phone Info (`Check my storage, RAM, and battery`)\n• Study tips, general knowledge, or One Find Clear app guidance.\n\nSwitch to Online AI anytime for deep essays, coding, web search, or image/PDF analysis."
        }
    }

    private fun matchesCreatorQuery(lower: String): Boolean {
        val creatorTerms = listOf(
            "who created", "who made", "who built", "who developed", "who designed",
            "creator of", "developer of", "founder of", "owner of", "azmain",
            "কে বানিয়েছে", "কে তৈরি করেছে", "ডেভেলপার কে", "নির্মাতা কে"
        )
        return creatorTerms.any { it in lower }
    }

    private fun detectGreeting(raw: String, lower: String): String? {
        return when {
            lower.contains("how are you") || raw.contains("কেমন আছ") ->
                if (containsBengali(raw)) {
                    "আমি চমৎকার আছি এবং অফলাইনে কাজ করার জন্য সম্পূর্ণ প্রস্তুত! আজ আপনাকে কীভাবে সাহায্য করতে পারি?"
                } else {
                    "I'm doing great and running smoothly offline! How can I help you today?"
                }
            lower.startsWith("good morning") || raw.contains("শুভ সকাল") ->
                if (containsBengali(raw)) "শুভ সকাল! আজ আপনার দিনটি দারুণ কাটুক। পড়াশোনা, অনুবাদ বা ফোন অপটিমাইজেশনে সাহায্য লাগলে বলুন।"
                else "Good morning! Wishing you a productive day ahead. Ask me anything about your phone, study plan, math, or translations."
            lower.startsWith("good afternoon") ->
                "Good afternoon! Ready to help with offline math, translations, study questions, or checking your phone health."
            lower.startsWith("good evening") || raw.contains("শুভ সন্ধ্যা") ->
                "Good evening! How can I assist you right now?"
            lower.startsWith("good night") || raw.contains("শুভ রাত্রি") ->
                if (containsBengali(raw)) "শুভ রাত্রি! ভালো থাকুন এবং ফোন চার্জ ও স্টোরেজ সুস্থ রাখুন।"
                else "Good night! Sleep well and let me know whenever you need help."
            lower in setOf("hi", "hello", "hey", "hii", "assalamualaikum", "salam", "nomoshkar") ||
                lower.startsWith("hello ") || lower.startsWith("hi ") ||
                raw.contains("হ্যালো") || raw.contains("সালাম") ->
                if (containsBengali(raw)) {
                    "হ্যালো! আমি One Find Clear Offline AI। ইন্টারনেট ছাড়াই অঙ্ক, অনুবাদ, সাধারণ জ্ঞান ও ফোনের তথ্য দিয়ে সাহায্য করতে পারি।"
                } else {
                    "Hello! Welcome to One Find Clear Offline AI. Ask me daily questions, math problems, English–Bengali translations, or check your phone stats."
                }
            lower.contains("thank") || raw.contains("ধন্যবাদ") ->
                if (containsBengali(raw)) "আপনাকেও ধন্যবাদ! যেকোনো প্রয়োজনে আমি এখানেই আছি।"
                else "You're very welcome! I'm always here offline whenever you need a hand."
            else -> null
        }
    }

    private fun isFollowUpRequest(lower: String): Boolean =
        lower in setOf("more", "tell me more", "explain more", "example", "why", "details") ||
            lower.startsWith("tell me more") ||
            lower.contains("আরও বল")

    private fun matchesPhoneInfoQuery(lower: String, raw: String): Boolean {
        val keywords = listOf(
            "phone info", "device info", "my phone", "my storage", "my ram", "my battery",
            "battery temp", "free space", "how much ram", "how much storage", "cache size",
            "ফোনের তথ্য", "স্টোরেজ", "র‍্যাম", "ব্যাটারি"
        )
        return keywords.any { lower.contains(it) || raw.contains(it) }
    }

    private fun buildOfflinePhoneReport(
        storage: StorageSnapshot,
        ram: RamSnapshot,
        battery: BatterySnapshot,
        installedApps: List<InstalledAppEntry>,
        inBengali: Boolean
    ): String {
        val totalCache = installedApps.sumOf { it.cacheBytes }
        return if (inBengali) {
            """
            অফলাইন ডিভাইস তথ্য (লাইভ সেন্সর):
            • ডিভাইস: ${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})
            • স্টোরেজ: মোট ${formatBytes(storage.totalBytes)}, খালি ${formatBytes(storage.freeBytes)} (${storage.usedPercent.toInt()}% ব্যবহৃত)
            • র‍্যাম: ${formatBytes(ram.usedRamBytes)} / ${formatBytes(ram.totalRamBytes)} (${ram.usedPercent.toInt()}% • ${ram.pressureLabel})
            • ব্যাটারি: ${battery.levelPercent}% • ${battery.temperatureCelsius}°C (${battery.thermalStatus}) • ${battery.voltageMv} mV
            • স্ক্যান করা অ্যাপ: ${installedApps.size}টি (মোট অ্যাপ ক্যাশ: ${formatBytes(totalCache)})
            """.trimIndent()
        } else {
            """
            Live Device Info (Offline Telemetry):
            • Device: ${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})
            • Internal Storage: ${formatBytes(storage.freeBytes)} free of ${formatBytes(storage.totalBytes)} (${storage.usedPercent.toInt()}% used, ${storage.pressureLabel})
            • RAM Memory: ${formatBytes(ram.availableRamBytes)} available of ${formatBytes(ram.totalRamBytes)} (${ram.usedPercent.toInt()}% used, ${ram.pressureLabel})
            • Battery: ${battery.levelPercent}% (${battery.statusLabel}), ${battery.temperatureCelsius}°C (${battery.thermalStatus}), ${battery.voltageMv} mV
            • Apps & Cache: ${installedApps.size} launcher apps • ${formatBytes(totalCache)} detected app cache
            """.trimIndent()
        }
    }

    private fun tryTranslate(raw: String, lower: String): String? {
        val triggers = listOf(
            "translate to bengali", "translate in bengali", "translate to bangla",
            "to bengali", "to bangla", "bangla meaning", "bengali meaning",
            "translate to english", "in english", "english meaning",
            "translate:", "translate ", "অনুবাদ", "বাংলা অর্থ", "ইংরেজি অর্থ"
        )
        val isTranslateIntent = triggers.any { lower.contains(it) || raw.contains(it) }
        if (!isTranslateIntent) return null

        var target = raw
            .replace(Regex("(?i)(please\\s+)?(translate|meaning|in|to|into|of|bengali|bangla|english|অর্থ|অনুবাদ|করো|বলো|:)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('"', '\'', '?', '.')

        if (target.isBlank()) {
            return "Share a word or short phrase after 'Translate:' (e.g., `Translate to Bengali: Good morning` or `অনুবাদ: প্রযুক্তি`)."
        }

        val targetLower = target.lowercase(Locale.US)
        if (containsBengali(target)) {
            OfflineKnowledgeBase.bnToEnPhrases[target]?.let { en ->
                return "Offline Translation (Bengali → English):\n\"$target\" = \"$en\""
            }
            val wordMatches = target.split(" ").mapNotNull { w ->
                OfflineKnowledgeBase.bnToEnPhrases[w.trim()]?.let { "$w → $it" }
            }
            if (wordMatches.isNotEmpty()) {
                return "Offline Word Translation:\n${wordMatches.joinToString("\n")}"
            }
        } else {
            OfflineKnowledgeBase.enToBnPhrases[targetLower]?.let { bn ->
                return "Offline Translation (English → Bengali):\n\"$target\" = \"$bn\""
            }
            val wordMatches = targetLower.split(" ").mapNotNull { w ->
                OfflineKnowledgeBase.enToBnPhrases[w.trim()]?.let { "$w → $it" }
            }
            if (wordMatches.isNotEmpty()) {
                return "Offline Word-by-Word Translation:\n${wordMatches.joinToString("\n")}"
            }
        }

        return "Offline Dictionary Note: \"$target\" isn't in the compact built-in phrasebook yet. Switch to Online AI for full-sentence multilingual translation!"
    }

    private fun tryEvaluateMathOrConversion(raw: String, lower: String, inBengali: Boolean): String? {
        // Storage / unit conversion: e.g. "2048 mb to gb" or "2.5 gb in mb"
        val unitRegex = Regex("(\\d+(?:\\.\\d+)?)\\s*(kb|mb|gb|tb)\\s*(?:to|in|into|=)\\s*(kb|mb|gb|tb)", RegexOption.IGNORE_CASE)
        unitRegex.find(lower)?.let { match ->
            val value = match.groupValues[1].toDoubleOrNull() ?: return@let
            val from = match.groupValues[2].uppercase(Locale.US)
            val to = match.groupValues[3].uppercase(Locale.US)
            val factors = mapOf("KB" to 1.0, "MB" to 1024.0, "GB" to 1024.0 * 1024.0, "TB" to 1024.0 * 1024.0 * 1024.0)
            val converted = value * (factors[from] ?: 1.0) / (factors[to] ?: 1.0)
            val formatted = formatNumber(converted)
            return "$value $from = $formatted $to"
        }

        // Percentage phrasing: "20% of 450"
        val pctRegex = Regex("(\\d+(?:\\.\\d+)?)\\s*%\\s*of\\s*(\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)
        pctRegex.find(lower)?.let { match ->
            val pct = match.groupValues[1].toDoubleOrNull() ?: return@let
            val base = match.groupValues[2].toDoubleOrNull() ?: return@let
            val ans = (pct / 100.0) * base
            return "${formatNumber(pct)}% of ${formatNumber(base)} = ${formatNumber(ans)}"
        }

        // Extract arithmetic expression
        val cleaned = raw
            .replace(Regex("(?i)(what is|calculate|solve|evaluate|math|=|\\?)"), " ")
            .replace("×", "*")
            .replace("÷", "/")
            .replace(Regex("\\s+"), "")

        val hasOperator = cleaned.any { it in setOf('+', '-', '*', '/', '^', '%') } || cleaned.contains("sqrt(", ignoreCase = true)
        if (!hasOperator || !cleaned.any { it.isDigit() }) return null

        // Verify expression only contains valid math characters
        val sanitized = cleaned.replace("sqrt", "S", ignoreCase = true)
        if (!sanitized.all { it.isDigit() || it in setOf('.', '+', '-', '*', '/', '^', '%', '(', ')', 'S') }) {
            return null
        }

        return runCatching {
            val result = ExpressionParser(cleaned).parse()
            contextState = contextState.copy(lastMathResult = result)
            val formatted = formatNumber(result)
            if (inBengali) {
                "অফলাইন গণিত সমাধান:\n$cleaned = $formatted"
            } else {
                "Offline Math Solution:\n$cleaned = $formatted"
            }
        }.getOrNull()
    }

    private fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0 && value in -1e12..1e12) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
    }

    private fun containsBengali(text: String): Boolean =
        text.any { it in '\u0980'..'\u09FF' }
}

private class ExpressionParser(private val expr: String) {
    private var pos = -1
    private var ch = 0

    private fun nextChar() {
        ch = if (++pos < expr.length) expr[pos].code else -1
    }

    private fun eat(charToEat: Int): Boolean {
        while (ch == ' '.code) nextChar()
        if (ch == charToEat) {
            nextChar()
            return true
        }
        return false
    }

    fun parse(): Double {
        nextChar()
        val x = parseExpression()
        if (pos < expr.length) throw IllegalArgumentException("Unexpected character")
        return x
    }

    private fun parseExpression(): Double {
        var x = parseTerm()
        while (true) {
            when {
                eat('+'.code) -> x += parseTerm()
                eat('-'.code) -> x -= parseTerm()
                else -> return x
            }
        }
    }

    private fun parseTerm(): Double {
        var x = parsePower()
        while (true) {
            when {
                eat('*'.code) -> x *= parsePower()
                eat('/'.code) -> {
                    val divisor = parsePower()
                    if (divisor == 0.0) throw ArithmeticException("Division by zero")
                    x /= divisor
                }
                eat('%'.code) -> x %= parsePower()
                else -> return x
            }
        }
    }

    private fun parsePower(): Double {
        var x = parseFactor()
        if (eat('^'.code)) {
            x = x.pow(parsePower())
        }
        return x
    }

    private fun parseFactor(): Double {
        if (eat('+'.code)) return parseFactor()
        if (eat('-'.code)) return -parseFactor()

        var x: Double
        val startPos = pos
        if (eat('('.code)) {
            x = parseExpression()
            if (!eat(')'.code)) throw IllegalArgumentException("Missing closing parenthesis")
        } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
            while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
            x = expr.substring(startPos, pos).toDouble()
        } else if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) {
            while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) nextChar()
            val func = expr.substring(startPos, pos).lowercase(Locale.US)
            x = parseFactor()
            x = when (func) {
                "sqrt" -> sqrt(x)
                else -> throw IllegalArgumentException("Unknown function: $func")
            }
        } else {
            throw IllegalArgumentException("Unexpected symbol")
        }
        return x
    }
}
