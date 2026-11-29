package com.example.androidapp.pages.weather

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.R
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaSurface
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme


// ---------------------------------------------------------
// PASSCODE SCREEN WITH VIEW MODEL
// ---------------------------------------------------------

@Composable
fun PasscodeScreenWithViewModel(
    viewModel: WeatherAppViewModel
) {

    val passcode by
    viewModel.passcode.collectAsState()

    val passcodeError by
    viewModel.passcodeError.collectAsState()


    PasscodeScreen(
        passcode = passcode,

        passcodeError = passcodeError,

        onNumberClick = { digit ->

            viewModel.addPasscodeDigit(
                digit
            )
        },

        onBackspaceClick = {

            viewModel.removePasscodeDigit()
        },

        onConfirmClick = {

            viewModel.checkPasscode()
        },

        title = "Enter private code",

        subtitle =
            "Use your 4-digit code to enter Amica.",

        infoTitle = "Private access",

        infoText =
            "Your private code helps keep your Amica space protected whenever you open the app.",

        errorText =
            "Incorrect private code. Please try again."
    )
}


// ---------------------------------------------------------
// PASSCODE SCREEN
// ---------------------------------------------------------

@Composable
fun PasscodeScreen(
    passcode: String,

    passcodeError: Boolean,

    onNumberClick: (String) -> Unit,

    onBackspaceClick: () -> Unit,

    onConfirmClick: () -> Unit,

    title: String = "Enter private code",

    subtitle: String =
        "Use your 4-digit code to enter Amica.",

    infoTitle: String = "Private access",

    infoText: String =
        "Your private code helps keep your Amica space protected whenever you open the app.",

    errorText: String =
        "Incorrect private code. Please try again."
) {

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

        Spacer(
            modifier = Modifier.height(10.dp)
        )


        // -------------------------------------------------
        // AMICA ICON
        // -------------------------------------------------

        Image(
            painter = painterResource(
                id = R.drawable.amica_icon
            ),

            contentDescription = "Amica",

            modifier = Modifier.size(76.dp)
        )


        Spacer(
            modifier = Modifier.height(20.dp)
        )


        // -------------------------------------------------
        // TITLE
        // -------------------------------------------------

        Text(
            text = title,

            fontSize = 30.sp,

            fontWeight = FontWeight.Bold,

            color = AmicaTeal,

            textAlign = TextAlign.Center
        )


        Spacer(
            modifier = Modifier.height(6.dp)
        )


        Text(
            text = subtitle,

            fontSize = 15.sp,

            color = AmicaMutedInk,

            textAlign = TextAlign.Center,

            modifier = Modifier.padding(
                horizontal = 10.dp
            )
        )


        Spacer(
            modifier = Modifier.height(22.dp)
        )


        // -------------------------------------------------
        // PASSCODE DOTS
        // -------------------------------------------------

        PasscodeDots(
            enteredDigits = passcode.length,

            hasError = passcodeError
        )


        // -------------------------------------------------
        // ERROR MESSAGE
        // -------------------------------------------------

        if (passcodeError) {

            Spacer(
                modifier = Modifier.height(10.dp)
            )

            Text(
                text = errorText,

                fontSize = 13.sp,

                fontWeight =
                    FontWeight.Medium,

                color =
                    Color(0xFFB3261E),

                textAlign = TextAlign.Center
            )
        }


        Spacer(
            modifier = Modifier.height(
                if (passcodeError) {
                    18.dp
                } else {
                    24.dp
                }
            )
        )


        // -------------------------------------------------
        // PRIVATE ACCESS INFO CARD
        // -------------------------------------------------

        Surface(
            modifier = Modifier.fillMaxWidth(),

            shape = RoundedCornerShape(18.dp),

            color = AmicaSurface,

            border = BorderStroke(
                width = 1.dp,

                color = AmicaTeal.copy(
                    alpha = 0.14f
                )
            )
        ) {

            Column(
                modifier = Modifier.padding(
                    horizontal = 18.dp,
                    vertical = 15.dp
                )
            ) {

                Text(
                    text = infoTitle,

                    fontSize = 15.sp,

                    fontWeight =
                        FontWeight.SemiBold,

                    color = AmicaTeal
                )


                Spacer(
                    modifier = Modifier.height(4.dp)
                )


                Text(
                    text = infoText,

                    fontSize = 13.sp,

                    color = AmicaMutedInk
                )
            }
        }


        Spacer(
            modifier = Modifier.height(26.dp)
        )


        // -------------------------------------------------
        // NUMBER PAD
        // -------------------------------------------------

        NumberPad(
            onNumberClick = onNumberClick,

            onBackspaceClick =
                onBackspaceClick,

            onConfirmClick =
                onConfirmClick
        )


        // Push footer to bottom
        Spacer(
            modifier = Modifier.weight(1f)
        )


        // -------------------------------------------------
        // FOOTER
        // -------------------------------------------------

        Text(
            text = "Amica  •  Your safe friend",

            fontSize = 12.sp,

            color = AmicaMutedInk.copy(
                alpha = 0.72f
            ),

            textAlign = TextAlign.Center
        )


        Spacer(
            modifier = Modifier.height(8.dp)
        )
        }
    }
}


// ---------------------------------------------------------
// PASSCODE DOTS
// ---------------------------------------------------------

@Composable
fun PasscodeDots(
    enteredDigits: Int,

    hasError: Boolean = false,

    modifier: Modifier = Modifier
) {

    Row(
        modifier = modifier,

        horizontalArrangement =
            Arrangement.spacedBy(18.dp)
    ) {

        repeat(4) { index ->

            Surface(
                modifier = Modifier.size(16.dp),

                shape = CircleShape,

                color =
                    when {

                        // ERROR IS RED
                        hasError -> {
                            Color(0xFFB3261E)
                        }

                        index < enteredDigits -> {
                            AmicaTeal
                        }

                        else -> {
                            AmicaSurface
                        }
                    }
            ) {}
        }
    }
}


