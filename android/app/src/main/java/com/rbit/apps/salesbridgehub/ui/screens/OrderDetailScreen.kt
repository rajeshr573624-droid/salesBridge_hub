package com.rbit.apps.salesbridgehub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rbit.apps.salesbridgehub.core.Badge
import com.rbit.apps.salesbridgehub.core.ErrorBox
import com.rbit.apps.salesbridgehub.core.GroupedRow
import com.rbit.apps.salesbridgehub.core.Loading
import com.rbit.apps.salesbridgehub.core.MoneyRow
import com.rbit.apps.salesbridgehub.core.PrimaryButton
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.SBCard
import com.rbit.apps.salesbridgehub.core.SBScreen
import com.rbit.apps.salesbridgehub.core.SecondaryButton
import com.rbit.apps.salesbridgehub.core.SectionTitle
import com.rbit.apps.salesbridgehub.core.date
import com.rbit.apps.salesbridgehub.core.dateTime
import com.rbit.apps.salesbridgehub.core.inr
import com.rbit.apps.salesbridgehub.core.rememberLoad
import com.rbit.apps.salesbridgehub.data.OrderStatus
import com.rbit.apps.salesbridgehub.data.Sb
import com.rbit.apps.salesbridgehub.data.methodLabel
import com.rbit.apps.salesbridgehub.ui.LocalHub
import com.rbit.apps.salesbridgehub.ui.Route
import com.rbit.apps.salesbridgehub.ui.toast
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailScreen(id: Int) {
    val s = LocalHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val load = rememberLoad(id, s.version) { Sb.order(id) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    var confirmCancel by remember { mutableStateOf(false) }

    val o = load.data
    if (o == null) {
        SBScreen(title = "Order", onBack = s::back) { item { if (load.error != null) ErrorBox(load.error, load.reload) else Loading() } }
        return
    }
    val r = o.row
    val st = s.statusOf(r.status)
    val cancelled = st.kind == "cancelled"
    val due = if (cancelled) 0.0 else maxOf(0.0, r.total - r.paid)
    val first = s.settings.statuses.firstOrNull()?.key
    val cancelStatus = s.settings.statuses.firstOrNull { it.kind == "cancelled" }

    // Managers move an order to any other status; cancelling is blocked once it's delivered or has payments.
    val targets: List<OrderStatus> = if (!s.manager) emptyList() else s.settings.statuses.filter { t ->
        t.key != r.status && !(t.kind == "cancelled" && (st.kind == "done" || r.paid > 0))
    }
    // Salespeople may cancel their own unpaid orders while they're still in the first status, if the company allows it.
    val spCancel = !s.manager && s.settings.spCanCancelPending && r.salespersonId == s.user.id && r.status == first && r.paid == 0.0 && cancelStatus != null

    fun setStatus(target: OrderStatus) {
        busy = true
        error = null
        picking = false
        scope.launch {
            try { Sb.setStatus(r.id, target.key); context.toast("Marked ${target.label}"); s.changed() } catch (e: Exception) { error = e.message }
            busy = false
        }
    }

    SBScreen(
        title = r.orderNo,
        subtitle = dateTime(r.createdAt),
        onBack = s::back,
        footer = if (targets.isEmpty() && !spCancel && due <= 0.005) null else ({
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (targets.isNotEmpty()) SecondaryButton("Change status", Modifier.weight(1f), busy = busy, icon = Icons.Outlined.SwapHoriz) { picking = true }
                if (spCancel) SecondaryButton("Cancel order", Modifier.weight(1f), busy = busy, danger = true, icon = Icons.Outlined.Cancel) { confirmCancel = true }
                if (due > 0.005) PrimaryButton("Collect", Modifier.weight(1f), icon = Icons.Outlined.AccountBalanceWallet) { s.push(Route.Collect(r.shopId, r.id)) }
            }
        }),
    ) {
        error?.let { item { ErrorBox(it) } }
        item {
            SBCard(onClick = { s.push(Route.Shop(r.shopId)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.shopName, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        listOfNotNull(o.shopAddress ?: r.shopCity, o.shopPhone).joinToString(" · ").takeIf { it.isNotBlank() }?.let { Text(it, color = SB.Slate500, fontSize = 14.sp) }
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Badge(st.label, st.tone)
                            Badge(r.warehouseName)
                        }
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = SB.Slate400)
                }
            }
        }
        item {
            Column(Modifier.padding(top = 8.dp)) {
                if (s.manager) Text("By ${r.salespersonName}", color = SB.Slate500, fontSize = 12.sp)
                o.deliveredAt?.let { Text("Delivered ${dateTime(it)}", color = SB.Slate600, fontSize = 12.sp) }
                o.cancelledAt?.let { Text("Cancelled ${dateTime(it)}", color = SB.Rose700, fontSize = 12.sp) }
            }
        }

        item { SectionTitle("Items") }
        itemsIndexed(o.items) { i, line ->
            GroupedRow(i, o.items.size) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(line.productName, fontWeight = FontWeight.Medium)
                        Text("${line.quantity} ${line.unit} × ${inr(line.unitPrice)} · ${line.sku}", color = SB.Slate500, fontSize = 12.sp)
                    }
                    Text(inr(line.lineTotal), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item {
            SBCard(Modifier.padding(top = 12.dp)) {
                Column {
                    MoneyRow("Subtotal", inr(r.subtotal))
                    if (r.discount > 0) MoneyRow("Discount", "− ${inr(r.discount)}")
                    o.gst?.let { g ->
                        if (g.igst > 0) MoneyRow("IGST", inr(g.igst), muted = true)
                        if (g.cgst > 0) MoneyRow("CGST", inr(g.cgst), muted = true)
                        if (g.sgst > 0) MoneyRow("SGST", inr(g.sgst), muted = true)
                    }
                    HorizontalDivider(color = SB.Slate100, modifier = Modifier.padding(vertical = 4.dp))
                    MoneyRow("Total", inr(r.total), strong = true)
                    if (!cancelled) {
                        MoneyRow("Paid", inr(r.paid), muted = true)
                        if (due > 0.005) MoneyRow("Due", inr(due), strong = true, valueColor = SB.Amber700) else MoneyRow("Fully paid", "✓", valueColor = SB.Brand700)
                    }
                }
            }
        }
        o.notes?.let { n ->
            item { SectionTitle("Notes") }
            item { SBCard { Text(n, color = SB.Slate700, fontSize = 14.sp) } }
        }
        if (o.payments.isNotEmpty()) {
            item { SectionTitle("Payments") }
            itemsIndexed(o.payments, key = { _, p -> p.id }) { i, p ->
                GroupedRow(i, o.payments.size) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${p.receiptNo} · ${methodLabel(p.method)}", fontWeight = FontWeight.Medium)
                            Text("${date(p.collectedAt)} · ${p.collectedByName}" + (p.reference?.let { " · $it" } ?: ""), color = SB.Slate500, fontSize = 12.sp)
                        }
                        Text(inr(p.amount), fontWeight = FontWeight.SemiBold, color = SB.Brand700)
                    }
                }
            }
        }
    }

    if (picking) {
        ModalBottomSheet(onDismissRequest = { picking = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
            Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
                Text("Move ${r.orderNo} to", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                targets.forEach { t ->
                    val fg = SB.tone(t.tone).second
                    Row(Modifier.fillMaxWidth().clickable { setStatus(t) }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(fg))
                        Text(t.label, fontWeight = FontWeight.Medium, color = if (t.kind == "cancelled") SB.Rose700 else SB.Slate900, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        }
    }
    if (confirmCancel && cancelStatus != null) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text("Cancel ${r.orderNo}?") },
            text = { Text("The stock goes back to ${r.warehouseName}.") },
            confirmButton = { TextButton(onClick = { confirmCancel = false; setStatus(cancelStatus) }) { Text("Cancel order", color = SB.Rose700) } },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Keep it") } },
            containerColor = Color.White,
        )
    }
}
