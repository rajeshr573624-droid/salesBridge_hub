package com.rbit.apps.salesbridgehub.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rbit.apps.salesbridgehub.core.ChipsRow
import com.rbit.apps.salesbridgehub.core.EmptyState
import com.rbit.apps.salesbridgehub.core.GroupedRow
import com.rbit.apps.salesbridgehub.core.HeroCard
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.SBScreen
import com.rbit.apps.salesbridgehub.core.SearchField
import com.rbit.apps.salesbridgehub.core.date
import com.rbit.apps.salesbridgehub.core.daysSince
import com.rbit.apps.salesbridgehub.core.inr
import com.rbit.apps.salesbridgehub.core.loadState
import com.rbit.apps.salesbridgehub.core.plural
import com.rbit.apps.salesbridgehub.core.rememberLoad
import com.rbit.apps.salesbridgehub.data.Sb
import com.rbit.apps.salesbridgehub.ui.LocalHub
import com.rbit.apps.salesbridgehub.ui.Route

@Composable
fun CollectionsScreen() {
    val s = LocalHub.current
    val rows = rememberLoad(s.version) { Sb.outstanding() }
    var filter by rememberSaveable { mutableStateOf("due") }
    var q by rememberSaveable { mutableStateOf("") }

    SBScreen(title = "Collections") {
        loadState(rows) { all ->
            val dueShops = all.filter { it.outstanding > 0.005 }
            val over = all.filter { it.creditLimit > 0 && it.outstanding > it.creditLimit }
            item {
                HeroCard(Modifier.padding(bottom = 16.dp)) {
                    Text("Total outstanding", color = SB.Brand100, fontSize = 14.sp)
                    Text(inr(dueShops.sumOf { it.outstanding }), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${plural(dueShops.size, "shop")} with dues" + if (over.isNotEmpty()) " · ${over.size} over credit limit" else "", color = SB.Brand100, fontSize = 12.sp)
                }
            }
            item { SearchField(q, { q = it }, "Search shops") }
            item { Spacer(Modifier.height(12.dp)) }
            item { ChipsRow(listOf("due" to "Has dues", "over" to "Over limit", "all" to "All shops"), filter) { filter = it } }
            val base = when (filter) { "due" -> dueShops; "over" -> over; else -> all }
            val list = base.filter { r -> q.isBlank() || listOfNotNull(r.name, r.city, r.ownerName).any { it.contains(q.trim(), true) } }
            if (list.isEmpty()) item { EmptyState(Icons.Outlined.AccountBalanceWallet, if (filter == "due" && q.isBlank()) "No dues — all shops are paid up" else "No shops found") }
            itemsIndexed(list, key = { _, r -> r.id }) { i, r ->
                val overLimit = r.creditLimit > 0 && r.outstanding > r.creditLimit
                val oldest = daysSince(r.oldestUnpaidAt)
                GroupedRow(i, list.size, onClick = { s.push(Route.Shop(r.id)) }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(r.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(r.city, if (s.manager) r.salespersonName else r.routeName).joinToString(" · ").ifEmpty { "—" },
                                color = SB.Slate500, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                when {
                                    r.outstanding <= 0.005 -> r.lastPaymentAt?.let { "Last paid ${date(it)}" } ?: "No dues"
                                    oldest != null -> "Oldest unpaid ${if (oldest == 0L) "today" else "$oldest days ago"}"
                                    else -> "On account"
                                },
                                color = if (oldest != null && oldest > 30) SB.Rose600 else SB.Slate500, fontSize = 12.sp,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(inr(r.outstanding), fontWeight = FontWeight.Bold, color = if (overLimit) SB.Rose700 else if (r.outstanding > 0.005) SB.Slate900 else SB.Slate400)
                            if (r.creditLimit > 0) Text("of ${inr(r.creditLimit)}", color = if (overLimit) SB.Rose600 else SB.Slate500, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
