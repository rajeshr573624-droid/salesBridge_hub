package com.rbit.apps.salesbridgehub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rbit.apps.salesbridgehub.core.Auth
import com.rbit.apps.salesbridgehub.core.ErrorBox
import com.rbit.apps.salesbridgehub.core.PrimaryButton
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.LightStatusBarIcons
import com.rbit.apps.salesbridgehub.core.SBTextField
import com.rbit.apps.salesbridgehub.core.SecondaryButton
import com.rbit.apps.salesbridgehub.ui.toast
import kotlinx.coroutines.launch

@Composable
fun LoginScreen() {
    LightStatusBarIcons()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).imePadding()) {
        Column(
            Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(SB.Brand600, SB.Brand900))).statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 40.dp, bottom = 48.dp),
        ) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Business, null, tint = Color.White, modifier = Modifier.size(32.dp))
            }
            Text("SalesBridge Hub", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 20.dp))
            Text("Visits, orders and collections for your team, on the road.", color = SB.Brand100, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Column(
            Modifier.offset(y = (-24).dp).fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Color.White).padding(start = 24.dp, end = 24.dp, top = 32.dp),
        ) {
            error?.let { ErrorBox(it) }
            SBTextField(email, { email = it }, "Work email", placeholder = "you@company.com", keyboardType = KeyboardType.Email)
            SBTextField(password, { password = it }, "Password", keyboardType = KeyboardType.Password, password = true)
            PrimaryButton("Sign in", Modifier.fillMaxWidth(), busy = busy, enabled = email.isNotBlank() && password.isNotEmpty()) {
                busy = true
                error = null
                scope.launch {
                    try { Auth.signIn(email, password) } catch (e: Exception) { error = e.message; busy = false }
                }
            }
            Text(
                "Forgot password?",
                color = SB.Brand700, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).clickable {
                    error = null
                    scope.launch {
                        try { Auth.sendPasswordReset(email); context.toast("Password reset email sent") } catch (e: Exception) { error = e.message }
                    }
                },
            )
            Spacer(Modifier.height(24.dp))
            Text(
                "Use the same login as the SalesBridge web app. Your admin adds you under Settings → Users & Access.",
                color = SB.Slate500, fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp).navigationBarsPadding(),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
