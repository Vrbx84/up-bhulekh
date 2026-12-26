package com.upbhulekh.app.data

/**
 * Bilingual Roman (English) <-> Devanagari (Hindi) fuzzy name matcher.
 * Zero external dependencies — optimized for UP Bhulekh names, villages,
 * khata/gata numbers, and cached registry entries.
 */
object HindiMatcher {

    private val devanagariDigits = mapOf(
        '\u0967' to '1', '\u0968' to '2', '\u0969' to '3',
        '\u096A' to '4', '\u096B' to '5', '\u096C' to '6',
        '\u096D' to '7', '\u096E' to '8', '\u096F' to '9'
    )

    private val independentVowels = mapOf(
        '\u0904' to "a", '\u0905' to "a", '\u0906' to "a",
        '\u0907' to "i", '\u0908' to "i", '\u0909' to "u",
        '\u090A' to "u", '\u090B' to "r", '\u090D' to "e",
        '\u090E' to "e", '\u090F' to "e", '\u0910' to "ai",
        '\u0911' to "o", '\u0912' to "o", '\u0913' to "o",
        '\u0914' to "au", '\u0972' to "a"
    )

    private val matras = mapOf(
        '\u093E' to "a", '\u093F' to "i", '\u0940' to "i",
        '\u0941' to "u", '\u0942' to "u", '\u0943' to "r",
        '\u0944' to "r", '\u0945' to "e", '\u0946' to "e",
        '\u0947' to "e", '\u0948' to "ai", '\u0949' to "o",
        '\u094A' to "o", '\u094B' to "o", '\u094C' to "au"
    )

    private val consonants = mapOf(
        '\u0915' to "k", '\u0916' to "kh", '\u0917' to "g", '\u0918' to "gh", '\u0919' to "n",
        '\u091A' to "ch", '\u091B' to "ch", '\u091C' to "j", '\u091D' to "jh", '\u091E' to "n",
        '\u091F' to "t", '\u0920' to "th", '\u0921' to "d", '\u0922' to "dh", '\u0923' to "n",
        '\u0924' to "t", '\u0925' to "th", '\u0926' to "d", '\u0927' to "dh", '\u0928' to "n",
        '\u0929' to "n", '\u092A' to "p", '\u092B' to "f", '\u092C' to "b", '\u092D' to "bh",
        '\u092E' to "m", '\u092F' to "y", '\u0930' to "r", '\u0931' to "r", '\u0932' to "l",
        '\u0933' to "l", '\u0934' to "l", '\u0935' to "v", '\u0936' to "sh", '\u0937' to "sh",
        '\u0938' to "s", '\u0939' to "h",
        '\u0958' to "k", '\u0959' to "kh", '\u095A' to "g", '\u095B' to "j",
        '\u095C' to "d", '\u095D' to "dh", '\u095E' to "f", '\u095F' to "y"
    )

    private val aliasGroups = listOf(
        setOf("m", "mo", "md", "mhd", "mohd", "mohamad", "muhamad", "muhammad"),
        setOf("a", "ab", "abd", "abdul", "abdl"),
        setOf("s", "sh", "sr", "sri", "shri"),
        setOf("sm", "smt", "srimati"),
        setOf("sv", "late", "svargiy"),
        setOf("k", "km", "kum", "kumar"),
        setOf("p", "pr", "prasad", "prsd")
    )

    private val repeatRegex = Regex("([a-z0-9])\\1+")
    private val skelRepeatRegex = Regex("([a-z])\\1+")
    private val spaceRegex = Regex("\\s+")
    private val digitOnlyRegex = Regex("^\\d+$")

    fun containsDevanagari(input: String): Boolean =
        input.any { it in '\u0900'..'\u097F' }

    fun isNumericQuery(input: String): Boolean =
        Regex("^[0-9\u0966-\u096F]+[क-हa-zA-Zमि]*$").matches(input.trim())

