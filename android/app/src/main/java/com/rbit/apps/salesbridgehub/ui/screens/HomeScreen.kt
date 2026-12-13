package com.rbit.apps.salesbridgehub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rbit.apps.salesbridgehub.core.Badge
import com.rbit.apps.salesbridgehub.core.ChipsRow
import com.rbit.apps.salesbridgehub.core.GroupedRow
import com.rbit.apps.salesbridgehub.core.HeroCard
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.SBCard
import com.rbit.apps.salesbridgehub.core.SBScreen
import com.rbit.apps.salesbridgehub.core.SectionTitle
import com.rbit.apps.salesbridgehub.core.date
import com.rbit.apps.salesbridgehub.core.dayKey
import com.rbit.apps.salesbridgehub.core.inr
import com.rbit.apps.salesbridgehub.core.loadState
import com.rbit.apps.salesbridgehub.core.rememberLoad
import com.rbit.apps.salesbridgehub.data.Sb
import com.rbit.apps.salesbridgehub.ui.LocalHub
import com.rbit.apps.salesbridgehub.ui.Route
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun HomeScreen() {
    val s = LocalHub.current
    var period by rememberSaveable { mutableStateOf("month") }
    val today = LocalDate.now()
    val from = when (period) { "today" -> today; "week" -> today.minusDays(6); else -> today.withDayOfMonth(1) }
    val dash = rememberLoad(period, s.version) { Sb.dashboard(dayKey(from), dayKey(today)) }

    SBScreen(
        title = "Hi, ${s.user.name.substringBefore(' ')}",
        subtitle = s.settings.companyName,
        actions = {
            IconButton(onClick = { s.push(Route.Profile) }) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(SB.Brand50), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Person, "Profile", tint = SB.Brand700) }
            }
        },
        floating = {
            ExtendedFloatingActionButton(onClick = { s.push(Route.NewOrder()) }, containerColor = SB.Brand600, contentColor = Color.White, shape = CircleShape) {
                Icon(Icons.Filled.Add, null)
                Text("New order", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
            }
        },
    ) {
        item { ChipsRow(listOf("today" to "Today", "week" to "Last 7 days", "month" to "This month"), period) { period = it } }
        loadState(dash) { d ->
            item {
                HeroCard {
                    Text(if (s.manager) "Team sales" else "Your sales", color = SB.Brand100, fontSize = 14.sp)
                    Text(inr(d.kpis.revenue), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${d.kpis.orders} orders · avg ${inr(d.kpis.avgOrder.roundToInt().toDouble())}", color = SB.Brand100, fontSize = 12.sp)
                    if (d.daily.size > 1) {
                        val max = d.daily.maxOf { it.revenue }.coerceAtLeast(1.0)
                        Row(Modifier.padding(top = 16.dp).fillMaxWidth().height(64.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            d.daily.forEach { p ->
                                Box(
                                    Modifier.weight(1f).fillMaxHeight(((p.revenue / max).toFloat()).coerceAtLeast(0.05f))
                                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                        .background(Color.White.copy(alpha = if (p.revenue > 0) 0.85f else 0.3f)),
                                )
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Kpi("Collected", inr(d.kpis.collections), null, false, Modifier.weight(1f))
                        Kpi("Outstanding", inr(d.kpis.outstanding), if (d.kpis.overLimit > 0) "${d.kpis.overLimit} over credit limit" else null, d.kpis.overLimit > 0, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Kpi("Visits", "${d.kpis.visits}", "${d.kpis.productiveVisits} with orders", false, Modifier.weight(1f))
                        Kpi("Strike rate", "${(d.kpis.strikeRate * 100).roundToInt()}%", "${d.kpis.shopsVisited} shops visited", false, Modifier.weight(1f))
                    }
                }
            }
            if (d.kpis.pendingOrders > 0) item {
                SBCard(Modifier.padding(top = 12.dp), onClick = { s.goOrders(s.settings.statuses.firstOrNull()?.key) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${d.kpis.pendingOrders} orders waiting for confirmation", fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.ChevronRight, null, tint = SB.Slate400)
                    }
                }
            }

            if (s.manager && d.bySalesperson.isNotEmpty()) {
                item { SectionTitle("Team") }
                itemsIndexed(d.bySalesperson, key = { _, r -> "sp${r.id}" }) { i, r ->
                    GroupedRow(i, d.bySalesperson.size) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(30.dp).clip(CircleShape).background(SB.Slate100), contentAlignment = Alignment.Center) {
                                Text("${i + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SB.Slate600)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(r.name, fontWeight = FontWeight.SemiBold)
                                Text("${r.orders} orders · ${r.visits} visits · ${inr(r.collections)} collected", color = SB.Slate500, fontSize = 12.sp)
                            }
                            Text(inr(r.revenue), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (d.topProducts.isNotEmpty()) {
                item { SectionTitle("Top products") }
                val top = d.topProducts.take(5)
                itemsIndexed(top, key = { i, _ -> "tp$i" }) { i, p ->
                    GroupedRow(i, top.size) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("${p.quantity.roundToInt()} ${p.unit}", color = SB.Slate500, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 8.dp))
                            Text(inr(p.revenue), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.width(88.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                    }
                }
            }

            item { SectionTitle("Recent orders") }
            if (d.recentOrders.isEmpty()) item { SBCard { Text("No orders yet", color = SB.Slate500, fontSize = 14.sp) } }
            itemsIndexed(d.recentOrders, key = { _, o -> "ro${o.id}" }) { i, o ->
                val st = s.statusOf(o.status)
                GroupedRow(i, d.recentOrders.size, onClick = { s.push(Route.Order(o.id)) }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(o.shopName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${o.orderNo} · ${date(o.createdAt)}", color = SB.Slate500, fontSize = 12.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(inr(o.total), fontWeight = FontWeight.Bold)
                            Badge(st.label, st.tone)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Kpi(label: String, value: String, note: String?, warn: Boolean, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(Color.White).border(1.dp, SB.Slate200, RoundedCornerShape(18.dp)).padding(16.dp)) {
        Text(label, color = SB.Slate500, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        if (note != null) Text(note, color = if (warn) SB.Rose600 else SB.Slate500, fontSize = 12.sp)
    }
}
