package com.scrollstop.app.util

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * App language (English default, or Urdu). The Activity uses AppCompat per-app locales;
 * the background service and notifications use [localizedContext] because they have no
 * Activity to apply the locale for them on older Android versions.
 */
object LocaleHelper {
    const val URDU = "ur"
    const val ENGLISH = "en"

    @Volatile
    var cachedLanguage: String = ENGLISH

    fun currentAppLanguage(): String {
        val tag = AppCompatDelegate.getApplicationLocales()[0]?.language
        return if (tag == ENGLISH) ENGLISH else if (tag == URDU) URDU else cachedLanguage
    }

    /** Ensures English is used the very first time (before the user picks a language). */
    fun ensureDefault() {
        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(cachedLanguage))
        }
    }

    fun apply(language: String) {
        cachedLanguage = language
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language))
    }

    fun localizedContext(base: Context, language: String = cachedLanguage): Context {
        val config = Configuration(base.resources.configuration)
        val locale = Locale.forLanguageTag(language)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