    fun normalizeRaw(input: String): String {
        val low = input.lowercase()
        val sb = StringBuilder(low.length)
        for (i in low.indices) {
            val ch = low[i]
            when {
                ch == '\u0966' -> {
                    val prev = if (i > 0) low[i - 1] else '\u0000'
                    sb.append(if (prev in '\u0904'..'\u095F') ' ' else '0')
                }
                devanagariDigits.containsKey(ch) -> sb.append(devanagariDigits[ch])
                ch == '\u0970' || ch == '\u0964' || ch == '\u0965' -> sb.append(' ')
                ch == '\u093C' || ch == '\u200C' || ch == '\u200D' -> { /* ignore */ }
                ch in '\u0900'..'\u097F' || ch in 'a'..'z' || ch in '0'..'9' -> sb.append(ch)
                else -> sb.append(' ')
            }
        }
        return sb.toString().replace(spaceRegex, " ").trim()
    }

    fun foldToken(input: String): String {
        var s = input.lowercase().trim()
        if (s.isEmpty()) return ""
        s = s.replace("chh", "\u0001")
            .replace("ch", "\u0001")
            .replace("ph", "f")
            .replace("gh", "g")
            .replace("kh", "k")
            .replace("th", "t")
            .replace("dh", "d")
            .replace("bh", "b")
            .replace("jh", "j")
            .replace("sh", "s")
            .replace("q", "k")
            .replace("z", "j")
            .replace("w", "v")
            .replace("x", "ks")
            .replace("c", "k")
            .replace("\u0001", "c")
            .replace("oo", "u")
            .replace("ee", "i")
            .replace("aa", "a")
            .replace("ou", "u")
            .replace("au", "o")
            .replace("ai", "e")
            .replace("ei", "e")
            .replace("ey", "e")
            .replace("iy", "i")
        return s.replace(repeatRegex, "$1")
    }

    fun toRomanPhonetic(input: String): String {
        val cleaned = normalizeRaw(input)
        val out = StringBuilder(cleaned.length * 2)
        var i = 0
        while (i < cleaned.length) {
            val ch = cleaned[i]
            when {
                ch == ' ' || ch in '0'..'9' || ch in 'a'..'z' -> out.append(ch)
                independentVowels.containsKey(ch) -> out.append(independentVowels[ch])
                consonants.containsKey(ch) -> {
                    out.append(consonants[ch])
                    val next = if (i + 1 < cleaned.length) cleaned[i + 1] else '\u0000'
                    when {
                        next == '\u094D' -> i++
                        matras.containsKey(next) -> { /* handled by matra */ }
                        next == ' ' || next == '\u0000' -> { /* word-final schwa deletion */ }
                        else -> out.append('a')
                    }
                }
                matras.containsKey(ch) -> out.append(matras[ch])
                ch == '\u0901' || ch == '\u0902' -> out.append('n')
                ch == '\u0903' -> out.append('h')
            }
            i++
        }
        return out.toString()
            .split(' ')
            .filter { it.isNotEmpty() }
            .map { foldToken(it) }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
    }

    fun consonantSkeleton(input: String): String {
        val roman = if (containsDevanagari(input)) toRomanPhonetic(input) else input
        val parts = normalizeRaw(roman).split(' ').filter { it.isNotEmpty() }
        val out = mutableListOf<String>()
        for (p in parts) {
            if (digitOnlyRegex.matches(p)) {
                out.add(p)
                continue
            }
            val f = foldToken(p)
            if (f.isEmpty()) continue
            val sb = StringBuilder()
            for (idx in f.indices) {
                val c = f[idx]
                when {
                    idx == 0 -> sb.append(c)
                    c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' || c == 'y' -> Unit
                    c == 'h' && idx == f.length - 1 -> Unit
                    else -> sb.append(c)
                }
            }
            val sk = sb.toString().replace(skelRepeatRegex, "$1")
            if (sk.isNotEmpty()) out.add(sk)
        }
        return out.joinToString(" ")
    }

    private fun phoneticTokens(input: String): List<String> {
        val roman = if (containsDevanagari(input)) toRomanPhonetic(input) else input
        return normalizeRaw(roman)
            .split(' ')
            .filter { it.isNotEmpty() }
            .map { foldToken(it) }
            .filter { it.isNotEmpty() }
    }

