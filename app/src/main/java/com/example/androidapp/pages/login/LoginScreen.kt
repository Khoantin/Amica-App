package com.example.androidapp.pages.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.example.androidapp.R
import com.example.androidapp.pages.accountsetup.AccountSetupBackButton
import com.example.androidapp.pages.accountsetup.AccountSetupTextField
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme


// ---------------------------------------------------------
// LOGIN SCREEN
// ---------------------------------------------------------

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onBackClick: () -> Unit = {},
    onLoginSuccess: () -> Unit = {}
) {

    var email by remember {
        mutableStateOf("")
    }

    var password by remember {
        mutableStateOf("")
    }


    LoginScreenContent(
        email = email,

        onEmailChange = {
            email = it
        },

        password = password,

        onPasswordChange = {
            password = it
        },

        isLoading = viewModel.isLoading,

        errorMessage = viewModel.errorMessage,

        infoMessage = viewModel.infoMessage,

        onBackClick = onBackClick,

        onLoginClick = {
            viewModel.login(
                email,
                password,
                onLoginSuccess
            )
        },

        onForgotPasswordClick = {
            viewModel.sendPasswordReset(
                email
            )
        }
    )
}


// ---------------------------------------------------------
// LOGIN UI
// ---------------------------------------------------------

@Composable
private fun LoginScreenContent(
    email: String,
    onEmailChange: (String) -> Unit,

    password: String,
    onPasswordChange: (String) -> Unit,

    isLoading: Boolean,

    errorMessage: String?,

    infoMessage: String?,

    onBackClick: () -> Unit,

    onLoginClick: () -> Unit,

    onForgotPasswordClick: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                MaterialTheme.colorScheme.background
            )
            .safeDrawingPadding()
            .verticalScroll(
                rememberScrollState()
            )
            .padding(horizontal = 24.dp)
    ) {

        Spacer(
            modifier = Modifier.height(6.dp)
        )


        // -------------------------------------------------
        // BACK BUTTON
        // -------------------------------------------------

        AccountSetupBackButton(
            onClick = onBackClick
        )


        Spacer(
            modifier = Modifier.height(14.dp)
        )


        // -------------------------------------------------
        // AMICA ICON
        // -------------------------------------------------

        Image(
            painter = painterResource(
                id = R.drawable.amica_icon
            ),

            contentDescription = "Amica",

            modifier = Modifier
                .size(62.dp)
                .align(
                    Alignment.CenterHorizontally
                )
        )


        Spacer(
            modifier = Modifier.height(18.dp)
        )


        // -------------------------------------------------
        // HEADER
        // -------------------------------------------------

        Text(
            text = "Welcome back",

            fontSize = 28.sp,

            fontWeight = FontWeight.Bold,

            color = AmicaTeal,

            textAlign = TextAlign.Center,

            modifier = Modifier.fillMaxWidth()
        )


        Spacer(
            modifier = Modifier.height(5.dp)
        )


        Text(
            text = "Log in to continue to Amica.",

            fontSize = 14.sp,

            color = AmicaMutedInk,

            textAlign = TextAlign.Center,

            modifier = Modifier.fillMaxWidth()
        )


        Spacer(
            modifier = Modifier.height(30.dp)
        )


        // -------------------------------------------------
        // EMAIL
        // -------------------------------------------------

        AccountSetupTextField(
            value = email,

            onValueChange = onEmailChange,

            label = "Email"
        )


        Spacer(
            modifier = Modifier.height(14.dp)
        )


        // -------------------------------------------------
        // PASSWORD
        // -------------------------------------------------

        AccountSetupTextField(
            value = password,

            onValueChange = onPasswordChange,

            label = "Password",

            isPassword = true
        )


        Spacer(
            modifier = Modifier.height(5.dp)
        )


        // -------------------------------------------------
        // FORGOT PASSWORD
        // -------------------------------------------------

        Text(
            text = "Forgot password?",

            fontSize = 13.sp,

            fontWeight = FontWeight.SemiBold,

            color = AmicaTeal,

            textDecoration =
                TextDecoration.Underline,

            modifier = Modifier
                .align(
                    Alignment.End
                )
                .clickable(
                    enabled = !isLoading
                ) {
                    onForgotPasswordClick()
                }
                .padding(
                    vertical = 5.dp
                )
        )


        // -------------------------------------------------
        // ERROR
        // -------------------------------------------------

        if (errorMessage != null) {

            Spacer(
                modifier = Modifier.height(10.dp)
            )

            Text(
                text = errorMessage,

                color =
                    MaterialTheme.colorScheme.error,

                fontSize = 13.sp,

                modifier =
                    Modifier.fillMaxWidth()
            )
        }


        // -------------------------------------------------
        // INFO
        // -------------------------------------------------

        if (infoMessage != null) {

            Spacer(
                modifier = Modifier.height(10.dp)
            )

            Text(
                text = infoMessage,

                color = AmicaTeal,

                fontSize = 13.sp,

                modifier =
                    Modifier.fillMaxWidth()
            )
        }


        Spacer(
            modifier = Modifier.height(24.dp)
        )


        // -------------------------------------------------
        // LOGIN BUTTON
        // -------------------------------------------------

        Button(
            onClick = onLoginClick,

            enabled = !isLoading,

            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),

            shape =
                RoundedCornerShape(28.dp),

            colors =
                ButtonDefaults.buttonColors(
                    containerColor = AmicaTeal,

                    contentColor = Color.White,

                    disabledContainerColor =
                        AmicaTeal.copy(
                            alpha = 0.45f
                        )
                )
        ) {

            Text(
                text =
                    if (isLoading) {
                        "Logging in..."
                    } else {
                        "Log In"
                    },

                fontSize = 17.sp,

                fontWeight =
                    FontWeight.SemiBold
            )
        }


        Spacer(
            modifier = Modifier.height(28.dp)
        )
    }
}


// ---------------------------------------------------------
// EMPTY PREVIEW
// ---------------------------------------------------------

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    name = "Login"
)
@Composable
fun LoginScreenPreview() {

    AndroidAppTheme {

        LoginScreenContent(
            email = "",

            onEmailChange = {},

            password = "",

            onPasswordChange = {},

            isLoading = false,

            errorMessage = null,

            infoMessage = null,

            onBackClick = {},

            onLoginClick = {},

            onForgotPasswordClick = {}
        )
    }
}


// ---------------------------------------------------------
// FILLED PREVIEW
// ---------------------------------------------------------

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    name = "Login Filled"
)
@Composable
fun LoginScreenFilledPreview() {

    AndroidAppTheme {

        LoginScreenContent(
            email = "example@email.com",

            onEmailChange = {},

            password = "password123",

            onPasswordChange = {},

            isLoading = false,

            errorMessage = null,

            infoMessage = null,

            onBackClick = {},

            onLoginClick = {},

            onForgotPasswordClick = {}
        )
    }
}