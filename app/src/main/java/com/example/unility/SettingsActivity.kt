package com.example.unility

import android.os.Bundle
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.unility.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    // View Binding untuk mengakses komponen di activity_settings.xml
    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.mainSettings) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupThemeSetting()
        setupFontSizeSetting()
        setupBasemapSetting()

        // Menutup SettingsActivity untuk kembali ke layar sebelumnya
        binding.btnBackFromSettings.setOnClickListener {
            finish()
        }
    }

    // Mengatur switch Light Mode / Dark Mode dan menyimpannya ke AppPreferences
    private fun setupThemeSetting() {
        val isDark = AppPreferences.isDarkMode(this)
        binding.switchDarkMode.isChecked = isDark
        binding.tvThemeSubtitle.text = if (isDark) "Mode Gelap (Dark)" else "Mode Terang (Light)"

        binding.switchDarkMode.setOnCheckedChangeListener { _, checked ->
            AppPreferences.saveDarkMode(this, checked)
            binding.tvThemeSubtitle.text = if (checked) "Mode Gelap (Dark)" else "Mode Terang (Light)"
            AppPreferences.applyTheme(this)
        }
    }

    // Mengatur pilihan skala ukuran font (Kecil, Normal, Besar)
    private fun setupFontSizeSetting() {
        val currentScale = AppPreferences.getFontScale(this)
        when {
            currentScale < 0.95f -> binding.rbFontSmall.isChecked = true
            currentScale > 1.05f -> binding.rbFontLarge.isChecked = true
            else -> binding.rbFontNormal.isChecked = true
        }
        updateFontPreview(currentScale)

        binding.rgFontSize.setOnCheckedChangeListener { _, checkedId ->
            val newScale = when (checkedId) {
                R.id.rbFontSmall -> 0.9f
                R.id.rbFontLarge -> 1.15f
                else -> 1.0f
            }
            AppPreferences.saveFontScale(this, newScale)
            updateFontPreview(newScale)
        }
    }

    private fun updateFontPreview(scale: Float) {
        binding.tvFontPreview.textSize = 14f * scale
    }

    // Mengambil opsi basemap dari DummySarprasData.getBasemapOptions() dan menyimpannya
    private fun setupBasemapSetting() {
        val options = DummySarprasData.getBasemapOptions()
        val currentBasemap = AppPreferences.getBasemap(this)
        binding.tvSelectedBasemap.text = "Basemap aktif: ${currentBasemap.label}"

        when (currentBasemap.label) {
            "Bright" -> binding.rbBasemapBright.isChecked = true
            "Positron" -> binding.rbBasemapPositron.isChecked = true
            else -> binding.rbBasemapLiberty.isChecked = true
        }

        binding.rgBasemap.setOnCheckedChangeListener { _, checkedId ->
            val chosenLabel = when (checkedId) {
                R.id.rbBasemapBright -> "Bright"
                R.id.rbBasemapPositron -> "Positron"
                else -> "Liberty"
            }
            val selectedOption = options.firstOrNull { it.label == chosenLabel } ?: options.first()
            AppPreferences.saveBasemap(this, selectedOption)
            binding.tvSelectedBasemap.text = "Basemap aktif: ${selectedOption.label}"
            Toast.makeText(this, "Basemap diubah ke ${selectedOption.label}", Toast.LENGTH_SHORT).show()
        }
    }
}