package com.rbit.apps.salesbridgehub.ui.screens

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
import com.rbit.apps.salesbridgehub.core.ErrorBox
import com.rbit.apps.salesbridgehub.core.GroupedRow
import com.rbit.apps.salesbridgehub.core.HeroCard
import com.rbit.apps.salesbridgehub.core.Loading
import com.rbit.apps.salesbridgehub.core.MoneyRow
import com.rbit.apps.salesbridgehub.core.PrimaryButton
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.SBCard
import com.rbit.apps.salesbridgehub.core.SBScreen
import com.rbit.apps.salesbridgehub.core.SecondaryButton
import com.rbit.apps.salesbridgehub.core.SectionTitle
import com.rbit.apps.salesbridgehub.core.date
import com.rbit.apps.salesbridgehub.core.inr
import com.rbit.apps.salesbridgehub.core.loadState
import com.rbit.apps.salesbridgehub.core.rememberLoad
import com.rbit.apps.salesbridgehub.data.Sb
import com.rbit.apps.salesbridgehub.data.methodLabel
import com.rbit.apps.salesbridgehub.ui.LocalHub
import com.rbit.apps.salesbridgehub.ui.Route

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
