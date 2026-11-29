package com.example.androidapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.ui.theme.AmicaInk
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaTeal

// Amica's look, taken from the Login and Account Setup screens.
//
// This is deliberately separate from MaterialTheme. The weather cover inherits
// the app typography and the game cover draws with the app colour scheme, so
// changing Theme.kt or Type.kt would put Amica styling on the covers.

object AmicaText {

    private fun style(size: Int, lineHeight: Int, weight: FontWeight, color: Color) =
        TextStyle(
            fontSize = size.sp,
            lineHeight = lineHeight.sp,
            fontWeight = weight,
            letterSpacing = 0.5.sp,
            color = color
        )

    /** Screen titles. */
    val Title = style(28, 34, FontWeight.Bold, AmicaTeal)

    val DialogTitle = style(20, 26, FontWeight.Bold, AmicaTeal)

    /** Small grey line under a title. */
    val Subtitle = style(14, 20, FontWeight.Normal, AmicaMutedInk)

    /** Heading for a group of fields or cards. */
    val Section = style(17, 24, FontWeight.SemiBold, AmicaTeal)

    /** Heading inside a card or row. */
    val CardTitle = style(16, 22, FontWeight.SemiBold, AmicaTeal)

    /** Supporting line inside a card or row. */
    val CardBody = style(13, 18, FontWeight.Normal, AmicaMutedInk)

    /** Normal reading text. */
    val Body = style(15, 22, FontWeight.Normal, AmicaInk)

    /** Label above a field. */
    val Label = style(14, 20, FontWeight.Medium, AmicaTeal)

    /** Text typed into a field. */
    val Input = style(16, 24, FontWeight.Normal, AmicaTeal)

    /** Helper, error and status lines. */
    val Caption = style(13, 18, FontWeight.Normal, AmicaMutedInk)
}

object AmicaDimens {
    val ScreenGutter = 24.dp
    val ControlHeight = 54.dp
    val MinTouchTarget = 48.dp
    val CardPadding = 16.dp
    val ItemSpacing = 12.dp
    val SectionSpacing = 22.dp

    /** Keeps the last item clear of the floating Quick Exit button. */
    val QuickExitClearance = 96.dp
}

object AmicaShapes {
    val Button = RoundedCornerShape(28.dp)
    val Field = RoundedCornerShape(12.dp)
    val Card = RoundedCornerShape(18.dp)
    val IconBlock = RoundedCornerShape(14.dp)
    val Dialog = RoundedCornerShape(24.dp)
}

/** Hairline border used on cards and fields. */
internal val AmicaHairline = BorderStroke(1.dp, AmicaTeal.copy(alpha = 0.15f))
