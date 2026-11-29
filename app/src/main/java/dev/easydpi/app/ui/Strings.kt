package dev.easydpi.app.ui

/** Minimal RU/EN picker: t.s("English", "Русский"). */
class Tr(private val ru: Boolean) {
    fun s(en: String, ru: String) = if (this.ru) ru else en
}
