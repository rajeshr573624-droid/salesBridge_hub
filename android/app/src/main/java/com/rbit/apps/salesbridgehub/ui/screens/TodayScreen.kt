package com.rbit.apps.salesbridgehub.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rbit.apps.salesbridgehub.core.Badge
import com.rbit.apps.salesbridgehub.core.EmptyState
import com.rbit.apps.salesbridgehub.core.ErrorBox
import com.rbit.apps.salesbridgehub.core.GeoLocation
import com.rbit.apps.salesbridgehub.core.HeroCard
import com.rbit.apps.salesbridgehub.core.PrimaryButton
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.SBCard
import com.rbit.apps.salesbridgehub.core.SBScreen
import com.rbit.apps.salesbridgehub.core.SBTextField
import com.rbit.apps.salesbridgehub.core.SectionTitle
import com.rbit.apps.salesbridgehub.core.date
import com.rbit.apps.salesbridgehub.core.daysSince
import com.rbit.apps.salesbridgehub.core.inr
import com.rbit.apps.salesbridgehub.core.loadState
import com.rbit.apps.salesbridgehub.core.rememberLoad
import com.rbit.apps.salesbridgehub.core.time
import com.rbit.apps.salesbridgehub.data.OUTCOMES
import com.rbit.apps.salesbridgehub.data.PlanShop
import com.rbit.apps.salesbridgehub.data.Sb
import com.rbit.apps.salesbridgehub.data.Visit
import com.rbit.apps.salesbridgehub.ui.LocalHub
import com.rbit.apps.salesbridgehub.ui.Route
import com.rbit.apps.salesbridgehub.ui.toast
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen() {
    val s = LocalHub.current
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val plan = rememberLoad(s.version) { Sb.plan() }
    val active = rememberLoad(s.version) { Sb.activeVisit() }
    var busyShop by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var checkout by remember { mutableStateOf<Visit?>(null) }
    var pendingCheckIn by remember { mutableStateOf<PlanShop?>(null) }

    fun doCheckIn(shop: PlanShop) {
        busyShop = shop.id
        error = null
        scope.launch {
            try {
                val (lat, lng) = GeoLocation.current(context)
                Sb.checkIn(shop.id, lat, lng)
                context.toast("Checked in at ${shop.name}")
                s.changed()
            } catch (e: Exception) { error = e.message }
            busyShop = null
        }
    }
    // Ask for location the first time; check in either way (the server decides if a location is required).
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        pendingCheckIn?.let(::doCheckIn)
        pendingCheckIn = null
    }
    fun checkIn(shop: PlanShop) {
        if (GeoLocation.granted(context)) doCheckIn(shop) else { pendingCheckIn = shop; permission.launch(GeoLocation.PERMISSIONS) }
    }

    val visit = active.data
    SBScreen(title = "Today's visits", subtitle = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMM"))) {
        error?.let { item { ErrorBox(it) } }

        if (visit != null) item {
            HeroCard(Modifier.padding(bottom = 16.dp)) {
                Text("CHECKED IN SINCE ${time(visit.checkInAt).uppercase()}", color = SB.Brand100, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp)
                Text(visit.shopName, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
                visit.shopCity?.let { Text(it, color = SB.Brand100, fontSize = 14.sp) }
                if (visit.orderCount > 0) Text("${visit.orderCount} order${if (visit.orderCount > 1) "s" else ""} · ${inr(visit.orderValue)}", color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroButton(Icons.Outlined.ShoppingBag, "Order", Modifier.weight(1f)) { s.push(Route.NewOrder(visit.shopId)) }
                    HeroButton(Icons.Outlined.AccountBalanceWallet, "Collect", Modifier.weight(1f)) { s.push(Route.Collect(visit.shopId)) }
                }
                Row(
                    Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(12.dp)).clickable { checkout = visit }.padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Check out", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        loadState(plan) { shops ->
            if (shops.isEmpty()) {
                item { EmptyState(Icons.Outlined.Route, "No route planned for today", "Shops on routes assigned to you for today appear here. Routes are set up in the web app.") }
                return@loadState
            }
            val done = shops.count { it.visitedToday }
            item {
                Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(SB.Slate200)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(done.toFloat() / shops.size).clip(CircleShape).background(SB.Brand600))
                    }
                    Text("$done/${shops.size} visited", color = SB.Slate600, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(start = 12.dp))
                }
            }
            shops.groupBy { it.routeName }.forEach { (route, list) ->
                item(key = "route-$route") { SectionTitle(route) }
                items(list, key = { it.id }) { shop ->
                    val here = visit?.shopId == shop.id
                    SBCard(Modifier.padding(bottom = 8.dp).let { if (here) it.border(BorderStroke(2.dp, SB.Brand500), RoundedCornerShape(18.dp)) else it }) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(shop.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).clickable { s.push(Route.Shop(shop.id)) })
                                    if (shop.visitedToday) Icon(Icons.Outlined.CheckCircle, "Visited", tint = SB.Brand600, modifier = Modifier.padding(start = 6.dp).size(16.dp))
                                }
                                Text(listOfNotNull(shop.ownerName, shop.address ?: shop.city).joinToString(" · "), color = SB.Slate500, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (shop.outstanding > 0) Badge("${inr(shop.outstanding)} due", "amber")
                                    val ago = daysSince(shop.lastVisitAt)
                                    Badge(when (ago) { null -> "Never visited"; 0L -> "Visited today"; 1L -> "Visited yesterday"; else -> "Visited $ago days ago" })
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (visit == null) {
                                    SmallButton(if (shop.visitedToday) "Visit again" else "Check in", primary = !shop.visitedToday, busy = busyShop == shop.id) { checkIn(shop) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    shop.ownerPhone?.let { phone -> RoundIcon(Icons.Outlined.Phone, "Call") { runCatching { uri.openUri("tel:" + phone.filterNot(Char::isWhitespace)) } } }
                                    if (shop.lat != null && shop.lng != null) RoundIcon(Icons.Outlined.Directions, "Directions") {
                                        runCatching { uri.openUri("https://www.google.com/maps/dir/?api=1&destination=${shop.lat},${shop.lng}") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    checkout?.let { v -> CheckoutSheet(v, onDismiss = { checkout = null }) { checkout = null; s.changed() } }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CheckoutSheet(visit: Visit, onDismiss: () -> Unit, onDone: () -> Unit) {
    val s = LocalHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var outcome by remember { mutableStateOf(if (visit.orderCount > 0) "order_placed" else "no_order") }
    var notes by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("Check out of ${visit.shopName}", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
            error?.let { ErrorBox(it) }
            Text("Outcome", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = SB.Slate700, modifier = Modifier.padding(bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                OUTCOMES.forEach { (key, label) ->
                    val on = outcome == key
                    Text(
                        label, color = if (on) Color.White else SB.Slate700, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(CircleShape).background(if (on) SB.Brand600 else Color.White).border(1.dp, if (on) SB.Brand600 else SB.Slate200, CircleShape).clickable { outcome = key }.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            SBTextField(notes, { notes = it }, if (s.settings.requireCheckoutNotes) "Notes (required)" else "Notes", placeholder = "What happened on this visit?", singleLine = false, minLines = 3)
            PrimaryButton("Check out", Modifier.fillMaxWidth(), busy = busy, icon = Icons.AutoMirrored.Outlined.Logout) {
                busy = true
                error = null
                scope.launch {
                    try {
                        val (lat, lng) = GeoLocation.current(context)
                        Sb.checkOut(visit.id, outcome, notes.trim(), lat, lng)
                        context.toast("Checked out")
                        onDone()
                    } catch (e: Exception) { error = e.message; busy = false }
                }
            }
        }
    }
}

@Composable
private fun HeroButton(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).clickable(onClick = onClick).padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = SB.Brand800, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = SB.Brand800, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SmallButton(label: String, primary: Boolean, busy: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(if (primary) SB.Brand600 else Color.White).border(1.dp, if (primary) SB.Brand600 else SB.Slate200, RoundedCornerShape(10.dp))
            .clickable(enabled = !busy, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (primary) Icon(Icons.AutoMirrored.Outlined.Login, null, tint = Color.White, modifier = Modifier.size(16.dp).padding(end = 2.dp))
        Text(if (busy) "…" else label, color = if (primary) Color.White else SB.Slate800, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(start = if (primary) 4.dp else 0.dp))
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(36.dp).clip(CircleShape).background(SB.Slate100).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = SB.Slate600, modifier = Modifier.size(18.dp))
    }
}
