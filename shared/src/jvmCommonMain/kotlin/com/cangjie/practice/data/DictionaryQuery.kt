package com.cangjie.practice.data

/** UTF-16 offset at a Unicode scalar boundary, also valid for supplementary Han. */
internal fun CharSequence.endOfCodePoints(limit: Int): Int {
    require(limit >= 0)
    if (length <= limit) return length
    var pos = 0
    var remaining = limit
    while (pos < length && remaining-- > 0) pos += Character.charCount(Character.codePointAt(this, pos))
    return pos
}

internal fun String.takeCodePoints(limit: Int): String = substring(0, endOfCodePoints(limit))

internal fun String.practiceCharacters(): List<Int> = buildList {
    var i = 0
    while (i < this@practiceCharacters.length) {
        val cp = codePointAt(i)
        if (UnicodeBlocks.isHan(cp)) add(cp)
        i += Character.charCount(cp)
    }
}

/** A code can contain at most six letters. Collapse equivalent stars before SQLite GLOB. */
internal fun codePattern(raw: String, prefix: Boolean): String? {
    val out = StringBuilder()
    var length = 0
    for (key in raw) {
        if (key.isWhitespace()) continue
        val ch = key.lowercaseChar()
        if (ch == '*') {
            if (out.lastOrNull() != '*') out.append('*')
        } else {
            if (ch !in 'a'..'z' && ch != '?' || ++length > Cangjie.MAX_CODE_LEN) return null
            out.append(ch)
        }
    }
    if (out.isEmpty()) return null
    if (prefix && out.last() != '*') out.append('*')
    return out.toString()
}

private val unicodeLiteral = Regex("""(?i)(?:U\+|0x)([0-9a-f]{4,6})""")

/** Search by scalar, text, radicals or keys. Keep exact compatibility characters intact. */
internal fun CangjieDb.lookup(raw: String, gen: Int): List<LookupMatch> {
    val query = raw.trim()
    if (query.isEmpty()) return emptyList()
    val literal = unicodeLiteral.matchEntire(query)
    val points = if (literal != null) {
        val cp = literal.groupValues[1].toInt(16)
        if (!Character.isValidCodePoint(cp) || cp in 0xD800..0xDFFF) return emptyList()
        listOf(cp)
    } else query.codePoints().toArray().distinct()

    fun byChars(): List<LookupMatch> {
        val entries = infos(points)
        return points.mapNotNull { cp -> entries[cp]?.let { LookupMatch(it, it.primary(gen)) } }
    }
    if (literal != null) return byChars()
    val compact = query.filterNot { it.isWhitespace() }
    val keys = buildString {
        for (ch in compact) append(
            Cangjie.keyOf(ch) ?: when (ch) {
                in 'Ａ'..'Ｚ', in 'ａ'..'ｚ', '＊', '？' -> (ch.code - 0xFEE0).toChar()
                else -> ch
            }
        )
    }
    val hasRadicals = compact.any { Cangjie.keyOf(it) != null }
    if (hasRadicals && compact.length == 1) return byChars()
    if (keys.any { it.code > 127 }) return byChars()
    val matches = byCode(gen, keys, prefix = '*' !in keys && '?' !in keys)
    return if (matches.isEmpty() && hasRadicals && compact.all { Cangjie.keyOf(it) != null }) byChars() else matches
}
