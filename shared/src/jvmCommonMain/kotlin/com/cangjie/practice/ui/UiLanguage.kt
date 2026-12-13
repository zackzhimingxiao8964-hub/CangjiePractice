package com.cangjie.practice.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.intl.LocaleList
import java.util.Locale

enum class UiLanguage(val tag: String, val displayName: String) {
    HONG_KONG("zh-Hant-HK", "香港廣東話"),
    TAIWAN("zh-Hant-TW", "台灣繁體中文");

    val locale: Locale = Locale.forLanguageTag(tag)
    internal val textLocales = LocaleList(tag)

    fun text(hk: String, tw: String): String = when (this) {
        HONG_KONG -> hk
        TAIWAN -> tw
    }

    companion object {
        fun fromLocale(locale: Locale): UiLanguage = when {
            locale.language == "yue" -> HONG_KONG
            locale.language != "zh" -> HONG_KONG
            locale.country == "HK" || locale.country == "MO" -> HONG_KONG
            locale.country == "TW" || locale.script == "Hant" -> TAIWAN
            else -> HONG_KONG
        }

        fun resolve(savedTag: String, systemLanguage: UiLanguage): UiLanguage =
            entries.firstOrNull { it.tag == savedTag } ?: systemLanguage
    }
}

val LocalUiLanguage = compositionLocalOf { UiLanguage.HONG_KONG }
val LocalSystemUiLanguage = compositionLocalOf { UiLanguage.HONG_KONG }

@Composable
fun tr(hk: String, tw: String): String = LocalUiLanguage.current.text(hk, tw)
