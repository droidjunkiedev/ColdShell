package com.droidjunkie.multitool.core

import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

data class SupportedAppLanguage(
    val tag: String,
    val nativeLabel: String,
    val englishLabel: String,
    val isRtl: Boolean = false
)

object LocaleHelper {
    val supportedLanguages: List<SupportedAppLanguage> = listOf(
        SupportedAppLanguage("en", "English", "English"),
        SupportedAppLanguage("es", "Español", "Spanish"),
        SupportedAppLanguage("pt", "Português", "Portuguese"),
        SupportedAppLanguage("fr", "Français", "French"),
        SupportedAppLanguage("de", "Deutsch", "German"),
        SupportedAppLanguage("ru", "Русский", "Russian"),
        SupportedAppLanguage("uk", "Українська", "Ukrainian"),
        SupportedAppLanguage("zh-CN", "简体中文", "Simplified Chinese"),
        SupportedAppLanguage("ja", "日本語", "Japanese"),
        SupportedAppLanguage("ar", "العربية", "Arabic", isRtl = true)
    )

    fun detectSystemLanguage(): SupportedAppLanguage {
        val sysLocale: Locale = runCatching {
            LocaleList.getDefault().get(0)
        }.getOrNull() ?: Locale.getDefault()

        val lang = sysLocale.language.lowercase(Locale.US)
        return when (lang) {
            "zh" -> supportedLanguages.first { it.tag == "zh-CN" }
            else -> supportedLanguages.firstOrNull { it.tag.equals(lang, ignoreCase = true) }
                ?: supportedLanguages.first()
        }
    }

    fun resolveLanguage(tag: String): SupportedAppLanguage {
        if (tag.isBlank()) return detectSystemLanguage()
        return supportedLanguages.firstOrNull { it.tag.equals(tag, ignoreCase = true) }
            ?: detectSystemLanguage()
    }

    fun applyLanguageTag(tag: String) {
        val resolved = resolveLanguage(tag)
        runCatching {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(resolved.tag))
        }.onFailure {
            CrashLogger.logError("LocaleHelper", "Failed to apply locale ${resolved.tag}", it)
        }
    }
}
