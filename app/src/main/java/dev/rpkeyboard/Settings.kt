package dev.rpkeyboard

import android.content.Context
import android.content.SharedPreferences

/** Все настройки хранятся только локально, в SharedPreferences. Ключи API никуда не отправляются, кроме запросов к выбранному провайдеру ИИ. */
class Settings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    enum class Provider { GEMINI, CLAUDE }
    enum class TypingSpeed(val baseMs: Long) { SLOW(110), NORMAL(75), FAST(45) }
    enum class WritingStyle(val labelRu: String, val promptRu: String) {
        DARK("Мрачный", "мрачный, тяжёлый, тревожный тон, мрачные детали, без шуток"),
        ROMANTIC("Романтичный", "романтичный, тёплый, чувственный тон, внимание к взглядам и прикосновениям"),
        BOLD("Дерзкий", "дерзкий, резкий, уверенный тон, короткие реплики с характером"),
        CALM("Спокойный", "спокойный, размеренный, мягкий тон, без спешки"),
        BOOKISH("Книжный", "книжный, литературный стиль, богатые описания, как в хорошем романе"),
        SIMPLE("Простой", "простой, живой, разговорный стиль, без пафоса")
    }
    /** Шаг 1 — режимы Liquid Glass из iOS 26.1: Default / Tinted / Clear. */
    enum class GlassMode { DEFAULT, TINTED, CLEAR }
    /** Шаг 4 — режим одной руки, как у iOS. */
    enum class OneHanded { OFF, LEFT, RIGHT }

    var geminiKey: String
        get() = prefs.getString(KEY_GEMINI, "") ?: ""
        set(v) = prefs.edit().putString(KEY_GEMINI, v.trim()).apply()

    var claudeKey: String
        get() = prefs.getString(KEY_CLAUDE, "") ?: ""
        set(v) = prefs.edit().putString(KEY_CLAUDE, v.trim()).apply()

    var provider: Provider
        get() = runCatching { Provider.valueOf(prefs.getString(KEY_PROVIDER, "GEMINI") ?: "GEMINI") }
            .getOrDefault(Provider.GEMINI)
        set(v) = prefs.edit().putString(KEY_PROVIDER, v.name).apply()

    /** По умолчанию gemini-3.8-flash, запасная — gemini-3.5-flash-lite. */
    var geminiModel: String
        get() = prefs.getString(KEY_MODEL, MODEL_FLASH) ?: MODEL_FLASH
        set(v) = prefs.edit().putString(KEY_MODEL, v.trim()).apply()

    var style: WritingStyle
        get() = runCatching { WritingStyle.valueOf(prefs.getString(KEY_STYLE, "CALM") ?: "CALM") }
            .getOrDefault(WritingStyle.CALM)
        set(v) = prefs.edit().putString(KEY_STYLE, v.name).apply()

    /** Свой стиль — свободный текст, например «пиши, как в Сталкере». Имеет приоритет над готовым стилем, если заполнен. */
    var customStyle: String
        get() = prefs.getString(KEY_CUSTOM_STYLE, "") ?: ""
        set(v) = prefs.edit().putString(KEY_CUSTOM_STYLE, v.trim()).apply()

    var typingSpeed: TypingSpeed
        get() = runCatching { TypingSpeed.valueOf(prefs.getString(KEY_SPEED, "NORMAL") ?: "NORMAL") }
            .getOrDefault(TypingSpeed.NORMAL)
        set(v) = prefs.edit().putString(KEY_SPEED, v.name).apply()

    var charName: String
        get() = prefs.getString(KEY_CHAR_NAME, "") ?: ""
        set(v) = prefs.edit().putString(KEY_CHAR_NAME, v.trim()).apply()

    var charTrait: String
        get() = prefs.getString(KEY_CHAR_TRAIT, "") ?: ""
        set(v) = prefs.edit().putString(KEY_CHAR_TRAIT, v.trim()).apply()

    var charWorld: String
        get() = prefs.getString(KEY_WORLD, "") ?: ""
        set(v) = prefs.edit().putString(KEY_WORLD, v.trim()).apply()

    // --- Шаг 1: Liquid Glass ---
    var glassMode: GlassMode
        get() = runCatching { GlassMode.valueOf(prefs.getString(KEY_GLASS, "DEFAULT") ?: "DEFAULT") }
            .getOrDefault(GlassMode.DEFAULT)
        set(v) = prefs.edit().putString(KEY_GLASS, v.name).apply()

    // --- Шаг 2: предиктивный ряд ---
    var predictiveEnabled: Boolean
        get() = prefs.getBoolean(KEY_PREDICTIVE, true)
        set(v) = prefs.edit().putBoolean(KEY_PREDICTIVE, v).apply()

    // --- Шаг 4: фишки iOS ---
    var autoCorrectEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTOCORRECT, true)
        set(v) = prefs.edit().putBoolean(KEY_AUTOCORRECT, v).apply()

    var autoCapitalizeEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTOCAP, true)
        set(v) = prefs.edit().putBoolean(KEY_AUTOCAP, v).apply()

    var doubleSpacePeriodEnabled: Boolean
        get() = prefs.getBoolean(KEY_DOUBLE_SPACE, true)
        set(v) = prefs.edit().putBoolean(KEY_DOUBLE_SPACE, v).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND, true)
        set(v) = prefs.edit().putBoolean(KEY_SOUND, v).apply()

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(KEY_VIBRATION, true)
        set(v) = prefs.edit().putBoolean(KEY_VIBRATION, v).apply()

    var oneHanded: OneHanded
        get() = runCatching { OneHanded.valueOf(prefs.getString(KEY_ONE_HANDED, "OFF") ?: "OFF") }
            .getOrDefault(OneHanded.OFF)
        set(v) = prefs.edit().putString(KEY_ONE_HANDED, v.name).apply()

    /** Text Replacement: «сокр=фраза; сокр2=фраза2». */
    var textReplacements: String
        get() = prefs.getString(KEY_REPLACEMENTS, "") ?: ""
        set(v) = prefs.edit().putString(KEY_REPLACEMENTS, v.trim()).apply()

    companion object {
        const val PREFS = "rp_keyboard_prefs"
        const val KEY_GEMINI = "gemini_key"
        const val KEY_CLAUDE = "claude_key"
        const val KEY_PROVIDER = "provider"
        const val KEY_MODEL = "gemini_model"
        const val KEY_STYLE = "style"
        const val KEY_CUSTOM_STYLE = "custom_style"
        const val KEY_SPEED = "typing_speed"
        const val KEY_CHAR_NAME = "char_name"
        const val KEY_CHAR_TRAIT = "char_trait"
        const val KEY_WORLD = "char_world"
        const val KEY_GLASS = "glass_mode"
        const val KEY_PREDICTIVE = "predictive_enabled"
        const val KEY_AUTOCORRECT = "autocorrect_enabled"
        const val KEY_AUTOCAP = "autocapitalize_enabled"
        const val KEY_DOUBLE_SPACE = "double_space_period"
        const val KEY_SOUND = "sound_enabled"
        const val KEY_VIBRATION = "vibration_enabled"
        const val KEY_ONE_HANDED = "one_handed"
        const val KEY_REPLACEMENTS = "text_replacements"
        const val MODEL_FLASH = "gemini-3.8-flash"
        const val MODEL_FLASH_LITE = "gemini-3.5-flash-lite"
        const val MODEL_CLAUDE_HAIKU = "claude-haiku-5-5"
        const val GEMINI_URL = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
        const val CLAUDE_URL = "https://api.anthropic.com/v1/messages"
    }
}
