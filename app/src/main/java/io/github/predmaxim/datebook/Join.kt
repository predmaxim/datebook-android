package io.github.predmaxim.datebook

// Только https и только эти сервисы: значок камеры не должен открывать случайную ссылку из приглашения.
// Правила — из scripts/omcal/model.py календаря для компьютера (omarchy-datebook-calendar).
private val PATTERNS = listOf(
    """https://teams\.(?:microsoft|live)\.com/(?:l/meetup-join|meet)/[^\s"'<>]+""",
    """https://(?:[\w-]+\.)?zoom\.us/(?:j|my|w|s)/[^\s"'<>]+""",
    """https://meet\.google\.com/[a-z]{3}-[a-z]{4}-[a-z]{3}(?:\?[^\s"'<>]*)?""",
    """https://[\w-]+\.webex\.com/[^\s"'<>]+""",
    """https://telemost\.(?:360\.)?yandex\.ru/j/[^\s"'<>]+""",
).map { Regex(it, RegexOption.IGNORE_CASE) }

private val HREF = Regex("""href\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
private val TAG = Regex("<[^>]+>")

/** Первая ссылка на встречу в этих текстах. Сначала адреса из href, потом видимый текст. */
fun findJoin(vararg texts: String?): String? = texts.filterNotNull().firstNotNullOfOrNull { text ->
    val hrefs = HREF.findAll(text).joinToString(" ") { it.groupValues[1] }
    val plain = (hrefs + " " + TAG.replace(text, " ")).replace("&amp;", "&")
    PATTERNS.firstNotNullOfOrNull { it.find(plain) }?.value?.trimEnd('.', ',', ')', ';', '>')
}
