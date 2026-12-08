package dev.rpkeyboard

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** Экран настроек: ключи API, провайдер, модель, стиль, персонаж, скорость печати. */
class SettingsActivity : AppCompatActivity() {

    private lateinit var settings: Settings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        settings = Settings(this)

        val geminiKey = findViewById<EditText>(R.id.geminiKey)
        val claudeKey = findViewById<EditText>(R.id.claudeKey)
        val model = findViewById<EditText>(R.id.geminiModel)
        val customStyle = findViewById<EditText>(R.id.customStyle)
        val charName = findViewById<EditText>(R.id.charName)
        val charTrait = findViewById<EditText>(R.id.charTrait)
        val charWorld = findViewById<EditText>(R.id.charWorld)

        val provider = findViewById<Spinner>(R.id.providerSpinner)
        provider.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Gemini (бесплатно)", "Claude Haiku (платно)"))
        provider.setSelection(if (settings.provider == Settings.Provider.GEMINI) 0 else 1)

        val style = findViewById<Spinner>(R.id.styleSpinner)
        style.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            Settings.WritingStyle.values().map { it.labelRu })
        style.setSelection(settings.style.ordinal)

        val speed = findViewById<Spinner>(R.id.speedSpinner)
        speed.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            listOf("Медленно", "Нормально", "Быстро"))
        speed.setSelection(settings.typingSpeed.ordinal)

        geminiKey.setText(settings.geminiKey)
        claudeKey.setText(settings.claudeKey)
        model.setText(settings.geminiModel)
        customStyle.setText(settings.customStyle)
        charName.setText(settings.charName)
        charTrait.setText(settings.charTrait)
        charWorld.setText(settings.charWorld)
        findViewById<TextView>(R.id.howTo).text = getString(R.string.how_to_enable)

        findViewById<Button>(R.id.saveButton).setOnClickListener {
            settings.geminiKey = geminiKey.text.toString()
            settings.claudeKey = claudeKey.text.toString()
            settings.geminiModel = model.text.toString().ifBlank { Settings.MODEL_FLASH }
            settings.provider = if (provider.selectedItemPosition == 0) Settings.Provider.GEMINI else Settings.Provider.CLAUDE
            settings.style = Settings.WritingStyle.values()[style.selectedItemPosition]
            settings.customStyle = customStyle.text.toString()
            settings.typingSpeed = Settings.TypingSpeed.values()[speed.selectedItemPosition]
            settings.charName = charName.text.toString()
            settings.charTrait = charTrait.text.toString()
            settings.charWorld = charWorld.text.toString()
            Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show()
        }
    }
}
