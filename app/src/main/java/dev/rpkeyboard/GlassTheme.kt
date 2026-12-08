package dev.rpkeyboard

import android.graphics.Color
import android.graphics.drawable.GradientDrawable

/**
 * Шаг 1 — Liquid Glass (iOS 26).
 * Полупрозрачный фон, который «просвечивает» приложение под клавиатурой,
 * клавиши с сильным скруглением 10dp, блик сверху, мягкая тень.
 * Референс: iOS 26 Liquid Glass — элементы почти полностью полупрозрачные,
 * отражают и преломляют окружение, углы круглее, чем в iOS 18.
 * Режимы из iOS 26.1: Default / Tinted (с синеватым оттенком) / Clear (максимально прозрачный).
 */
object GlassTheme {

    enum class Mode { DEFAULT, TINTED, CLEAR }

    /** Фон всей клавиатуры: градиент сверху вниз, скругление верхних углов 24dp. */
    fun backgroundDrawable(dark: Boolean, mode: Mode): GradientDrawable {
        val (top, bottom) = when {
            dark && mode == Mode.TINTED -> 0xE61E2A4A.toInt() to 0xE6141420.toInt()
            dark && mode == Mode.CLEAR -> 0x991C1C1E.toInt() to 0x99141416.toInt()
            dark -> 0xE61C1C1E.toInt() to 0xE6141416.toInt()
            mode == Mode.TINTED -> 0xE6C7D6F0.toInt() to 0xE6B9C9E8.toInt()
            mode == Mode.CLEAR -> 0x99D1D3D8.toInt() to 0x99C2C4CA.toInt()
            else -> 0xF2D1D3D8.toInt() to 0xF2C6C8CE.toInt()
        }
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom)).apply {
            cornerRadii = floatArrayOf(24f, 24f, 24f, 24f, 0f, 0f, 0f, 0f)
        }
    }

    /** Клавиша: вертикальный градиент (блик сверху), скругление 10dp, тонкая светлая кромка. */
    fun keyDrawable(isFunction: Boolean, dark: Boolean, mode: Mode, pressed: Boolean = false): GradientDrawable {
        val alphaBoost = if (pressed) 0x28 else 0x00
        val colors = when {
            dark && isFunction -> intArrayOf(addAlpha(0xFF636366.toInt(), alphaBoost), addAlpha(0xFF4A4A4E.toInt(), alphaBoost))
            dark -> intArrayOf(addAlpha(0xFF8E8E93.toInt(), alphaBoost), addAlpha(0xFF636366.toInt(), alphaBoost))
            isFunction -> intArrayOf(addAlpha(0xFFB9BBC0.toInt(), alphaBoost), addAlpha(0xFF9A9CA1.toInt(), alphaBoost))
            mode == Mode.TINTED -> intArrayOf(addAlpha(0xFFFFFFFF.toInt(), alphaBoost), addAlpha(0xFFE8F0FF.toInt(), alphaBoost))
            else -> intArrayOf(addAlpha(0xFFFFFFFF.toInt(), alphaBoost), addAlpha(0xFFF0F0F2.toInt(), alphaBoost))
        }
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors).apply {
            cornerRadius = 10f
            // Светлая кромка сверху — «стеклянный» блик.
            setStroke(1, Color.argb(60, 255, 255, 255))
        }
    }

    fun keyTextColor(dark: Boolean): Int = if (dark) Color.WHITE else Color.BLACK

    private fun addAlpha(color: Int, boost: Int): Int {
        val a = (Color.alpha(color) + boost).coerceIn(0, 255)
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
