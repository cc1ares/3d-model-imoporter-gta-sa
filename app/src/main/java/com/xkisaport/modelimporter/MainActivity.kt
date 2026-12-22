package com.xkisaport.modelimporter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.xkisaport.modelimporter.ui.AppScreen
import com.xkisaport.modelimporter.ui.theme.XkiSaPortTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            XkiSaPortTheme {
                AppScreen()
            }
        }
    }
}
