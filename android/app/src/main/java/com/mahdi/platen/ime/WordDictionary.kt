package com.mahdi.platen.ime

import android.content.Context

/** Small on-device word lists plus words the user has typed. Nothing leaves the phone. */
class WordDictionary(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("platen_words", Context.MODE_PRIVATE)

    fun suggest(prefix: String, lang: String): List<String> {
        if (prefix.isBlank()) return emptyList()
        val needle = prefix.lowercase()
        val learned = prefs.getStringSet("learned_$lang", emptySet()).orEmpty()
        val base = when (lang) {
            "fa" -> FA
            "ar" -> AR
            else -> EN
        }
        return (learned + base).asSequence()
            .filter { it.lowercase().startsWith(needle) && !it.equals(prefix, ignoreCase = true) }
            .distinct()
            .sortedBy { it.length }
            .take(3)
            .toList()
    }

    fun learn(word: String, lang: String) {
        val clean = word.trim()
        if (clean.length < 2) return
        val key = "learned_$lang"
        val next = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet()
        next += clean
        prefs.edit().putStringSet(key, next).apply()
    }

    companion object {
        private val EN = listOf(
            "the", "and", "you", "that", "this", "with", "have", "from", "they", "what", "about", "would", "there", "their", "which",
            "hello", "thanks", "please", "today", "tomorrow", "morning", "letter", "typewriter", "keyboard", "platen",
        )
        private val FA = listOf(
            "سلام", "ممنون", "امروز", "فردا", "صبح", "خانه", "دوست", "کتاب", "نامه", "فارسی", "پلاتن", "ماشین", "تحریر", "لطفا", "خوبی",
        )
        private val AR = listOf(
            "مرحبا", "شكرا", "اليوم", "غدا", "صباح", "كتاب", "رسالة", "لوحة", "من فضلك",
        )
    }
}
