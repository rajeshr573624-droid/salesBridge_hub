package com.rbit.apps.salesbridgehub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rbit.apps.salesbridgehub.BuildConfig
import com.rbit.apps.salesbridgehub.core.Badge
import com.rbit.apps.salesbridgehub.core.MoneyRow
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.SBCard
import com.rbit.apps.salesbridgehub.core.SBScreen
import com.rbit.apps.salesbridgehub.core.SecondaryButton
import com.rbit.apps.salesbridgehub.ui.LocalHub

@Composable
fun ProfileScreen() {
    val s = LocalHub.current
    val u = s.user
    SBScreen(title = "Profile", onBack = s::back) {
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(SB.Brand100), contentAlignment = Alignment.Center) {
                    Text(u.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = SB.Brand800)
                }
                Text(u.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Box(Modifier.padding(top = 6.dp)) { Badge(u.roleLabel, "green") }
            }
        }
        item {
            SBCard {
                Column {
                    MoneyRow("Email", u.email)
                    u.phone?.let { MoneyRow("Phone", it) }
                    u.employeeCode?.let { MoneyRow("Employee code", it) }
                    u.territory?.let { MoneyRow("Territory", it) }
                    MoneyRow("Company", s.settings.companyName.ifBlank { "—" })
                }
            }
        }
        item {
            SecondaryButton("Sign out", Modifier.fillMaxWidth().padding(top = 24.dp), icon = Icons.AutoMirrored.Outlined.Logout) { s.signOut() }
        }
        item {
            Text("SalesBridge Hub ${BuildConfig.VERSION_NAME}", color = SB.Slate400, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(top = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
