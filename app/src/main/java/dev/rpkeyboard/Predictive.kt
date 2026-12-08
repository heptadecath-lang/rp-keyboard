package dev.rpkeyboard

/**
 * Шаг 2 — Predictive Text (ряд подсказок над клавиатурой, как у iOS).
 * Простой словарь без ML: частые слова RU/EN + слова из текущего предложения.
 * Тап по подсказке вставляет слово, inline-предсказание — первая подсказка
 * показывается в средней ячейке ряда и принимается пробелом, если включено.
 */
object Predictive {

    private val ruWords = listOf(
        "я", "ты", "он", "она", "мы", "вы", "они", "это", "что", "как", "когда", "где",
        "очень", "тоже", "также", "потом", "сейчас", "сегодня", "завтра", "вчера",
        "привет", "спасибо", "пожалуйста", "хорошо", "плохо", "нормально", "конечно", "может",
        "потому", "поэтому", "однако", "например", "вообще", "правда", "наверное", "кажется",
        "человек", "время", "жизнь", "день", "ночь", "дом", "город", "мир", "глаза", "руки",
        "сказал", "сказала", "посмотрел", "посмотрела", "улыбнулся", "вздохнул", "кивнул",
        "медленно", "тихо", "громко", "быстро", "осторожно", "внимательно", "вдруг", "снова",
        "большой", "маленький", "новый", "старый", "тёмный", "светлый", "холодный", "тёплый",
        "начал", "закончил", "пошёл", "пришёл", "встал", "сел", "лёг", "взял", "дал", "ушёл"
    )

    private val enWords = listOf(
        "the", "and", "you", "that", "with", "this", "have", "from", "they", "were",
        "hello", "thanks", "please", "really", "very", "just", "like", "know", "think", "feel",
        "slowly", "quietly", "suddenly", "again", "today", "tonight", "tomorrow", "yesterday",
        "looked", "smiled", "nodded", "sighed", "whispered", "shouted", "walked", "stood",
        "dark", "cold", "warm", "bright", "heavy", "silent", "empty", "broken", "sharp",
        "man", "woman", "eyes", "hands", "voice", "door", "room", "night", "city", "world",
        "before", "after", "behind", "around", "through", "between", "without", "because"
    )

    /** Три подсказки по префиксу текущего слова. Пустой префикс — частые слова. */
    fun suggest(prefix: String, langRu: Boolean, recentWords: List<String>): List<String> {
        val dict = if (langRu) ruWords else enWords
        val p = prefix.lowercase().trim()
        val fromRecent = recentWords.filter { it.startsWith(p) && it.length > p.length }.distinct()
        val fromDict = if (p.isEmpty()) dict.take(3)
        else dict.filter { it.startsWith(p) && it != p }
        return (fromRecent + fromDict).distinct().take(3)
    }

    /** Inline-предсказание: лучшее продолжение текущего слова, или null. */
    fun inlinePrediction(prefix: String, langRu: Boolean, recentWords: List<String>): String? {
        if (prefix.length < 2) return null
        return suggest(prefix, langRu, recentWords).firstOrNull()
    }
}
