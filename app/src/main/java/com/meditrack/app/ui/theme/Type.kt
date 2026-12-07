package com.meditrack.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.meditrack.app.R

/** Inter (SIL Open Font License) — a licensed stand-in for SF Pro, which cannot ship on Android. */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** Inter Display: tighter optical design for sizes of 20 sp and up. */
val InterDisplay = FontFamily(
    Font(R.font.inter_display_semibold, FontWeight.SemiBold),
    Font(R.font.inter_display_bold, FontWeight.Bold),
)

private val Trimmed = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

private fun style(
    family: FontFamily,
    size: Int,
    line: Int,
    weight: FontWeight,
    tracking: Double,
    tabular: Boolean = false,
) = TextStyle(
    fontFamily = family,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = tracking.em,
    lineHeightStyle = Trimmed,
    fontFeatureSettings = if (tabular) "tnum, cv11" else "cv11",
)

@Immutable
data class AppTypography(
    /** 34 sp bold — screen titles. */
    val largeTitle: TextStyle = style(InterDisplay, 34, 41, FontWeight.Bold, -0.022),
    /** 22 sp semibold — main section titles. */
    val title: TextStyle = style(InterDisplay, 22, 28, FontWeight.SemiBold, -0.017),
    /** 17 sp semibold — card titles and navigation titles. */
    val headline: TextStyle = style(Inter, 17, 22, FontWeight.SemiBold, -0.012),
    /** 16 sp — standard body. */
    val body: TextStyle = style(Inter, 16, 22, FontWeight.Normal, -0.011),
    val bodyMedium: TextStyle = style(Inter, 16, 22, FontWeight.Medium, -0.011),
    /** 14 sp — secondary information. */
    val secondary: TextStyle = style(Inter, 14, 19, FontWeight.Normal, -0.006),
    val secondaryMedium: TextStyle = style(Inter, 14, 19, FontWeight.Medium, -0.006),
    /** 13 sp — captions and section footers. */
    val caption: TextStyle = style(Inter, 13, 18, FontWeight.Normal, -0.003),
    val captionMedium: TextStyle = style(Inter, 13, 18, FontWeight.SemiBold, -0.003),
    /** 12 sp — tab labels and tiny tags. */
    val caption2: TextStyle = style(Inter, 12, 16, FontWeight.Medium, 0.0),
    /** 36 sp — progress numbers, tabular. */
    val numberLarge: TextStyle = style(InterDisplay, 36, 40, FontWeight.Bold, -0.02, tabular = true),
    /** 17 sp — times and counts in rows, tabular. */
    val numeric: TextStyle = style(Inter, 16, 22, FontWeight.Medium, -0.011, tabular = true),
    val numericSmall: TextStyle = style(Inter, 14, 19, FontWeight.Medium, -0.006, tabular = true),
    /** 72 sp — alarm clock face, tabular. */
    val clock: TextStyle = style(InterDisplay, 76, 80, FontWeight.SemiBold, -0.03, tabular = true),
)
