package dev.rpkeyboard

/** Постобработка сгенерированного текста: пунктуация, пробелы, заглавная буква. */
object TextPostProcessor {
    fun process(raw: String): String {
        var text = raw.trim()
        // Убрать обёртку в кавычки, если модель обернула весь ответ.
        if (text.length >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            text = text.substring(1, text.length - 1).trim()
        }
        // Пробел после , . ! ? : ; — и никакого пробела перед ними.
        text = text.replace(Regex("\\s+([,.!?:;])"), "$1")
        text = text.replace(Regex("([,.!?:;])([^\\s*\"'«])"), "$1 $2")
        // Без двойных пробелов.
        text = text.replace(Regex("\\s+"), " ")
        // Первая буква — заглавная.
        if (text.isNotEmpty()) {
            text = text[0].uppercaseChar() + text.substring(1)
        }
        // Буква после . ! ? — заглавная.
        val sb = StringBuilder(text)
        var i = 0
        while (i < sb.length - 2) {
            if (sb[i] in ".!?" && sb[i + 1] == ' ' && sb[i + 2].isLetter()) {
                sb.setCharAt(i + 2, sb[i + 2].uppercaseChar())
            }
            i++
        }
        return sb.toString().trim()
    }
}
