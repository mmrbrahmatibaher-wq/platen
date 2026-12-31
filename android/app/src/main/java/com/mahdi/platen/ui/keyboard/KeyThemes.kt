package com.mahdi.platen.ui.keyboard

import androidx.compose.ui.graphics.Color

data class KeyTheme(
    val id: String,
    val label: String,
    val base: Color,
    val rim: Color,
    val face: Color,
    val ink: Color,
    val space: Color,
    val back: Color,
    val backInk: Color,
    val bar: Color,
)

object KeyThemes {
    val all = listOf(
        KeyTheme("classic", "Classic silver", Color(0xFFD5D7DB), Color(0xFF2C3136), Color(0xFFF4F1EA), Color(0xFF1A1A1A), Color(0xFFF7F4EE), Color(0xFFC62828), Color.White, Color(0xFF8D939B)),
        KeyTheme("gold", "Black & gold", Color(0xFF1B1B1D), Color(0xFFC6A15B), Color(0xFF141416), Color(0xFFF3E6C4), Color(0xFF1C1C1F), Color(0xFF8E1B1B), Color(0xFFF6E7C1), Color(0xFFA68545)),
        KeyTheme("mint", "Mint cream", Color(0xFFD7E4D4), Color(0xFF3E5344), Color(0xFFF7F1E4), Color(0xFF243028), Color(0xFFFFFAF0), Color(0xFFC44536), Color.White, Color(0xFF7F9784)),
        KeyTheme("dark", "Dark", Color(0xFF2A2D31), Color(0xFF0E1012), Color(0xFF3A3F46), Color(0xFFF2F2F2), Color(0xFF444A52), Color(0xFFD64545), Color.White, Color(0xFF6D747C)),
        KeyTheme("wood", "Wood", Color(0xFF8A5A32), Color(0xFF3A2414), Color(0xFFF3E6D0), Color(0xFF2A1A10), Color(0xFFF7EDD9), Color(0xFFA33B2B), Color.White, Color(0xFFC4A574)),
        KeyTheme("cream", "Cream", Color(0xFFE7D7BE), Color(0xFF6E5A45), Color(0xFFFFF6E8), Color(0xFF3A2A1C), Color(0xFFFFFBF3), Color(0xFFB4332A), Color.White, Color(0xFFC4B49A)),
        KeyTheme("darkmatter", "Darkmatter Edition", Color(0xFF101114), Color(0xFF8E9BB0), Color(0xFF1A1D24), Color(0xFFE8EEF8), Color(0xFF22262E), Color(0xFFE24B4B), Color.White, Color(0xFF9AA8BE)),
    )

    fun of(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}
