package com.example.androidapp.pages.accountsetup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.androidapp.pages.resources.SITUATION_PRIVACY_NOTE
import com.example.androidapp.pages.resources.SituationChips
import com.example.androidapp.pages.resources.SituationNeed
import com.example.androidapp.ui.theme.AmicaMutedInk
import com.example.androidapp.ui.theme.AmicaTeal
import com.example.androidapp.ui.theme.AndroidAppTheme

/** Optional step for personal accounts. Skip saves nothing. */
@Composable
fun SituationStep(
    selected: Set<SituationNeed>,
    onChange: (Set<SituationNeed>) -> Unit,
    onBackClick: () -> Unit,
    onContinueClick: () -> Unit,
    onSkipClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(6.dp))
        AccountSetupBackButton(onClick = onBackClick)

        Text(
            text = "What would help most right now?",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = AmicaTeal
        )
        Spacer(Modifier.height(8.dp))
        Text(text = SITUATION_PRIVACY_NOTE, fontSize = 14.sp, color = AmicaMutedInk)
        Spacer(Modifier.height(4.dp))
        Text(text = "Choose any that apply. You can change this later in Settings.", fontSize = 14.sp, color = AmicaMutedInk)

        Spacer(Modifier.height(20.dp))
        SituationChips(selected = selected, onChange = onChange)
        Spacer(Modifier.height(28.dp))

        Button(
            onClick = onContinueClick,
            enabled = selected.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AmicaTeal, contentColor = Color.White)
        ) {
            Text("Continue", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onSkipClick, modifier = Modifier.fillMaxWidth()) {
            Text("Skip", color = AmicaTeal, fontSize = 16.sp)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 800)
@Composable
private fun SituationStepPreview() {
    AndroidAppTheme {
        SituationStep(
            selected = setOf(SituationNeed.SAFE_PLACE, SituationNeed.LEGAL_HELP),
            onChange = {}, onBackClick = {}, onContinueClick = {}, onSkipClick = {}
        )
    }
}
