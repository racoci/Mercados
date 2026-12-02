package com.mercados.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mercados.app.ui.navigation.AppNavigation
import com.mercados.app.ui.theme.MercadosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as MercadosApplication

        setContent {
            MercadosTheme {
                AppNavigation(app = app)
            }
        }
    }
}
