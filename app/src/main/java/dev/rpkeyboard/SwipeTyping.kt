package dev.rpkeyboard

/**
 * Шаг 3 — QuickPath (свайп по буквам) + трекпад пробела.
 * QuickPath, как у iOS: ведёшь палец по буквам без отрыва, отпускаешь —
 * клавиатура вставляет лучшее слово из словаря. Без ML: слово ищется по
 * подпоследовательности посещённых букв (первая и последняя должны совпасть).
 * Честное ограничение: это не нейросетевой декодер Apple — короткие и частые
 * слова распознаются хорошо, редкие и имена — хуже, тогда вставляется сырая
 * последовательность букв.
 *
 * Трекпад пробела, как у iOS: удержание пробела 400 мс переводит клавиатуру
 * в режим трекпада — движение пальца двигает курсор, второй палец — выделение.
 */
object SwipeTyping {

    private val ruWords = listOf(
        "привет", "спасибо", "хорошо", "конечно", "сегодня", "завтра", "потом", "сейчас",
        "человек", "время", "жизнь", "город", "ночь", "день", "дом", "мир", "глаза",
        "сказал", "посмотрел", "улыбнулся", "медленно", "тихо", "быстро", "вдруг", "снова",
        "большой", "тёмный", "холодный", "начал", "пошёл", "пришёл", "встал", "очень"
    )
    private val enWords = listOf(
        "hello", "thanks", "really", "today", "tomorrow", "slowly", "quietly", "suddenly",
        "looked", "smiled", "walked", "dark", "cold", "night", "city", "world", "before",
        "after", "around", "through", "because", "again", "please", "very", "just"
    )

    /** Собирает посещённые буквы (без повторов подряд) и ищет лучшее слово. */
    fun decode(visited: List<String>, langRu: Boolean): String {
        if (visited.isEmpty()) return ""
        val path = visited.fold(StringBuilder()) { acc, letter ->
            if (acc.isEmpty() || acc.last().toString() != letter) acc.append(letter) else acc
        }.toString().lowercase()
        if (path.length < 2) return path
        val dict = if (langRu) ruWords else enWords
        val candidates = dict.filter { word ->
            word.first() == path.first() && word.last() == path.last() && isSubsequence(word, path)
        }
        // Лучшее — самое близкое по длине к пути, затем самое короткое.
        return candidates.minByOrNull { kotlin.math.abs(it.length - path.length) } ?: path
    }

    /** Слово — подпоследовательность пути (буквы идут в том же порядке). */
    private fun isSubsequence(word: String, path: String): Boolean {
        var i = 0
        for (ch in path) {
            if (i < word.length && word[i] == ch) i++
        }
        return i == word.length
    }

    /** Трекпад: каждые 30px горизонтального движения — 1 символ курсора. */
    fun trackpadSteps(dxPx: Float, accumulated: Float): Pair<Int, Float> {
        val total = accumulated + dxPx
        val steps = (total / 30f).toInt()
        return steps to (total - steps * 30f)
    }
}
