package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.utils.LanguageUtils
import com.example.navigation.TarikiNavGraph
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        // Read the language preference and wrap the context before the activity is created
        val lang = LanguageUtils.getSavedLanguage(newBase)
        super.attachBaseContext(LanguageUtils.wrapContext(newBase, lang))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                TarikiNavGraph()
            }
        }
    }
}
