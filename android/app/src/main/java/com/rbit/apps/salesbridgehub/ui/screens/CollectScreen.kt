package com.rbit.apps.salesbridgehub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rbit.apps.salesbridgehub.core.ErrorBox
import com.rbit.apps.salesbridgehub.core.Loading
import com.rbit.apps.salesbridgehub.core.MoneyRow
import com.rbit.apps.salesbridgehub.core.PrimaryButton
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.SBCard
import com.rbit.apps.salesbridgehub.core.SBScreen
import com.rbit.apps.salesbridgehub.core.SBTextField
import com.rbit.apps.salesbridgehub.core.SecondaryButton
import com.rbit.apps.salesbridgehub.core.SectionTitle
import com.rbit.apps.salesbridgehub.core.date
import com.rbit.apps.salesbridgehub.core.dateTime
import com.rbit.apps.salesbridgehub.core.inr
import com.rbit.apps.salesbridgehub.core.rememberLoad
import com.rbit.apps.salesbridgehub.core.round2
import com.rbit.apps.salesbridgehub.data.METHODS
import com.rbit.apps.salesbridgehub.data.Payment
import com.rbit.apps.salesbridgehub.data.Sb
import com.rbit.apps.salesbridgehub.data.methodLabel
import com.rbit.apps.salesbridgehub.ui.LocalHub
import com.rbit.apps.salesbridgehub.ui.Route
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun CollectScreen(shopId: Int, initialOrderId: Int?) {
    val s = LocalHub.current
    val scope = rememberCoroutineScope()
    val load = rememberLoad(shopId) {
        coroutineScope {
            val account = async { Sb.outstanding().firstOrNull { it.id == shopId } }
            val orders = async { Sb.orders(shopId = shopId) }
            account.await() to orders.await().filter { s.statusOf(it.status).kind != "cancelled" && it.total - it.paid > 0.005 }
        }
    }
    var orderId by remember { mutableStateOf(initialOrderId) }
    var amount by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("cash") }
    var reference by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var receipt by remember { mutableStateOf<Payment?>(null) }

    val data = load.data
    // Prefill the amount with what's due on the chosen order, or the shop's whole balance.
    LaunchedEffect(data, orderId) {
        if (data == null) return@LaunchedEffect
        val due = data.second.firstOrNull { it.id == orderId }?.let { it.total - it.paid } ?: data.first?.outstanding ?: 0.0
        if (due > 0) amount = round2(due).let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }
    }

    receipt?.let { p -> Receipt(p); return }
    if (data == null) {
        SBScreen(title = "Collect payment", onBack = s::back) { item { if (load.error != null) ErrorBox(load.error, load.reload) else Loading() } }
        return
    }
    val (account, unpaid) = data
    val value = amount.toDoubleOrNull() ?: 0.0
    val needsRef = s.settings.requireReference && method != "cash"

    SBScreen(
        title = "Collect payment",
        subtitle = account?.name,
        onBack = s::back,
        footer = {
            PrimaryButton("Record ${inr(value)}", Modifier.fillMaxWidth(), busy = busy, enabled = value > 0 && (!needsRef || reference.isNotBlank())) {
                busy = true
                error = null
                scope.launch {
                    try {
                        receipt = Sb.createPayment(shopId, orderId, round2(value), method, reference.trim(), notes.trim())
                        s.changed()
                    } catch (e: Exception) { error = e.message }
                    busy = false
                }
            }
        },
    ) {
        error?.let { item { ErrorBox(it) } }
        if (account != null) item {
            SBCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Shop owes", color = SB.Slate600, modifier = Modifier.weight(1f))
                    Text(inr(account.outstanding), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }

        item { SectionTitle("Against") }
        item {
            Column(Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White).border(1.dp, SB.Slate200, RoundedCornerShape(18.dp))) {
                Option("On account", "Not tied to an order", orderId == null) { orderId = null }
                unpaid.forEach { o ->
                    Option(o.orderNo, "${date(o.createdAt)} · ${inr(o.total - o.paid)} due of ${inr(o.total)}", orderId == o.id) { orderId = o.id }
                }
            }
        }

        item { SectionTitle("Payment") }
        item { SBTextField(amount, { t -> amount = t.filter { it.isDigit() || it == '.' } }, "Amount (₹)", keyboardType = KeyboardType.Decimal) }
        item {
            Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                METHODS.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (key, label) ->
                            val on = method == key
                            Text(
                                label, textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else SB.Slate700,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) SB.Brand600 else Color.White)
                                    .border(1.dp, if (on) SB.Brand600 else SB.Slate200, RoundedCornerShape(12.dp)).clickable { method = key }.padding(vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }
        if (method != "cash") item {
            SBTextField(reference, { reference = it }, if (needsRef) "Reference (required)" else "Reference", placeholder = when (method) { "upi" -> "UPI transaction ID"; "cheque" -> "Cheque number"; else -> "Bank reference" })
        }
        item { SBTextField(notes, { notes = it }, "Notes (optional)", singleLine = false, minLines = 2) }
    }
}

@Composable
private fun Option(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(20.dp).clip(CircleShape).border(2.dp, if (selected) SB.Brand600 else SB.Slate300, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(SB.Brand600))
        }
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, color = SB.Slate500, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Receipt(p: Payment) {
    val s = LocalHub.current
    SBScreen(
        title = "Payment recorded",
        onBack = s::back,
        footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton("Shop account", Modifier.weight(1f)) { s.replace(Route.Shop(p.shopId)) }
                PrimaryButton("Done", Modifier.weight(1f)) { s.back() }
            }
        },
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Outlined.CheckCircle, null, tint = SB.Brand600, modifier = Modifier.size(64.dp))
                Text(inr(p.amount), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 12.dp))
                Text("received from ${p.shopName}", color = SB.Slate600)
            }
        }
        item {
            SBCard {
                Column {
                    MoneyRow("Receipt", p.receiptNo, strong = true)
                    MoneyRow("Method", methodLabel(p.method))
                    p.reference?.let { MoneyRow("Reference", it) }
                    MoneyRow("Against", p.orderNo ?: "On account")
                    MoneyRow("Collected by", p.collectedByName, muted = true)
                    MoneyRow("Time", dateTime(p.collectedAt), muted = true)
                }
            }
        }
    }
}