// ---------------------------------------------------------
// NUMBER PAD
// ---------------------------------------------------------

@Composable
fun NumberPad(
    onNumberClick: (String) -> Unit,

    onBackspaceClick: () -> Unit,

    onConfirmClick: () -> Unit
) {

    Column(
        horizontalAlignment =
            Alignment.CenterHorizontally,

        verticalArrangement =
            Arrangement.spacedBy(14.dp)
    ) {

        NumberPadRow(
            numbers =
                listOf(
                    "1",
                    "2",
                    "3"
                ),

            onNumberClick =
                onNumberClick
        )


        NumberPadRow(
            numbers =
                listOf(
                    "4",
                    "5",
                    "6"
                ),

            onNumberClick =
                onNumberClick
        )


        NumberPadRow(
            numbers =
                listOf(
                    "7",
                    "8",
                    "9"
                ),

            onNumberClick =
                onNumberClick
        )


        Row(
            horizontalArrangement =
                Arrangement.spacedBy(18.dp),

            verticalAlignment =
                Alignment.CenterVertically
        ) {

            // DELETE
            KeypadIconButton(
                onClick =
                    onBackspaceClick,

                containerColor =
                    AmicaSurface,

                contentColor =
                    AmicaTeal
            ) {

                Icon(
                    imageVector =
                        Icons.AutoMirrored
                            .Filled.Backspace,

                    contentDescription =
                        "Delete last digit",

                    tint = AmicaTeal,

                    modifier =
                        Modifier.size(25.dp)
                )
            }


            // ZERO
            NumberButton(
                number = "0",

                onClick = {

                    onNumberClick("0")
                }
            )


            // CONFIRM
            KeypadIconButton(
                onClick =
                    onConfirmClick,

                containerColor =
                    AmicaTeal,

                contentColor =
                    Color.White
            ) {

                Icon(
                    imageVector =
                        Icons.AutoMirrored
                            .Filled.ArrowForward,

                    contentDescription =
                        "Confirm private code",

                    tint = Color.White,

                    modifier =
                        Modifier.size(26.dp)
                )
            }
        }
    }
}


// ---------------------------------------------------------
// NUMBER PAD ROW
// ---------------------------------------------------------

@Composable
fun NumberPadRow(
    numbers: List<String>,

    onNumberClick: (String) -> Unit
) {

    Row(
        horizontalArrangement =
            Arrangement.spacedBy(18.dp)
    ) {

        numbers.forEach { number ->

            NumberButton(
                number = number,

                onClick = {

                    onNumberClick(number)
                }
            )
        }
    }
}


// ---------------------------------------------------------
// NUMBER BUTTON
// ---------------------------------------------------------

@Composable
fun NumberButton(
    number: String,

    onClick: () -> Unit
) {

    Surface(
        onClick = onClick,

        modifier =
            Modifier.size(74.dp),

        shape = CircleShape,

        color = AmicaSurface,

        border = BorderStroke(
            width = 1.dp,

            color = AmicaTeal.copy(
                alpha = 0.06f
            )
        )
    ) {

        Box(
            contentAlignment =
                Alignment.Center
        ) {

            Text(
                text = number,

                fontSize = 21.sp,

                fontWeight =
                    FontWeight.Medium,

                color = AmicaTeal
            )
        }
    }
}


// ---------------------------------------------------------
// KEYPAD ICON BUTTON
// ---------------------------------------------------------

@Composable
fun KeypadIconButton(
    onClick: () -> Unit,

    containerColor: Color,

    contentColor: Color,

    content: @Composable () -> Unit
) {

    Surface(
        onClick = onClick,

        modifier =
            Modifier.size(74.dp),

        shape = CircleShape,

        color = containerColor,

        contentColor = contentColor,

        border =
            if (
                containerColor ==
                AmicaSurface
            ) {

                BorderStroke(
                    width = 1.dp,

                    color =
                        AmicaTeal.copy(
                            alpha = 0.06f
                        )
                )

            } else {

                null
            }
    ) {

        Box(
            contentAlignment =
                Alignment.Center
        ) {

            content()
        }
    }
}


// ---------------------------------------------------------
// NORMAL PREVIEW
// ---------------------------------------------------------

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    name = "Private Code"
)
@Composable
fun PasscodeScreenPreview() {

    AndroidAppTheme {

        PasscodeScreen(
            passcode = "",

            passcodeError = false,

            onNumberClick = {},

            onBackspaceClick = {},

            onConfirmClick = {}
        )
    }
}


// ---------------------------------------------------------
// PARTIALLY ENTERED PREVIEW
// ---------------------------------------------------------

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    name = "Private Code - Entered"
)
@Composable
fun PasscodeEnteredPreview() {

    AndroidAppTheme {

        PasscodeScreen(
            passcode = "12",

            passcodeError = false,

            onNumberClick = {},

            onBackspaceClick = {},

            onConfirmClick = {}
        )
    }
}


// ---------------------------------------------------------
// ERROR PREVIEW
// ---------------------------------------------------------

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    name = "Private Code - Error"
)
@Composable
fun PasscodeErrorPreview() {

    AndroidAppTheme {

        PasscodeScreen(
            passcode = "1234",

            passcodeError = true,

            onNumberClick = {},

            onBackspaceClick = {},

            onConfirmClick = {}
        )
    }
}