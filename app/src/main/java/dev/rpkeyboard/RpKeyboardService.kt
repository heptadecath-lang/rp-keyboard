package dev.rpkeyboard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.SoundEffectConstants
import android.view.View
import android.view.inputmethod.InputConnection
import android.inputmethodservice.InputMethodService
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread

/**
 * Системная клавиатура (InputMethodService), дизайн iOS 26 Liquid Glass.
 *
 * Шаг 1 — Liquid Glass: полупрозрачный фон (GlassTheme), клавиши 10dp,
 * градиент-блик сверху, тень; режимы Default / Tinted / Clear (iOS 26.1);
 * Character Preview — всплывающая увеличенная буква при нажатии.
 * Шаг 2 — Predictive Text: ряд подсказок над клавиатурой, тап вставляет слово.
 * Шаг 3 — QuickPath: свайп по буквам собирает слово; пробел-трекатпад:
 * удержание пробела 400 мс — движение пальца двигает курсор.
 * Шаг 4 — двойной пробел = ". ", автокоррекция, автозаглавная,
 * эмодзи-панель, диктация (SpeechRecognizer), режим одной руки,
 * звук/вибрация, Text Replacement.
 *
 * Сохранено: ✦ ИИ Gemini 3.8 Flash, печать как человек, пунктуация,
 * предложения минимум 8 слов, стили, персонаж.
 */
class RpKeyboardService : InputMethodService() {

    private lateinit var settings: Settings
    private var langRu = true
    private var shift = false
    private var capsLock = false
    private var symbolsMode = false
    private var symbolsPage2 = false
    private var typer: HumanTyper? = null
    private var capitalizeNext = true
    private var emojiVisible = false
    private var speechRecognizer: SpeechRecognizer? = null

    private var rootView: LinearLayout? = null
    private var suggestionViews: List<TextView> = emptyList()
    private var emojiPanel: LinearLayout? = null
    private var keyPreview: KeyPreview? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val letterKeyViews = mutableListOf<Pair<String, Button>>()
    private var recentWords = mutableListOf<String>()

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
        keyPreview = KeyPreview(this)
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

    override fun onDestroy() {
        speechRecognizer?.destroy()
        super.onDestroy()
    }

    private fun isDark(): Boolean =
        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    private fun glassMode(): GlassTheme.Mode = when (settings.glassMode) {
        Settings.GlassMode.TINTED -> GlassTheme.Mode.TINTED
        Settings.GlassMode.CLEAR -> GlassTheme.Mode.CLEAR
        else -> GlassTheme.Mode.DEFAULT
    }

