package com.example.finalwork

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.finalwork.core.nav.FocusNavHost
import com.example.finalwork.core.ui.theme.FocusPlanetTheme

/**
 * 唯一 Activity，承载 Compose 导航。
 * 成员 A（张恩鸣）维护。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FocusPlanetTheme {
                FocusNavHost()
            }
        }
    }
}
