package com.rupnath.nevia

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

// हर theme के सारे रंग यहीं बदलें
class NeviaPalette(
    val id: Int,
    val name: String,
    val dark: Boolean,
    val primary: Color,
    val accent: Color,
    val soft: Color,
    val background: Color,
    val text: Color,
    val deep: Color,
    val highlight: Color,
    val border: Color,
    val softText: Color,
    val shadow: Color,
    val cardTop: Color,
    val cardBottom: Color
)

private fun palette(id: Int, name: String, dark: Boolean, vararg c: Long) = NeviaPalette(
    id, name, dark,
    Color(c[0]), Color(c[1]), Color(c[2]), Color(c[3]), Color(c[4]), Color(c[5]),
    Color(c[6]), Color(c[7]), Color(c[8]), Color(c[9]), Color(c[10]), Color(c[11])
)

object NeviaTheme {
    private const val PREFS = "nevia_theme"
    private const val KEY = "theme_id"

    // पहली बार install पर यही theme (0 = Lavender)
    private const val DEFAULT_ID = 0

    // क्रम: primary, accent, soft, background, text, deep,
    // highlight, border, softText, shadow, cardTop, cardBottom
    val all = listOf(
        palette(0, "Lavender", false,
            0xFF5A1FE0, 0xFFD63BF0, 0xFFE4E0FF, 0xFFF4F2FF, 0xFF180E66, 0xFF3D14B8,
            0xFF42D9FF, 0xFF4B2BBE, 0xFF453C96, 0xFFD9DDF7, 0xFFFFFFFF, 0xFFECEAFF),
        palette(1, "नीला", false,
            0xFF0B63E5, 0xFF12B5F0, 0xFFDCEBFF, 0xFFF1F7FF, 0xFF06245C, 0xFF0846A8,
            0xFF35E0FF, 0xFF1D5FC4, 0xFF33558C, 0xFFD3E2F7, 0xFFFFFFFF, 0xFFE6F1FF),
        palette(2, "गुलाबी", false,
            0xFFD6127A, 0xFFFF4FB0, 0xFFFFDDEE, 0xFFFFF1F8, 0xFF5C0A38, 0xFFA30B5E,
            0xFFFF8AD0, 0xFFC22A7C, 0xFF8C3A66, 0xFFF7D3E6, 0xFFFFFFFF, 0xFFFFE8F4),
        palette(3, "Mint", false,
            0xFF0A8F63, 0xFF17C99A, 0xFFD8F7EA, 0xFFF0FCF7, 0xFF073B2C, 0xFF06684A,
            0xFF3CF0C0, 0xFF157F60, 0xFF2F6E5A, 0xFFD0EDE2, 0xFFFFFFFF, 0xFFE4F8F0),
        palette(4, "सुनहरा", false,
            0xFFB86E00, 0xFFF2A516, 0xFFFFEBC2, 0xFFFFF8E8, 0xFF4A2C00, 0xFF8A5200,
            0xFFFFC933, 0xFFB07A14, 0xFF7A5A26, 0xFFF3E3BE, 0xFFFFFFFF, 0xFFFFF1D6),
        palette(5, "बैंगनी रात", true,
            0xFF9B5CFF, 0xFFE44BFF, 0xFF2A1760, 0xFF0D0630, 0xFFF2ECFF, 0xFF6A2BE0,
            0xFF4FE3FF, 0xFF8B5CF6, 0xFFC3B5F5, 0xFF05021A, 0xFF241258, 0xFF150A3C),
        palette(6, "Teal", true,
            0xFF14C8BE, 0xFF5CF2E0, 0xFF0C4046, 0xFF031D22, 0xFFE6FFFC, 0xFF07877F,
            0xFF6BFFF0, 0xFF1FB5AC, 0xFFA9DCD8, 0xFF010D10, 0xFF0C3A40, 0xFF06262B),
        palette(7, "नारंगी", true,
            0xFFFF8A1F, 0xFFFFB347, 0xFF4A2408, 0xFF1C0D03, 0xFFFFF1E3, 0xFFC95F00,
            0xFFFFD166, 0xFFE07A20, 0xFFE8C3A2, 0xFF0D0501, 0xFF432109, 0xFF2A1405),
        palette(8, "लाल", true,
            0xFFFF2D55, 0xFFFF6B8A, 0xFF4D0A1A, 0xFF1F030A, 0xFFFFECEF, 0xFFB80F30,
            0xFFFF9AAE, 0xFFE0314F, 0xFFEDB4C0, 0xFF0F0104, 0xFF470918, 0xFF2B050F),
        palette(9, "नीली रात", true,
            0xFF3D7BFF, 0xFF7C5CFF, 0xFF0F2260, 0xFF030A24, 0xFFEAF1FF, 0xFF1E4FD0,
            0xFF38D5FF, 0xFF3F6FE0, 0xFFB2C4F0, 0xFF010512, 0xFF102356, 0xFF081538)
    )

    var current by mutableStateOf(all[DEFAULT_ID])
        private set

    fun load(context: Context) {
        val id = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY, DEFAULT_ID)
        current = all.getOrElse(id) { all[DEFAULT_ID] }
    }

    fun select(context: Context, id: Int) {
        current = all.getOrElse(id) { all[DEFAULT_ID] }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY, current.id).apply()
    }
}
