package com.example.androidapp.pages.weather

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.androidapp.R
import com.example.androidapp.ui.theme.AndroidAppTheme

@Composable
fun SplashScreen() {
    Image(
        painter = painterResource(
            id = R.drawable.splash_screen
        ),
        contentDescription = "SkyCast splash screen",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop
    )
}

@Preview(
    showBackground = true,
    showSystemUi = true
)
@Composable
fun SplashScreenPreview() {
    AndroidAppTheme {
        SplashScreen()
    }
}