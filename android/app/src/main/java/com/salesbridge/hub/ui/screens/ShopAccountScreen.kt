package com.salesbridge.hub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salesbridge.hub.core.ErrorBox
import com.salesbridge.hub.core.GroupedRow
import com.salesbridge.hub.core.HeroCard
import com.salesbridge.hub.core.Loading
import com.salesbridge.hub.core.MoneyRow
import com.salesbridge.hub.core.PrimaryButton
import com.salesbridge.hub.core.SB
import com.salesbridge.hub.core.SBCard
import com.salesbridge.hub.core.SBScreen
import com.salesbridge.hub.core.SecondaryButton
import com.salesbridge.hub.core.SectionTitle
import com.salesbridge.hub.core.date
import com.salesbridge.hub.core.inr
import com.salesbridge.hub.core.loadState
import com.salesbridge.hub.core.rememberLoad
import com.salesbridge.hub.data.Sb
import com.salesbridge.hub.data.methodLabel
import com.salesbridge.hub.ui.LocalHub
import com.salesbridge.hub.ui.Route

@Composable
fun ShopAccountScreen(shopId: Int) {
    val s = LocalHub.current
    val uri = LocalUriHandler.current
    val account = rememberLoad(shopId, s.version) { Sb.outstanding().firstOrNull { it.id == shopId } }
    val orders = rememberLoad(shopId, s.version) { Sb.orders(shopId = shopId) }
    val payments = rememberLoad(shopId, s.version) { Sb.payments(shopId) }

    val a = account.data
    if (a == null) {
        SBScreen(title = "Shop", onBack = s::back) {
            item {
                when {
                    account.error != null -> ErrorBox(account.error, account.reload)
                    account.loading -> Loading()
                    else -> ErrorBox("This shop isn't in your list.")
                }
            }
        }
        return
    }
    val overLimit = a.creditLimit > 0 && a.outstanding > a.creditLimit

    SBScreen(
        title = a.name,
        subtitle = listOfNotNull(a.city, a.routeName).joinToString(" · ").ifEmpty { null },
        onBack = s::back,
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("Order", Modifier.weight(1f), icon = Icons.Outlined.ShoppingBag) { s.push(Route.NewOrder(shopId)) }
                PrimaryButton("Collect", Modifier.weight(1f), icon = Icons.Outlined.AccountBalanceWallet) { s.push(Route.Collect(shopId)) }
            }
        },
    ) {
        item {
            HeroCard {
                Text("Outstanding", color = SB.Brand100, fontSize = 14.sp)
                Text(inr(a.outstanding), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                if (overLimit) Text("Over the credit limit by ${inr(a.outstanding - a.creditLimit)}", color = SB.Amber300, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                a.ownerPhone?.let { phone ->
                    Row(
                        Modifier.padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.15f))
                            .clickable { runCatching { uri.openUri("tel:" + phone.filterNot(Char::isWhitespace)) } }.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Phone, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Call ${a.ownerName ?: phone}", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }
        }
        item {
            SBCard(Modifier.padding(top = 12.dp)) {
                Column {
                    MoneyRow("Total billed", inr(a.billed))
                    MoneyRow("Total paid", inr(a.paid))
                    HorizontalDivider(color = SB.Slate100, modifier = Modifier.padding(vertical = 4.dp))
                    MoneyRow("Credit limit", if (a.creditLimit > 0) inr(a.creditLimit) else "None", muted = true)
                    MoneyRow("Last payment", a.lastPaymentAt?.let(::date) ?: "Never", muted = true)
                    a.salespersonName?.let { MoneyRow("Salesperson", it, muted = true) }
                }
            }
        }

        item { SectionTitle("Unpaid orders") }
        loadState(orders) { list ->
            val unpaid = list.filter { s.statusOf(it.status).kind != "cancelled" && it.total - it.paid > 0.005 }
            if (unpaid.isEmpty()) item { SBCard { Text("No unpaid orders", color = SB.Slate500, fontSize = 14.sp) } }
            itemsIndexed(unpaid, key = { _, o -> "o${o.id}" }) { i, o ->
                GroupedRow(i, unpaid.size, onClick = { s.push(Route.Order(o.id)) }) { OrderListRow(s, o, showShop = false) }
            }
        }

        item { SectionTitle("Recent payments") }
        loadState(payments) { list ->
            val recent = list.take(10)
            if (recent.isEmpty()) item { SBCard { Text("No payments yet", color = SB.Slate500, fontSize = 14.sp) } }
            itemsIndexed(recent, key = { _, p -> "p${p.id}" }) { i, p ->
                GroupedRow(i, recent.size) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${p.receiptNo} · ${methodLabel(p.method)}", fontWeight = FontWeight.Medium)
                            Text("${date(p.collectedAt)} · ${p.orderNo ?: "On account"} · ${p.collectedByName}", color = SB.Slate500, fontSize = 12.sp)
                        }
                        Text(inr(p.amount), fontWeight = FontWeight.SemiBold, color = SB.Brand700)
                    }
                }
            }
        }
    }
}
