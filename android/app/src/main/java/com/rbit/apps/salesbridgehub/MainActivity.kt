package com.rbit.apps.salesbridgehub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rbit.apps.salesbridgehub.core.Auth
import com.rbit.apps.salesbridgehub.core.SalesBridgeTheme
import com.rbit.apps.salesbridgehub.ui.HubApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Auth.init(this)
        setContent { SalesBridgeTheme { HubApp() } }
    }
}