    private fun matchesAlias(qTok: String, tTok: String): Boolean =
        aliasGroups.any { qTok in it && tTok in it }

    fun matchScore(query: String, primary: String, secondary: String = ""): Int {
        val qRaw = normalizeRaw(query)
        if (qRaw.isEmpty()) return 1

        val pRaw = normalizeRaw(primary)
        val sRaw = normalizeRaw(secondary)
        val combinedRaw = "$pRaw $sRaw".trim()

        if (pRaw == qRaw) return 1000
        if (pRaw.startsWith(qRaw)) return 900
        if (pRaw.contains(qRaw)) return 800
        if (sRaw.isNotEmpty() && sRaw.contains(qRaw)) return 700

        val qNoSpace = qRaw.replace(" ", "")
        val pRomanJoined = phoneticTokens(primary).joinToString("")
        val qRomanJoined = phoneticTokens(query).joinToString("")
        if (qRomanJoined.isNotEmpty()) {
            if (pRomanJoined == qRomanJoined) return 850
            if (pRomanJoined.startsWith(qRomanJoined)) return 760
            if (pRomanJoined.contains(qRomanJoined)) return 720
        }

        val pSkelJoined = consonantSkeleton(primary).replace(" ", "")
        val qSkelJoined = consonantSkeleton(query).replace(" ", "")
        if (qSkelJoined.length >= 3 && pSkelJoined == qSkelJoined) return 680
        if (qSkelJoined.length >= 4 && pSkelJoined.contains(qSkelJoined)) return 620

        val qRawTokens = qRaw.split(' ').filter { it.isNotEmpty() }
        val qPhonTokens = phoneticTokens(query)
        val qSkelTokens = consonantSkeleton(query).split(' ').filter { it.isNotEmpty() }

        val targetRawTokens = combinedRaw.split(' ').filter { it.isNotEmpty() }
        val targetPhonTokens = phoneticTokens("$primary $secondary")
        val targetSkelTokens = consonantSkeleton("$primary $secondary").split(' ').filter { it.isNotEmpty() }

        if (qPhonTokens.isEmpty() && qRawTokens.isEmpty()) return 0

        var total = 0
        for (i in qPhonTokens.indices) {
            val qRawTok = qRawTokens.getOrElse(i) { "" }
            val qPhonTok = qPhonTokens[i]
            val qSkelTok = qSkelTokens.getOrElse(i) { qPhonTok }
            var best = 0

            for (t in targetRawTokens) {
                if (t == qRawTok) {
                    best = 140
                    break
                }
                if (qRawTok.length >= 2 && t.startsWith(qRawTok) && best < 120) {
                    best = 120
                }
            }
            if (best < 110) {
                for (t in targetPhonTokens) {
                    if (t == qPhonTok) {
                        best = 110
                        break
                    }
                    when {
                        qPhonTok.length >= 2 && t.startsWith(qPhonTok) && best < 95 -> best = 95
                        qPhonTok.length >= 3 && t.contains(qPhonTok) && best < 80 -> best = 80
                        matchesAlias(qPhonTok, t) && best < 90 -> best = 90
                    }
                }
            }
            if (best < 75 && qSkelTok.isNotEmpty()) {
                for (t in targetSkelTokens) {
                    if (t == qSkelTok) {
                        best = 75
                        break
                    }
                    when {
                        qSkelTok.length >= 2 && t.startsWith(qSkelTok) && best < 65 -> best = 65
                        qSkelTok.length >= 3 && t.contains(qSkelTok) && best < 55 -> best = 55
                    }
                }
            }
            if (best == 0 && qNoSpace.length >= 3 && !combinedRaw.contains(qNoSpace)) {
                return 0
            }
            total += best
        }
        return total
    }

    fun matches(query: String, primary: String, secondary: String = ""): Boolean =
        matchScore(query, primary, secondary) > 0
}
