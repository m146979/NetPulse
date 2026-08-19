package com.example.util

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

object LocaleHelper {

    const val LANG_SYSTEM = "SYSTEM"
    const val LANG_EN = "en"
    const val LANG_FA = "fa"

    fun setAppLanguage(context: Context, languageCode: String) {
        val appLocales = if (languageCode == LANG_SYSTEM) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageCode)
        }
        AppCompatDelegate.setApplicationLocales(appLocales)
    }

    fun getCurrentLanguage(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        return if (locales.isEmpty) {
            LANG_SYSTEM
        } else {
            locales.get(0)?.language ?: LANG_SYSTEM
        }
    }

    fun isRtl(context: Context): Boolean {
        val currentLocale = getActiveLocale(context)
        val charStr = currentLocale.displayName
        val direction = if (charStr.isNotEmpty()) java.lang.Character.getDirectionality(charStr[0]) else java.lang.Character.DIRECTIONALITY_LEFT_TO_RIGHT
        return direction == java.lang.Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
                direction == java.lang.Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC ||
                currentLocale.language == LANG_FA ||
                currentLocale.language == "ar"
    }

    fun getActiveLocale(context: Context): Locale {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) {
            val locale = appLocales.get(0)
            if (locale != null) return locale
        }
        return context.resources.configuration.locales.get(0) ?: Locale.getDefault()
    }

    fun getLocalizedContext(context: Context, languageCode: String = getCurrentLanguage()): Context {
        val targetLocale = when (languageCode) {
            LANG_EN -> Locale("en")
            LANG_FA -> Locale("fa")
            else -> context.resources.configuration.locales.get(0) ?: Locale.getDefault()
        }

        val config = context.resources.configuration
        config.setLocale(targetLocale)
        return context.createConfigurationContext(config)
    }
}
