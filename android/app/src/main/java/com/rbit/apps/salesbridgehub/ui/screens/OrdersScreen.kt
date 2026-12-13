package com.rbit.apps.salesbridgehub.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rbit.apps.salesbridgehub.core.Badge
import com.rbit.apps.salesbridgehub.core.ChipsRow
import com.rbit.apps.salesbridgehub.core.EmptyState
import com.rbit.apps.salesbridgehub.core.GroupedRow
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.SBScreen
import com.rbit.apps.salesbridgehub.core.SearchField
import com.rbit.apps.salesbridgehub.core.date
import com.rbit.apps.salesbridgehub.core.inr
import com.rbit.apps.salesbridgehub.core.loadState
import com.rbit.apps.salesbridgehub.core.rememberLoad
import com.rbit.apps.salesbridgehub.data.OrderRow
import com.rbit.apps.salesbridgehub.data.Sb
import com.rbit.apps.salesbridgehub.ui.HubSession
import com.rbit.apps.salesbridgehub.ui.LocalHub
import com.rbit.apps.salesbridgehub.ui.Route
import kotlinx.coroutines.delay

@Composable
fun OrdersScreen() {
    val s = LocalHub.current
    var q by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(q) { delay(350); query = q.trim() }
    val status = s.ordersFilter
    val orders = rememberLoad(status, query, s.version) { Sb.orders(status = status.takeIf { it != "all" }, q = query.ifEmpty { null }) }

    SBScreen(
        title = "Orders",
        floating = {
            FloatingActionButton(onClick = { s.push(Route.NewOrder()) }, containerColor = SB.Brand600, contentColor = Color.White, shape = CircleShape) { Icon(Icons.Filled.Add, "New order") }
        },
    ) {
        item { SearchField(q, { q = it }, "Search order no. or shop") }
        item { Spacer(Modifier.height(12.dp)) }
        item { ChipsRow(listOf("all" to "All") + s.settings.statuses.map { it.key to it.label }, status) { s.ordersFilter = it } }
        loadState(orders) { list ->
            if (list.isEmpty()) item { EmptyState(Icons.AutoMirrored.Outlined.ReceiptLong, "No orders found", if (query.isNotEmpty()) "Try another search." else null) }
            itemsIndexed(list, key = { _, o -> o.id }) { i, o ->
                GroupedRow(i, list.size, onClick = { s.push(Route.Order(o.id)) }) { OrderListRow(s, o) }
            }
        }
    }
}

/** One order in a list: shop, number and date on the left; total, due and status on the right. */
@Composable
fun OrderListRow(s: HubSession, o: OrderRow, showShop: Boolean = true) {
    val st = s.statusOf(o.status)
    val cancelled = st.kind == "cancelled"
    val due = if (cancelled) 0.0 else maxOf(0.0, o.total - o.paid)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            if (showShop) Text(o.shopName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(o.orderNo, fontWeight = if (showShop) FontWeight.Normal else FontWeight.SemiBold, color = if (showShop) SB.Slate500 else SB.Slate900, fontSize = if (showShop) 12.sp else 14.sp)
                Spacer(Modifier.width(6.dp))
                Badge(st.label, st.tone)
            }
            Text(date(o.createdAt) + if (s.manager) " · ${o.salespersonName}" else "", color = SB.Slate500, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(inr(o.total), fontWeight = FontWeight.Bold, color = if (cancelled) SB.Slate400 else SB.Slate900, textDecoration = if (cancelled) TextDecoration.LineThrough else null)
            if (!cancelled) Text(if (due > 0.005) "${inr(due)} due" else "Paid", fontSize = 12.sp, color = if (due > 0.005) SB.Amber700 else SB.Brand700)
        }
    }
}
