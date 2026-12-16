package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Default Ocean Teal Palette — Calm Mist Canvas + Deep Ocean Teal + Warm Coral Amber
val EmeraldPrimary = Color(0xFF0B6E75) // Deep Ocean Teal
val OnEmeraldPrimary = Color(0xFFFFFFFF)
val EmeraldContainer = Color(0xFFD7F2F1) // Soft Seafoam Mint Container
val OnEmeraldContainer = Color(0xFF03373B)

val TerracottaSecondary = Color(0xFFD46522) // Warm Coral Amber
val OnTerracottaSecondary = Color(0xFFFFFFFF)
val TerracottaContainer = Color(0xFFFFECDF) // Warm Apricot Mist Container
val OnTerracottaContainer = Color(0xFF542204)

val OchreTertiary = Color(0xFF3A527A) // Slate Navy
val OnOchreTertiary = Color(0xFFFFFFFF)
val OchreContainer = Color(0xFFE5ECF7) // Soft Sky Slate Container
val OnOchreContainer = Color(0xFF1A2942)

val LedgerBackground = Color(0xFFF4F8F9) // Soft Mist-White Canvas
val LedgerSurface = Color(0xFFF4F8F9)
val LedgerSurfaceLow = Color(0xFFFFFFFF) // Crisp White Cards
val LedgerSurfaceContainer = Color(0xFFEBF2F4)
val LedgerSurfaceHigh = Color(0xFFE0EAED)
val LedgerOnSurface = Color(0xFF141E22)
val LedgerOnSurfaceVariant = Color(0xFF4B5B61)
val LedgerOutline = Color(0xFF718389)
val LedgerOutlineVariant = Color(0xFFCFDCE0)

val ErrorRed = Color(0xFFDC2626)
val OnErrorRed = Color(0xFFFFFFFF)
val ErrorContainer = Color(0xFFFEE2E2)
val OnErrorContainer = Color(0xFF7F1D1D)

// Dedicated semantic exam/status colors
val SemanticPassGreen = Color(0xFF15803D)
val SemanticPassGreenContainer = Color(0xFFDCFCE7)
val SemanticOnPassGreenContainer = Color(0xFF065F46)
val SemanticWarningAmber = Color(0xFFD97706)
val SemanticWarningAmberContainer = Color(0xFFFEF3C7)
val SemanticIronGold = Color(0xFFD47B15)

// Dark Theme Tokens — Deep Ocean Slate
val EmeraldDarkPrimary = Color(0xFF67D7DF)
val OnEmeraldDarkPrimary = Color(0xFF00373A)
val EmeraldDarkContainer = Color(0xFF004F54)
val OnEmeraldDarkContainer = Color(0xFFD7F2F1)

val TerracottaDarkSecondary = Color(0xFFFFB68B)
val OnTerracottaDarkSecondary = Color(0xFF542204)
val TerracottaDarkContainer = Color(0xFF7A360B)
val OnTerracottaDarkContainer = Color(0xFFFFECDF)

val OchreDarkTertiary = Color(0xFFB3C8EC)
val OnOchreDarkTertiary = Color(0xFF1A2942)
val OchreDarkContainer = Color(0xFF2B3F61)
val OnOchreDarkContainer = Color(0xFFE5ECF7)

val DarkBackground = Color(0xFF0F1619)
val DarkSurface = Color(0xFF0F1619)
val DarkSurfaceLow = Color(0xFF172024)
val DarkSurfaceContainer = Color(0xFF1F2A2F)
val DarkSurfaceHigh = Color(0xFF2A373D)
val DarkOnSurface = Color(0xFFEDF4F6)
val DarkOnSurfaceVariant = Color(0xFFBFCFD4)
val DarkOutline = Color(0xFF879A9F)
val DarkOutlineVariant = Color(0xFF38474D)

enum class AppThemePalette(
    val key: String,
    val labelEn: String,
    val labelBn: String,
    val subtitleEn: String,
    val subtitleBn: String,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewTertiary: Color,
    val previewBackground: Color
) {
    FACEBOOK_BLUE(
        key = "facebook_blue",
        labelEn = "Facebook Blue",
        labelBn = "ফেসবুক ব্লু",
        subtitleEn = "Crisp Facebook blue on clean white & soft gray",
        subtitleBn = "পরিষ্কার সাদা কার্ড ও আরামদায়ক ফেসবুক নীল",
        previewPrimary = Color(0xFF1877F2),
        previewSecondary = Color(0xFF36A420),
        previewTertiary = Color(0xFF3B5998),
        previewBackground = Color(0xFFF0F2F5)
    ),
    OCEAN_TEAL(
        key = "ocean_teal",
        labelEn = "Ocean Teal",
        labelBn = "সমুদ্র নীল-সবুজ",
        subtitleEn = "Calm seafoam & warm coral accents",
        subtitleBn = "চোখে আরামদায়ক টিল ও কোরাল",
        previewPrimary = Color(0xFF0B6E75),
        previewSecondary = Color(0xFFD46522),
        previewTertiary = Color(0xFF3A527A),
        previewBackground = Color(0xFFF4F8F9)
    ),
    ROYAL_INDIGO(
        key = "royal_indigo",
        labelEn = "Royal Indigo",
        labelBn = "রয়েল ইন্ডিগো ও গোল্ড",
        subtitleEn = "Crisp indigo with warm marigold contrast",
        subtitleBn = "প্রাণবন্ত ইন্ডিগো ও উষ্ণ সোনালি",
        previewPrimary = Color(0xFF3949AB),
        previewSecondary = Color(0xFFC76E00),
        previewTertiary = Color(0xFF00796B),
        previewBackground = Color(0xFFF7F8FC)
    ),
    FOREST_EMERALD(
        key = "forest_emerald",
        labelEn = "Fresh Emerald",
        labelBn = "সবুজ ও কপার",
        subtitleEn = "Botanical green on warm paper cream",
        subtitleBn = "সতেজ সবুজ ও কপার আভা",
        previewPrimary = Color(0xFF166D4B),
        previewSecondary = Color(0xFFB85626),
        previewTertiary = Color(0xFF335C75),
        previewBackground = Color(0xFFF6FAF7)
    );

    companion object {
        fun fromKey(raw: String?): AppThemePalette =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: FACEBOOK_BLUE
    }
}