    private fun rebuildKeyboard(root: LinearLayout) {
        root.removeAllViews()
        letterKeyViews.clear()
        val dark = isDark()
        val mode = glassMode()
        root.background = GlassTheme.backgroundDrawable(dark, mode)
        // Шаг 4 — режим одной руки: клавиатура занимает 75% ширины с нужной стороны.
        val screenW = resources.displayMetrics.widthPixels
        val sidePad = (screenW * 0.25).toInt()
        when (settings.oneHanded) {
            Settings.OneHanded.LEFT -> root.setPadding(dp(4), dp(6), sidePad, dp(6))
            Settings.OneHanded.RIGHT -> root.setPadding(sidePad, dp(6), dp(4), dp(6))
            else -> root.setPadding(dp(4), dp(6), dp(4), dp(6))
        }

        // Шаг 2 — ряд подсказок.
        if (settings.predictiveEnabled) {
            val suggRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val views = (0..2).map {
                TextView(this).apply {
                    textSize = 15f
                    setTextColor(if (dark) Color.WHITE else Color.BLACK)
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(4), dp(8), dp(4))
                    layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f)
                }
            }
            suggestionViews = views
            views.forEachIndexed { index, tv ->
                tv.setOnClickListener { onSuggestionTap(index) }
                suggRow.addView(tv)
            }
            root.addView(suggRow)
            updateSuggestions()
        } else {
            suggestionViews = emptyList()
        }

        // Верхняя панель: ✦ ИИ, стиль, стоп, эмодзи, микрофон, одна рука.
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        top.addView(makeKey("✦ ИИ", isFunction = true, dark = dark, mode = mode, weight = 1.2f, textSize = 16f) { onAiButton() })
        top.addView(makeKey(styleShort(), isFunction = true, dark = dark, mode = mode, weight = 1.2f, textSize = 13f) { cycleStyle() })
        top.addView(makeKey("■", isFunction = true, dark = dark, mode = mode, weight = 0.7f, textSize = 16f) { typer?.stop(); toast("Печать остановлена") })
        top.addView(makeKey("😀", isFunction = true, dark = dark, mode = mode, weight = 0.7f, textSize = 16f) { toggleEmojiPanel() })
        top.addView(makeKey("🎤", isFunction = true, dark = dark, mode = mode, weight = 0.7f, textSize = 16f) { startDictation() })
        top.addView(makeKey("⇄", isFunction = true, dark = dark, mode = mode, weight = 0.7f, textSize = 16f) { cycleOneHanded() })
        root.addView(top)

        // Шаг 4 — эмодзи-панель (скрыта по умолчанию).
        emojiPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        KeyboardExtras.emojiSet.chunked(8).forEach { rowEmojis ->
            val rowLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            rowEmojis.forEach { emoji ->
                rowLayout.addView(makeKey(emoji, isFunction = false, dark = dark, mode = mode, weight = 1f, textSize = 20f) {
                    commitText(emoji)
                })
            }
            emojiPanel?.addView(rowLayout)
        }
        root.addView(emojiPanel)

        val rows = when {
            symbolsMode && symbolsPage2 -> symRows
            symbolsMode -> numRows
            langRu -> ruRows
            else -> enRows
        }
        rows.forEachIndexed { rowIndex, row ->
            val rowLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            if (rowIndex == 2) {
                rowLayout.addView(makeKey(if (capsLock) "⇪" else "⇧", isFunction = true, dark = dark, mode = mode, weight = 1.4f) { onShift() })
            }
            row.forEach { label ->
                val shown = if (shift || capsLock) label.uppercase() else label
                val btn = makeKey(shown, isFunction = false, dark = dark, mode = mode, weight = 1f)
                attachLetterTouch(btn, label)
                letterKeyViews.add(label to btn)
                rowLayout.addView(btn)
            }
            if (rowIndex == 2) {
                rowLayout.addView(makeKey("⌫", isFunction = true, dark = dark, mode = mode, weight = 1.4f) { onBackspace() })
            }
            root.addView(rowLayout)
        }

        // Нижний ряд: 123 / ABC, язык, пробел (трекпад), Enter.
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        bottom.addView(makeKey(if (symbolsMode) "АБВ" else "123", isFunction = true, dark = dark, mode = mode, weight = 1.2f) {
            symbolsMode = !symbolsMode; symbolsPage2 = false; rebuildKeyboard(root)
        })
        bottom.addView(makeKey(if (langRu) "RU" else "EN", isFunction = true, dark = dark, mode = mode, weight = 1f) {
            langRu = !langRu; rebuildKeyboard(root)
        })
        val spaceBtn = makeKey("пробел", isFunction = false, dark = dark, mode = mode, weight = 3.2f)
        attachSpaceTouch(spaceBtn)
        bottom.addView(spaceBtn)
        bottom.addView(makeKey("⏎", isFunction = true, dark = dark, mode = mode, weight = 1.2f) { onEnter() })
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

    private fun cycleOneHanded() {
        settings.oneHanded = when (settings.oneHanded) {
            Settings.OneHanded.OFF -> Settings.OneHanded.LEFT
            Settings.OneHanded.LEFT -> Settings.OneHanded.RIGHT
            else -> Settings.OneHanded.OFF
        }
        toast("Одна рука: ${settings.oneHanded.name}")
        rootView?.let { rebuildKeyboard(it) }
    }

    private fun toggleEmojiPanel() {
        emojiVisible = !emojiVisible
        emojiPanel?.visibility = if (emojiVisible) View.VISIBLE else View.GONE
    }

    // ---------- Шаг 1: клавиши Liquid Glass + preview ----------

    private fun makeKey(
        label: String, isFunction: Boolean, dark: Boolean, mode: GlassTheme.Mode,
        weight: Float, textSize: Float = 22f, onClick: (() -> Unit)? = null
    ): Button {
        return Button(this).apply {
            text = label
            this.textSize = textSize
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            setTextColor(GlassTheme.keyTextColor(dark))
            background = GlassTheme.keyDrawable(isFunction, dark, mode)
            elevation = if (dark) 0f else dp(2).toFloat()
            stateListAnimator = null
            val params = LinearLayout.LayoutParams(0, dp(46), weight)
            params.setMargins(dp(3), dp(5), dp(3), dp(5))
            layoutParams = params
            setPadding(0, 0, 0, dp(2))
            if (onClick != null) setOnClickListener { keyFeedback(this); onClick() }
        }
    }

    private fun keyFeedback(view: View) {
        if (settings.soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
        if (settings.vibrationEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // ---------- Шаг 3: свайп QuickPath ----------

    private fun attachLetterTouch(button: Button, label: String) {
        var visited = mutableListOf<String>()
        var startX = 0f
        var startY = 0f
        var moved = false
        button.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    visited = mutableListOf(label)
                    startX = event.rawX; startY = event.rawY; moved = false
                    keyPreview?.show(view, if (shift || capsLock) label.uppercase() else label, isDark())
                    keyFeedback(view)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - startX
                    val dy = event.rawY - startY
                    if (dx * dx + dy * dy > 30 * 30) moved = true
                    if (moved) {
                        val hit = keyAt(event.rawX, event.rawY)
                        if (hit != null && (visited.isEmpty() || visited.last() != hit)) {
                            visited.add(hit)
                            val hitView = letterKeyViews.firstOrNull { it.first == hit }?.second
                            if (hitView != null) keyPreview?.show(hitView, hit, isDark())
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    keyPreview?.hide()
                    if (moved && visited.size >= 3) {
                        val word = SwipeTyping.decode(visited, langRu)
                        commitSwipeWord(word)
                    } else {
                        onLetter(label)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun keyAt(rawX: Float, rawY: Float): String? {
        val rect = Rect()
        val loc = IntArray(2)
        for ((label, view) in letterKeyViews) {
            view.getLocationOnScreen(loc)
            rect.set(loc[0], loc[1], loc[0] + view.width, loc[1] + view.height)
            if (rect.contains(rawX.toInt(), rawY.toInt())) return label
        }
        return null
    }

    private fun commitSwipeWord(word: String) {
        if (word.isEmpty()) return
        val out = if (capitalizeNext && settings.autoCapitalizeEnabled) {
            capitalizeNext = false
            word.replaceFirstChar { it.uppercaseChar() }
        } else word
        commitText(out)
        recentWords.add(out.lowercase())
        if (recentWords.size > 50) recentWords.removeAt(0)
        updateSuggestions()
    }

    // ---------- Шаг 3: трекпад пробела ----------

    private fun attachSpaceTouch(button: Button) {
        var trackpadActive = false
        var downX = 0f
        var accumX = 0f
        var downTime = 0L
        val enterTrackpad = Runnable {
            trackpadActive = true
            toast("Трекпад: двигай палец — курсор")
        }
        button.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    trackpadActive = false
                    downX = event.rawX; accumX = 0f; downTime = System.currentTimeMillis()
                    mainHandler.postDelayed(enterTrackpad, 400)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (trackpadActive) {
                        val (steps, rest) = SwipeTyping.trackpadSteps(event.rawX - downX, accumX)
                        accumX = rest
                        downX = event.rawX
                        moveCursor(steps)
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(enterTrackpad)
                    if (trackpadActive) {
                        trackpadActive = false
                    } else if (System.currentTimeMillis() - downTime < 400) {
                        onSpace()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun moveCursor(steps: Int) {
        val ic = currentInputConnection ?: return
        val keyCode = if (steps >= 0) android.view.KeyEvent.KEYCODE_DPAD_RIGHT else android.view.KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(steps)) {
            ic.sendKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, keyCode))
            ic.sendKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, keyCode))
        }
    }

    // ---------- Ввод: буквы, пробел, Enter, Backspace ----------

    private fun onLetter(label: String) {
        var text = if (shift || capsLock) label.uppercase() else label
        if (capitalizeNext && settings.autoCapitalizeEnabled && text[0].isLetter()) {
            text = text.uppercase()
            capitalizeNext = false
        }
        commitText(text)
        if (shift && !capsLock) { shift = false; rootView?.let { rebuildKeyboard(it) } }
        updateSuggestions()
    }

    /** Шаг 4: двойной пробел = ". ", автокоррекция и Text Replacement перед пробелом. */
    private fun onSpace() {
        val ic = currentInputConnection
        val before = ic?.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        if (settings.doubleSpacePeriodEnabled && before.endsWith(" ")) {
            ic?.deleteSurroundingText(1, 0)
            commitText(". ")
            capitalizeNext = true
            updateSuggestions()
            return
        }
        applyWordFinalFixes()
        commitText(" ")
        updateSuggestions()
    }

    private fun onEnter() {
        applyWordFinalFixes()
        commitText("\n")
        capitalizeNext = true
        updateSuggestions()
    }

    private fun applyWordFinalFixes() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        val word = before.takeLastWhile { it.isLetterOrDigit() || it == '-' }
        if (word.isEmpty()) return
        // 1) Text Replacement имеет приоритет.
        val replacement = KeyboardExtras.parseReplacements(settings.textReplacements)[word.lowercase()]
        if (replacement != null) {
            ic.deleteSurroundingText(word.length, 0)
            commitText(replacement)
            return
        }
        // 2) Автокоррекция частых опечаток.
        if (settings.autoCorrectEnabled) {
            val fixed = KeyboardExtras.autocorrect(word)
            if (fixed != null && fixed != word) {
                ic.deleteSurroundingText(word.length, 0)
                commitText(fixed)
            }
        }
    }

    private fun onShift() {
        if (shift) { capsLock = true; shift = false } else { shift = !shift }
        rootView?.let { rebuildKeyboard(it) }
    }

    private fun onBackspace() {
        currentInputConnection?.deleteSurroundingText(1, 0)
        updateSuggestions()
    }

    private fun commitText(text: String) {
        currentInputConnection?.commitText(text, 1)
    }

    // ---------- Шаг 2: предиктивный ряд ----------

    private fun currentWordPrefix(): String {
        val before = currentInputConnection?.getTextBeforeCursor(100, 0)?.toString().orEmpty()
        return before.takeLastWhile { it.isLetter() }
    }

    private fun updateSuggestions() {
        if (!settings.predictiveEnabled || suggestionViews.isEmpty()) return
        val prefix = currentWordPrefix()
        val suggestions = Predictive.suggest(prefix, langRu, recentWords)
        suggestionViews.forEachIndexed { index, tv ->
            tv.text = suggestions.getOrNull(index) ?: ""
        }
    }

    private fun onSuggestionTap(index: Int) {
        val word = suggestionViews.getOrNull(index)?.text?.toString().orEmpty()
        if (word.isBlank()) return
        val ic = currentInputConnection ?: return
        val prefix = currentWordPrefix()
        if (prefix.isNotEmpty()) ic.deleteSurroundingText(prefix.length, 0)
        val out = if (capitalizeNext && settings.autoCapitalizeEnabled) {
            capitalizeNext = false
            word.replaceFirstChar { it.uppercaseChar() }
        } else word
        commitText("$out ")
        recentWords.add(out.lowercase())
        if (recentWords.size > 50) recentWords.removeAt(0)
        updateSuggestions()
    }

    // ---------- Шаг 4: диктация ----------

    private fun startDictation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            toast("Диктация: разреши микрофон в настройках приложения (Настройки → Приложения → RP Keyboard → Разрешения)")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Диктация недоступна на этом устройстве")
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { toast("🎤 Слушаю…") }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) { toast("Диктация: ошибка $error") }
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    if (text.isNotBlank()) commitText("$text ")
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (langRu) "ru-RU" else "en-US")
            }
            startListening(intent)
        }
    }

    // ---------- ИИ (без изменений) ----------

    /** Затравка = текст слева от курсора (до 500 символов). Если поле пустое — просим написать затравку. */
    private fun currentSeed(): String {
        val ic: InputConnection = currentInputConnection ?: return ""
        val before = ic.getTextBeforeCursor(500, 0)?.toString().orEmpty()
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
