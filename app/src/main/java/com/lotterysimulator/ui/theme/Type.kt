package com.lotterysimulator.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.lotterysimulator.R

// Static SIL OFL files in res/font.
// Space Grotesk: Florian Karsten and contributors. Inter: The Inter Project Authors.
// License copies ship in assets/licenses.

val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk_regular, FontWeight.Normal),
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

private fun grotesk(
    size: TextUnit,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified,
) = TextStyle(
    fontFamily = SpaceGrotesk,
    fontWeight = FontWeight.Bold,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
)

private fun inter(
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = TextUnit.Unspecified,
    letterSpacing: TextUnit = TextUnit.Unspecified,
) = TextStyle(
    fontFamily = Inter,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = letterSpacing,
)

/** Screen and header titles. Space Grotesk 20sp bold, slight negative tracking. */
val ScreenTitle = grotesk(20.sp, letterSpacing = (-0.01).em)

/** Home hero. Space Grotesk 32sp bold, line height 1.1, tracking about −0.02em. */
val HeroTitle = grotesk(32.sp, lineHeight = 1.1.em, letterSpacing = (-0.02).em)

/** Game card names. Space Grotesk 19sp bold. */
val GameName = grotesk(19.sp)

/** Round game marks. Space Grotesk 18sp bold, as on the home artboard. */
val GameMark = grotesk(18.sp)

/** Ticket and run section titles, empty states, and saved-run names. Space Grotesk 17sp bold. */
val SectionTitle = grotesk(17.sp)

/** Live stat numbers. Space Grotesk 17sp bold. */
val StatNumber = grotesk(17.sp)

/** Big draw counter. Space Grotesk 26sp bold. */
val DrawCounter = grotesk(26.sp)

/** Results headline. Space Grotesk 34sp bold, line height 1.1, tracking about −0.02em. */
val ResultsHeadline = grotesk(34.sp, lineHeight = 1.1.em, letterSpacing = (-0.02).em)

/** Result stat numbers. Space Grotesk 19sp bold. */
val ResultStat = grotesk(19.sp)

/** Stepper digits. Space Grotesk 20sp bold. */
val StepperValue = grotesk(20.sp)

/** Money on a saved-run row. Space Grotesk 15sp bold. */
val InlineNumber = grotesk(15.sp)

/** Body copy. Inter 15sp, line height 1.45. */
val BodyCopy = inter(15.sp, lineHeight = 1.45.em)

/** Prices. Inter 14sp semibold. */
val Price = inter(14.sp, FontWeight.SemiBold)

/** Settings and stepper labels. Inter 14sp semibold, same as [Price]. */
val RowLabel = Price

/** Rules and meta. Inter 13sp. */
val Meta = inter(13.sp)

/** Compact semibold labels. Inter 13sp. */
val MetaLabel = inter(13.sp, FontWeight.SemiBold)

/** Captions and disclaimers. Inter 12sp, line height 1.45. */
val Caption = inter(12.sp, lineHeight = 1.45.em)

/** Uppercase section labels. Inter 12sp semibold, tracking about 0.08em. */
val SectionLabel = inter(12.sp, FontWeight.SemiBold, letterSpacing = 0.08.em)

/** Table text. Inter 14sp. */
val TableText = inter(14.sp)

/** Navigation labels. Inter 12sp semibold. */
val NavLabel = inter(12.sp, FontWeight.SemiBold)

/** Buttons. Inter 15sp semibold. */
val ButtonLabel = inter(15.sp, FontWeight.SemiBold)

val Typography = Typography(
    displayLarge = ResultsHeadline,
    displayMedium = HeroTitle,
    displaySmall = DrawCounter,
    headlineLarge = ScreenTitle,
    headlineMedium = GameName,
    headlineSmall = SectionTitle,
    titleLarge = ResultStat,
    titleMedium = StatNumber,
    titleSmall = InlineNumber,
    bodyLarge = BodyCopy,
    bodyMedium = TableText,
    bodySmall = Meta,
    labelLarge = ButtonLabel,
    labelMedium = NavLabel,
    labelSmall = Caption,
)
