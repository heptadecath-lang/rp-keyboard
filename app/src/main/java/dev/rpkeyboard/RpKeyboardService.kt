package dev.rpkeyboard

import android.graphics.Color
import android.graphics.Typeface
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputConnection
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread

/**
 * Системная клавиатура (InputMethodService).
 * Дизайн как у iOS: светлый фон #D1D3D8 / тёмный #1C1C1E, белые буквенные клавиши,
 * серые функциональные, скруглённые углы ~8.5 dp, зазор 6 dp, ряды 10 / 9 / 7 клавиш.
 * Раскладки: RU, EN, цифры/символы. Кнопка ✦ — ИИ, ■ — стоп печати, стиль — циклический переключатель.
 */
class RpKeyboardService : InputMethodService() {

    private lateinit var settings: Settings
    private var langRu = true
    private var shift = false
    private var capsLock = false
    private var symbolsMode = false
    private var symbolsPage2 = false
    private var typer: HumanTyper? = null
    private var aiButton: Button? = null
    private var stopButton: Button? = null
    private var styleButton: Button? = null
    private var rootView: LinearLayout? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    // RU: йцукен / EN: qwerty — по 3 ряда букв + нижний ряд.
    private val ruRows = listOf(
        listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з"),
        listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж"),
        listOf("я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "х")
    )
    private val enRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("z", "x", "c", "v", "b", "n", "m")
    )
    private val numRows = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("-", "/", ":", ";", "(", ")", "₽", "&", "@", "\""),
        listOf("#+=", ".", ",", "?", "!", "'", "*", "~", "%", "+")
    )
    private val symRows = listOf(
        listOf("[", "]", "{", "}", "#", "%", "^", "*", "+", "="),
        listOf("_", "\\", "|", "~", "<", ">", "€", "£", "¥", "•"),
        listOf(".", ",", "?", "!", "'", "\"", ":", ";", "/", "@")
    )

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
    }

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        rootView = root
        rebuildKeyboard(root)
        return root
    }

    override fun onStartInputView(info: android.view.inputmethod.EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        rootView?.let { rebuildKeyboard(it) }
    }

    private fun isDark(): Boolean =
        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    private fun rebuildKeyboard(root: LinearLayout) {
        root.removeAllViews()
        val dark = isDark()
        root.setBackgroundColor(if (dark) Color.parseColor("#1C1C1E") else Color.parseColor("#D1D3D8"))

        // Верхняя панель: ✦ ИИ, стиль, стоп.
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        aiButton = makeKey("✦ ИИ", isFunction = true, dark = dark, weight = 1f) { onAiButton() }
        styleButton = makeKey(styleShort(), isFunction = true, dark = dark, weight = 1f) { cycleStyle() }
        stopButton = makeKey("■ Стоп", isFunction = true, dark = dark, weight = 1f) { typer?.stop(); toast("Печать остановлена") }
        top.addView(aiButton); top.addView(styleButton); top.addView(stopButton)
        root.addView(top)

        val rows = when {
            symbolsMode && symbolsPage2 -> symRows
            symbolsMode -> numRows
            langRu -> ruRows
            else -> enRows
        }
        rows.forEachIndexed { rowIndex, row ->
            val rowLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            if (rowIndex == 2) {
                rowLayout.addView(makeKey(if (capsLock) "⇪" else if (shift) "⇧" else "⇧", isFunction = true, dark = dark, weight = 1.4f) { onShift() })
            }
            row.forEach { label ->
                val shown = if (shift || capsLock) label.uppercase() else label
                rowLayout.addView(makeKey(shown, isFunction = false, dark = dark, weight = 1f) { onLetter(label) })
            }
            if (rowIndex == 2) {
                rowLayout.addView(makeKey("⌫", isFunction = true, dark = dark, weight = 1.4f) { onBackspace() })
            }
            root.addView(rowLayout)
        }

        // Нижний ряд: 123 / ABC, язык, пробел, Enter.
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        bottom.addView(makeKey(if (symbolsMode) "АБВ" else "123", isFunction = true, dark = dark, weight = 1.2f) {
            symbolsMode = !symbolsMode; symbolsPage2 = false; rebuildKeyboard(root)
        })
        bottom.addView(makeKey(if (langRu) "RU" else "EN", isFunction = true, dark = dark, weight = 1f) {
            langRu = !langRu; rebuildKeyboard(root)
        })
        bottom.addView(makeKey("пробел", isFunction = false, dark = dark, weight = 3.2f) { commitText(" ") })
        bottom.addView(makeKey("⏎", isFunction = true, dark = dark, weight = 1.2f) { commitText("\n") })
        root.addView(bottom)
    }

    private fun styleShort(): String = when {
        settings.customStyle.isNotBlank() -> "Стиль: свой"
        else -> "Стиль: ${settings.style.labelRu}"
    }

    private fun cycleStyle() {
        val values = Settings.WritingStyle.values()
        val next = values[(values.indexOf(settings.style) + 1) % values.size]
        settings.style = next
        settings.customStyle = ""
        toast("Стиль: ${next.labelRu}")
        rootView?.let { rebuildKeyboard(it) }
    }

    private fun makeKey(label: String, isFunction: Boolean, dark: Boolean, weight: Float, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 22f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            setTextColor(if (dark) Color.WHITE else Color.BLACK)
            val bgColor = if (isFunction) {
                if (dark) Color.parseColor("#636366") else Color.parseColor("#ABADB2")
            } else {
                if (dark) Color.parseColor("#7A7A7E") else Color.WHITE
            }
            // iOS: скруглённые клавиши ~6dp, без прямоугольных углов, с лёгкой тенью.
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = dp(6).toFloat()
                setColor(bgColor)
                if (!isFunction && !dark) {
                    // тонкая тень-подложка светлой клавиши, как у iOS
                    setStroke(dp(1), Color.parseColor("#00000000"))
                }
            }
            elevation = if (dark) 0f else dp(1).toFloat()
            stateListAnimator = null
            val params = LinearLayout.LayoutParams(0, dp(46), weight)
            params.setMargins(dp(3), dp(5), dp(3), dp(5))
            layoutParams = params
            setPadding(0, 0, 0, dp(2))
            setOnClickListener { onClick() }
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun onLetter(label: String) {
        val text = if (shift || capsLock) label.uppercase() else label
        commitText(text)
        if (shift && !capsLock) { shift = false; rootView?.let { rebuildKeyboard(it) } }
    }

    private fun onShift() {
        if (shift) { capsLock = true; shift = false } else { shift = !shift }
        rootView?.let { rebuildKeyboard(it) }
    }

    private fun onBackspace() {
        currentInputConnection?.deleteSurroundingText(1, 0)
    }

    private fun commitText(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    /** Затравка = текст слева от курсора (до 500 символов). Если поле пустое — просим написать затравку. */
    private fun currentSeed(): String {
        val ic: InputConnection = currentInputConnection ?: return ""
        val before = ic.getTextBeforeCursor(500, 0)?.toString().orEmpty()
        // Берём последнее предложение / последние слова как затравку.
        return before.trim().takeLast(200)
    }

    private fun onAiButton() {
        val seed = currentSeed()
        if (seed.isBlank()) { toast("Напиши короткую затравку, например «он злится», и жми ✦"); return }
        if (typer?.isRunning == true) { toast("Уже печатаю…"); return }
        val keyOk = when (settings.provider) {
            Settings.Provider.GEMINI -> settings.geminiKey.isNotBlank()
            Settings.Provider.CLAUDE -> settings.claudeKey.isNotBlank()
        }
        if (!keyOk) { toast("Нет ключа ИИ — открой приложение RP Keyboard и вставь ключ"); return }
        toast("✦ Пишу ответ…")
        thread {
            when (val result = AiClient.generate(settings, seed)) {
                is AiClient.Result.Ok -> mainHandler.post { startHumanTyping(result.text) }
                is AiClient.Result.Error -> mainHandler.post { toast(result.message) }
            }
        }
    }

    private fun startHumanTyping(text: String) {
        typer?.stop()
        val ic = currentInputConnection
        typer = HumanTyper(settings.typingSpeed,
            onChar = { ch -> ic?.commitText(ch.toString(), 1) },
            onDone = { toast("Готово") }
        )
        typer?.type(text)
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
