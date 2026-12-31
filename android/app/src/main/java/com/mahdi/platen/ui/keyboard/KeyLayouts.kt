package com.mahdi.platen.ui.keyboard

data class KeyLanguage(val id: String, val label: String, val short: String, val rtl: Boolean)

object KeyLayouts {
    val languages = listOf(
        KeyLanguage("en", "English", "EN", false),
        KeyLanguage("fa", "فارسی", "فا", true),
        KeyLanguage("ar", "العربية", "عر", true),
    )

    fun language(id: String) = languages.firstOrNull { it.id == id } ?: languages.first()

    fun next(id: String): String {
        val i = languages.indexOfFirst { it.id == id }.coerceAtLeast(0)
        return languages[(i + 1) % languages.size].id
    }

    private val en = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("z", "x", "c", "v", "b", "n", "m"),
    )
    private val enShift = en.map { row -> row.map { it.uppercase() } }
    private val fa = listOf(
        listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "چ"),
        listOf("ش", "س", "ی", "ب", "ل", "ا", "ت", "ن", "م", "ک", "گ"),
        listOf("ظ", "ط", "ز", "ر", "ذ", "د", "پ", "و"),
    )
    private val faShift = listOf(
        listOf("ً", "ٌ", "ٍ", "،", "؛", ",", "]", "[", "\\", "}", "{", "/"),
        listOf("َ", "ُ", "ِ", "ّ", "ۀ", "آ", "ـ", "«", "»", ":", "\""),
        listOf("ة", "ي", "ژ", "ؤ", "إ", "أ", "ء", "<"),
    )
    private val ar = listOf(
        listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج"),
        listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"),
        listOf("ذ", "ء", "ؤ", "ر", "ى", "ة", "و", "ز", "ظ"),
    )
    private val arShift = listOf(
        listOf("َ", "ً", "ُ", "ٌ", "إ", "÷", "×", "؛", "<", ">", "|"),
        listOf("ِ", "ٍ", "]", "[", "أ", "ـ", "،", "/", ":", "\""),
        listOf("ْ", "ّ", "آ", "’", ",", ".", "؟"),
    )
    val symbols = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("-", "/", ":", ";", "(", ")", "$", "&", "@", "\""),
        listOf(".", ",", "?", "!", "'", "٪"),
    )

    fun rows(lang: String, shift: Boolean, symbols: Boolean): List<List<String>> {
        if (symbols) return this.symbols
        return when (lang) {
            "fa" -> if (shift) faShift else fa
            "ar" -> if (shift) arShift else ar
            else -> if (shift) enShift else en
        }
    }

    fun zwnj(lang: String) = lang == "fa" || lang == "ar"
}
