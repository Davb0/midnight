/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.space_grotesk_bold
import com.metrolist.shared.generated.resources.space_grotesk_semibold
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.resolveAppLanguageTag
import com.metrolist.shared.state.GlobalYouTube
import org.jetbrains.compose.resources.Font

@Composable
fun currentAppLocaleList(): LocaleList = resolveAppLocaleList(Settings.shared.appLanguage, systemLocaleList())

@Composable
internal expect fun systemLocaleList(): LocaleList

internal fun resolveAppLocaleList(
    configuredLanguage: String,
    systemLocales: LocaleList,
): LocaleList {
    if (configuredLanguage.isBlank() || configuredLanguage.equals(GlobalYouTube.SYSTEM, ignoreCase = true)) {
        return systemLocales
    }
    val primaryTag = resolveAppLanguageTag(configuredLanguage, systemLocales.map { it.toLanguageTag() })
    if (primaryTag.isBlank()) return systemLocales
    val primary = Locale(primaryTag)
    val fallbacks = systemLocales.localeList.filterNot { it.toLanguageTag().equals(primaryTag, ignoreCase = true) }
    return LocaleList(listOf(primary) + fallbacks)
}

@Composable
expect fun localeAwareSystemFontFamily(languageTag: String): FontFamily

/** Languages whose scripts Space Grotesk does not cover; their headings keep the system font. */
private val NonLatinLanguages =
    setOf("ar", "be", "bg", "bn", "ckb", "el", "fa", "he", "hi", "iw", "ja", "ko", "ml", "ne", "pa", "ru", "si", "sr", "ta", "te", "th", "uk", "ur", "zh")

/** Midnight headings use Space Grotesk, matching the design mockups. */
@Composable
private fun midnightDisplayFont(
    languageTag: String,
    fallback: FontFamily,
): FontFamily {
    if (languageTag.substringBefore('-').lowercase() in NonLatinLanguages) return fallback
    return FontFamily(
        Font(Res.font.space_grotesk_semibold, FontWeight.SemiBold),
        Font(Res.font.space_grotesk_bold, FontWeight.Bold),
    )
}

@Composable
fun MetrolistTypography(localeList: LocaleList = currentAppLocaleList()): Typography {
    val font = localeAwareSystemFontFamily(localeList[0].toLanguageTag())
    val display = midnightDisplayFont(localeList[0].toLanguageTag(), font)

    return Typography(
        fontFamily = font,
        displayLarge =
            TextStyle(
                fontFamily = display,
                fontWeight = FontWeight.Bold,
                localeList = localeList,
                fontSize = 57.sp,
                lineHeight = 64.sp,
                letterSpacing = (-0.25).sp,
            ),
        displayMedium =
            TextStyle(
                fontFamily = display,
                fontWeight = FontWeight.Bold,
                fontSize = 45.sp,
                localeList = localeList,
                lineHeight = 52.sp,
                letterSpacing = 0.sp,
            ),
        displaySmall =
            TextStyle(
                fontFamily = display,
                fontWeight = FontWeight.Bold,
                fontSize = 36.sp,
                localeList = localeList,
                lineHeight = 44.sp,
                letterSpacing = 0.sp,
            ),
        headlineLarge =
            TextStyle(
                fontFamily = display,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                localeList = localeList,
                lineHeight = 40.sp,
                letterSpacing = 0.sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = display,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                localeList = localeList,
                lineHeight = 36.sp,
                letterSpacing = 0.sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = display,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                localeList = localeList,
                lineHeight = 32.sp,
                letterSpacing = 0.sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = display,
                fontWeight = FontWeight.SemiBold,
                localeList = localeList,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                letterSpacing = 0.sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = font,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                localeList = localeList,
                lineHeight = 24.sp,
                letterSpacing = 0.15.sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = font,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                localeList = localeList,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = font,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                localeList = localeList,
                lineHeight = 24.sp,
                letterSpacing = 0.5.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = font,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                localeList = localeList,
                lineHeight = 20.sp,
                letterSpacing = 0.25.sp,
            ),
        bodySmall =
            TextStyle(
                fontFamily = font,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                localeList = localeList,
                lineHeight = 16.sp,
                letterSpacing = 0.4.sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = font,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                localeList = localeList,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = font,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                localeList = localeList,
                lineHeight = 16.sp,
                letterSpacing = 0.5.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = font,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                localeList = localeList,
                lineHeight = 16.sp,
                letterSpacing = 0.5.sp,
            ),
    ).withMidnightEmphasis()
}


/**
 * Emphasized styles (used by top bar titles and section headers) derived from the base styles,
 * so they share the Midnight heading font instead of falling back to Material's defaults.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun Typography.withMidnightEmphasis(): Typography =
    Typography(
        displayLarge = displayLarge,
        displayMedium = displayMedium,
        displaySmall = displaySmall,
        headlineLarge = headlineLarge,
        headlineMedium = headlineMedium,
        headlineSmall = headlineSmall,
        titleLarge = titleLarge,
        titleMedium = titleMedium,
        titleSmall = titleSmall,
        bodyLarge = bodyLarge,
        bodyMedium = bodyMedium,
        bodySmall = bodySmall,
        labelLarge = labelLarge,
        labelMedium = labelMedium,
        labelSmall = labelSmall,
        displayLargeEmphasized = displayLarge.copy(fontWeight = FontWeight.Bold),
        displayMediumEmphasized = displayMedium.copy(fontWeight = FontWeight.Bold),
        displaySmallEmphasized = displaySmall.copy(fontWeight = FontWeight.Bold),
        headlineLargeEmphasized = headlineLarge.copy(fontWeight = FontWeight.Bold),
        headlineMediumEmphasized = headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmallEmphasized = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLargeEmphasized = titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMediumEmphasized = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmallEmphasized = titleSmall.copy(fontWeight = FontWeight.SemiBold),
        bodyLargeEmphasized = bodyLarge.copy(fontWeight = FontWeight.Medium),
        bodyMediumEmphasized = bodyMedium.copy(fontWeight = FontWeight.Medium),
        bodySmallEmphasized = bodySmall.copy(fontWeight = FontWeight.Medium),
        labelLargeEmphasized = labelLarge.copy(fontWeight = FontWeight.Medium),
        labelMediumEmphasized = labelMedium.copy(fontWeight = FontWeight.Medium),
        labelSmallEmphasized = labelSmall.copy(fontWeight = FontWeight.Medium),
    )
