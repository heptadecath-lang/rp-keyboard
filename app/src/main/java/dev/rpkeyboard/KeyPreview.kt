package dev.rpkeyboard

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import android.widget.TextView

/**
 * Шаг 1 — Character Preview, как у iOS.
 * При нажатии на клавишу над ней всплывает увеличенная буква
 * (большой «пузырь» с тенью), при отпускании — исчезает.
 */
class KeyPreview(private val context: Context) {

    private var popup: PopupWindow? = null

    fun show(anchor: View, letter: String, dark: Boolean) {
        hide()
        val label = TextView(context).apply {
            text = letter
            textSize = 30f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(if (dark) Color.WHITE else Color.BLACK)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 28)
            background = GlassTheme.keyDrawable(isFunction = false, dark = dark, mode = GlassTheme.Mode.DEFAULT)
            elevation = 8f
        }
        val width = anchor.width + 24
        val height = anchor.height + 56
        popup = PopupWindow(label, width, height, false).apply {
            isOutsideTouchable = true
        }
        val loc = IntArray(2)
        anchor.getLocationOnScreen(loc)
        val x = loc[0] - 12
        val y = loc[1] - height + 8
        popup?.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
    }

    fun hide() {
        popup?.dismiss()
        popup = null
    }
}
