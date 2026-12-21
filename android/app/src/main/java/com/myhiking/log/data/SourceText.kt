package com.myhiking.log.data

// same cleanup for top 100 CSV text and 산림청 API text
// sentences stay as in the source, only layout / symbols are fixed

private val FullWidth = mapOf(
    '！' to '!', '？' to '?', '，' to ',', '（' to '(', '）' to ')', '［' to '[', '］' to ']',
    'ㆍ' to '·', '`' to '\''
)

// compiled once, not per line (top 100 parse on cold start)
private val ListMark = Regex("^[->]\\s*")
private val SentenceGap = Regex("(?<=[가-힣]\\.)(?=[가-힣A-Za-z])")
private val OpenParenSpace = Regex("\\(\\s+")
private val CloseParenSpace = Regex("\\s+\\)")
private val Tagline = Regex("^\\[([^\\]]+)]\\s*")
private val CourseAfterText = Regex("(?<=\\S)코스")
private val CourseBeforeNumber = Regex("코스(?=\\d)")
private val DownhillOnly = Regex("\\s*\\(하산전용\\)")
private val OneWayPrefix = Regex("^\\((편도|왕복)\\)\\s*")

// runs of whitespace (incl. U+3000) -> one space, trimmed. regex \s+ was the slowest step on Android (ICU)
private fun String.collapseSpaces(): String {
    val out = StringBuilder(length)
    var gap = false
    for (c in this) {
        if (c.isWhitespace()) {
            gap = out.isNotEmpty()
        } else {
            if (gap) out.append(' ')
            out.append(c)
            gap = false
        }
    }
    return out.toString()
}

private fun String.halfWidth(): String {
    val out = StringBuilder(length)
    for (c in this) out.append(FullWidth[c] ?: c)
    return out.toString()
}

// paragraphs split by a blank line, list items ("- ...") one per line
fun tidyText(raw: String): String {
    val lines = raw
        .replace("\r\n", "\n").replace('\r', '\n')
        .halfWidth()
        .split('\n')
        .map { tidyLine(it) }
        // "- A - B" -> two items
        .flatMap { if (it.startsWith("- ")) it.split(" - ").map { item -> "- " + item.removePrefix("- ").trim() } else listOf(it) }
        .filter { it.isNotEmpty() && it != "- " }
    return buildString {
        lines.forEachIndexed { i, line ->
            if (i > 0) append(if (line.startsWith("- ")) "\n" else "\n\n")
            append(line)
        }
    }
}

private fun tidyLine(raw: String): String = raw
    .collapseSpaces()
    .replace("->", "→")
    .replace(ListMark, "- ")
    // "있다.산은" -> "있다. 산은"
    .replace(SentenceGap, " ")
    .replace(" ,", ",")
    .replace(OpenParenSpace, "(").replace(CloseParenSpace, ")")
    .let { if (it == "-") "" else it }

fun tidyAddress(raw: String): String =
    raw.halfWidth().collapseSpaces()

// "[소양강 비경 담은 신비한 암봉]\n가리산은 ..." -> ("소양강 비경 담은 신비한 암봉", "가리산은 ...")
fun splitTagline(text: String): Pair<String?, String> {
    val m = Tagline.find(text) ?: return null to text
    return m.groupValues[1].trim() to text.substring(m.range.last + 1)
}

// "기타코스1" -> "기타 코스 1", "코스2(하산전용)" -> "코스 2 (하산 전용)"
fun tidyCourseLabel(raw: String): String = raw
    .replace(CourseAfterText, " 코스")
    .replace(CourseBeforeNumber, "코스 ")
    .replace(DownhillOnly, " (하산 전용)")
    .trim()

// "(편도)약 1시간 50분" -> "편도 약 1시간 50분"
fun tidyDuration(raw: String): String =
    raw.replace(OneWayPrefix, "$1 ").trim()

// "A ① - B ② - C" -> "A ① → B ② → C"
fun tidyRoute(raw: String): String = tidyLine(raw).replace(" - ", " → ")
