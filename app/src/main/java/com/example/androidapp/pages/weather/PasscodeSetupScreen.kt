package com.example.androidapp.pages.weather

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidapp.repository.PasswordRepository
import com.example.androidapp.ui.theme.AndroidAppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch


// ---------------------------------------------------------
// PRIVATE CODE SETUP VIEW MODEL
// ---------------------------------------------------------

class PasscodeSetupViewModel(
    private val passwordRepository:
    PasswordRepository
) : ViewModel() {

    private val _passcode =
        MutableStateFlow("")

    val passcode:
            StateFlow<String> =
        _passcode.asStateFlow()


    private val _isConfirming =
        MutableStateFlow(false)

    val isConfirming:
            StateFlow<Boolean> =
        _isConfirming.asStateFlow()


    private val _error =
        MutableStateFlow<String?>(null)

    val error:
            StateFlow<String?> =
        _error.asStateFlow()


    private val _isDone =
        MutableStateFlow(false)

    val isDone:
            StateFlow<Boolean> =
        _isDone.asStateFlow()


    private var firstEntry = ""

    private var isSaving = false


    // ---------------------------------------------------------
    // ADD DIGIT
    // ---------------------------------------------------------

    fun addDigit(
        digit: String
    ) {

        if (isSaving) {
            return
        }


        if (
            _passcode.value.length <
            PASSCODE_LENGTH
        ) {

            _passcode.value += digit

            _error.value = null
        }
    }


    // ---------------------------------------------------------
    // REMOVE DIGIT
    // ---------------------------------------------------------

    fun removeDigit() {

        if (isSaving) {
            return
        }


        if (
            _passcode.value.isNotEmpty()
        ) {

            _passcode.value =
                _passcode.value.dropLast(1)

            _error.value = null
        }
    }


    // ---------------------------------------------------------
    // CONFIRM
    // ---------------------------------------------------------

    fun confirm() {

        if (isSaving) {
            return
        }


        val entered =
            _passcode.value


        // Must contain exactly 4 digits
        if (
            entered.length !=
            PASSCODE_LENGTH
        ) {

            _error.value =
                "Enter all $PASSCODE_LENGTH digits."

            return
        }


        // -------------------------------------------------
        // FIRST ENTRY
        // -------------------------------------------------

        if (
            !_isConfirming.value
        ) {

            firstEntry = entered

            _passcode.value = ""

            _isConfirming.value = true

            _error.value = null
        }


        // -------------------------------------------------
        // SECOND ENTRY MATCHES
        // -------------------------------------------------

        else if (
            entered == firstEntry
        ) {

            isSaving = true


            viewModelScope.launch {

                passwordRepository
                    .savePassword(
                        entered
                    )


                _isDone.value = true
            }
        }


        // -------------------------------------------------
        // SECOND ENTRY DOES NOT MATCH
        // -------------------------------------------------

        else {

            firstEntry = ""

            _passcode.value = ""

            _isConfirming.value = false

            _error.value =
                "Codes didn't match. Start again."
        }
    }
}


// ---------------------------------------------------------
// PASSCODE SETUP SCREEN
// ---------------------------------------------------------

@Composable
fun PasscodeSetupScreen(
    viewModel: PasscodeSetupViewModel
) {

    val passcode by
    viewModel.passcode.collectAsState()


    val isConfirming by
    viewModel.isConfirming.collectAsState()


    val error by
    viewModel.error.collectAsState()


    PasscodeSetupContent(
        passcode = passcode,

        isConfirming = isConfirming,

        error = error,

        onNumberClick =
            viewModel::addDigit,

        onBackspaceClick =
            viewModel::removeDigit,

        onConfirmClick =
            viewModel::confirm
    )
}


// ---------------------------------------------------------
// PASSCODE SETUP CONTENT
// ---------------------------------------------------------

@Composable
private fun PasscodeSetupContent(
    passcode: String,

    isConfirming: Boolean,

    error: String?,

    onNumberClick:
        (String) -> Unit,

    onBackspaceClick:
        () -> Unit,

    onConfirmClick:
        () -> Unit
) {

    PasscodeScreen(
        passcode = passcode,

        passcodeError =
            error != null,

        onNumberClick =
            onNumberClick,

        onBackspaceClick =
            onBackspaceClick,

        onConfirmClick =
            onConfirmClick,


        // -------------------------------------------------
        // TITLE
        // -------------------------------------------------

        title =
            if (isConfirming) {

                "Confirm private code"

            } else {

                "Create private code"
            },


        // -------------------------------------------------
        // SUBTITLE
        // -------------------------------------------------

        subtitle =
            if (isConfirming) {

                "Enter the same 4 digits again to confirm your private code."

            } else {

                "Choose a 4-digit code you'll use whenever you enter Amica."
            },


        // -------------------------------------------------
        // INFO CARD TITLE
        // -------------------------------------------------

        infoTitle =
            if (isConfirming) {

                "Almost done"

            } else {

                "Keep your space private"
            },


        // -------------------------------------------------
        // INFO CARD CONTENT
        // -------------------------------------------------

        infoText =
            if (isConfirming) {

                "Confirming your code helps make sure you remember the code you'll use to enter Amica."

            } else {

                "You'll be asked for this code whenever you enter Amica, helping keep your private space protected."
            },


        // -------------------------------------------------
        // ERROR
        // -------------------------------------------------

        errorText =
            error ?: ""
    )
}


// ---------------------------------------------------------
// CREATE CODE PREVIEW
// ---------------------------------------------------------

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    name = "Create Private Code"
)
@Composable
fun CreatePrivateCodePreview() {

    AndroidAppTheme {

        PasscodeSetupContent(
            passcode = "",

            isConfirming = false,

            error = null,

            onNumberClick = {},

            onBackspaceClick = {},

            onConfirmClick = {}
        )
    }
}


// ---------------------------------------------------------
// CREATE CODE - ENTERED PREVIEW
// ---------------------------------------------------------

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    name = "Create Private Code - Entered"
)
@Composable
fun CreatePrivateCodeEnteredPreview() {

    AndroidAppTheme {

        PasscodeSetupContent(
            passcode = "12",

            isConfirming = false,

            error = null,

            onNumberClick = {},

            onBackspaceClick = {},

            onConfirmClick = {}
        )
    }
}


// ---------------------------------------------------------
// CONFIRM CODE PREVIEW
// ---------------------------------------------------------

@Preview(
    showBackground = true,
    widthDp = 412,
    heightDp = 892,
    name = "Confirm Private Code"
)
@Composable
fun ConfirmPrivateCodePreview() {

    AndroidAppTheme {

        PasscodeSetupContent(
            passcode = "",

            isConfirming = true,

            error = null,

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
    name = "Private Code Setup Error"
)
@Composable
fun PrivateCodeSetupErrorPreview() {

    AndroidAppTheme {

        PasscodeSetupContent(
            passcode = "",

            isConfirming = false,

            error =
                "Codes didn't match. Start again.",

            onNumberClick = {},

            onBackspaceClick = {},

            onConfirmClick = {}
        )
    }
}