package dev.rpkeyboard

/**
 * Шаг 4 — фишки iOS, не требующие отдельного экрана.
 * Автокоррекция (маленькая карта частых опечаток), Text Replacement
 * (сокращение → фраза, как в iOS Settings > General > Keyboard),
 * эмодзи-набор для панели, двойной пробел и автозаглавная — логика
 * в RpKeyboardService, карта опечаток и разбор замен — здесь.
 */
object KeyboardExtras {

    /** Частые опечатки RU/EN → правильное написание. */
    private val typoMap = mapOf(
        "што" to "что", "канешна" to "конечно", "пожалста" to "пожалуйста",
        "щас" to "сейчас", "ваще" to "вообще", "оч" to "очень",
        "teh" to "the", "recieve" to "receive", "adress" to "address",
        "thier" to "their", "dont" to "don't", "cant" to "can't", "im" to "I'm"
    )

    fun autocorrect(word: String): String? = typoMap[word.lowercase()]

    /** Разбор Text Replacement из настроек: формат «сокр=фраза; сокр2=фраза2». */
    fun parseReplacements(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return raw.split(";").mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) null
            else part.substring(0, eq).trim() to part.substring(eq + 1).trim()
        }.filter { it.first.isNotEmpty() && it.second.isNotEmpty() }.toMap()
    }

    /** Эмодзи-панель: частые эмодзи, как в iOS emoji-клавиатуре (без поиска). */
    val emojiSet: List<String> = listOf(
        "😀", "😂", "😍", "😎", "😭", "😡", "🤔", "😴",
        "👍", "👎", "🙏", "👏", "💪", "🔥", "❤️", "💔",
        "🎉", "🎮", "⚔️", "🛡️", "🌙", "⭐", "💀", "👻",
        "🐺", "🦅", "🌲", "🏠", "🚗", "🔫", "💣", "🩸"
    )
}
