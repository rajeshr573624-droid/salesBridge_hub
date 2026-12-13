package com.salesbridge.hub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.salesbridge.hub.core.Auth
import com.salesbridge.hub.core.SalesBridgeTheme
import com.salesbridge.hub.ui.HubApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Auth.init(this)
        setContent { SalesBridgeTheme { HubApp() } }
    }
}
