package com.rbit.apps.salesbridgehub.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rbit.apps.salesbridgehub.core.ChipsRow
import com.rbit.apps.salesbridgehub.core.EmptyState
import com.rbit.apps.salesbridgehub.core.ErrorBox
import com.rbit.apps.salesbridgehub.core.GroupedRow
import com.rbit.apps.salesbridgehub.core.ListDivider
import com.rbit.apps.salesbridgehub.core.Loading
import com.rbit.apps.salesbridgehub.core.MoneyRow
import com.rbit.apps.salesbridgehub.core.Notice
import com.rbit.apps.salesbridgehub.core.PrimaryButton
import com.rbit.apps.salesbridgehub.core.QtyStepper
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.SBCard
import com.rbit.apps.salesbridgehub.core.SBScreen
import com.rbit.apps.salesbridgehub.core.SBTextField
import com.rbit.apps.salesbridgehub.core.SearchField
import com.rbit.apps.salesbridgehub.core.SectionTitle
import com.rbit.apps.salesbridgehub.core.inr
import com.rbit.apps.salesbridgehub.core.rememberLoad
import com.rbit.apps.salesbridgehub.core.round2
import com.rbit.apps.salesbridgehub.data.NewOrderLine
import com.rbit.apps.salesbridgehub.data.ShopOption
import com.rbit.apps.salesbridgehub.data.Sb
import com.rbit.apps.salesbridgehub.data.priceFor
import com.rbit.apps.salesbridgehub.ui.LocalHub
import com.rbit.apps.salesbridgehub.ui.Route
import com.rbit.apps.salesbridgehub.ui.toast
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewOrderScreen(initialShopId: Int?) {
    val s = LocalHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val options = rememberLoad { Sb.options() }
    var shopId by remember { mutableStateOf(initialShopId) }
    var warehouseId by remember { mutableStateOf<Int?>(null) }
    val qty = remember { mutableStateMapOf<Int, Int>() }
    var q by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var overrideCredit by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val opts = options.data
    LaunchedEffect(opts) { if (opts != null && warehouseId == null) warehouseId = opts.warehouses.firstOrNull()?.first }
    LaunchedEffect(opts) { if (opts != null && shopId == null) picking = true }
    val stock = rememberLoad(warehouseId) { warehouseId?.let { Sb.stock(it) } ?: emptyMap() }

    if (opts == null) {
        SBScreen(title = "New order", onBack = s::back) { item { if (options.error != null) ErrorBox(options.error, options.reload) else Loading() } }
        return
    }

    val shop = opts.shops.firstOrNull { it.id == shopId }
    val levels = s.settings.priceLevels
    val chosen = opts.products.filter { (qty[it.id] ?: 0) > 0 }
    val subtotal = round2(chosen.sumOf { priceFor(it, shop, levels) * (qty[it.id] ?: 0) })
    val discount = (discountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val maxDiscount = if (s.manager) subtotal else round2(subtotal * s.settings.spMaxDiscountPct / 100)
    val tax = if (s.settings.gstEnabled && !s.settings.pricesIncludeGst) {
        val share = if (subtotal > 0) 1 - discount / subtotal else 1.0
        round2(chosen.sumOf { priceFor(it, shop, levels) * (qty[it.id] ?: 0) * share * (it.gstRate ?: 0.0) / 100 })
    } else 0.0
    val total = round2(subtotal - discount + tax)
    val mode = s.settings.creditLimitMode
    val overLimit = shop != null && mode != "off" && shop.creditLimit > 0 && shop.outstanding + total > shop.creditLimit
    val items = opts.products.filter { p -> q.isBlank() || listOf(p.name, p.sku, p.category ?: "").any { it.contains(q.trim(), ignoreCase = true) } }

    fun place() {
        val sid = shopId ?: return
        val wid = warehouseId ?: return
        busy = true
        error = null
        scope.launch {
            try {
                val o = Sb.createOrder(sid, wid, chosen.map { NewOrderLine(it.id, qty[it.id] ?: 0) }, discount, notes.trim(), overrideCredit)
                context.toast("Order ${o.row.orderNo} placed")
                s.changed()
                s.replace(Route.Order(o.row.id))
            } catch (e: Exception) { error = e.message; busy = false }
        }
    }

    SBScreen(
        title = "New order",
        subtitle = shop?.name,
        onBack = s::back,
        footer = {
            PrimaryButton(
                if (chosen.isEmpty()) "Add products" else "Place order · ${inr(total)}", Modifier.fillMaxWidth(), busy = busy,
                enabled = shop != null && warehouseId != null && chosen.isNotEmpty() && discount <= maxDiscount + 0.001 && !(overLimit && mode == "block" && !(s.manager && overrideCredit)),
            ) { place() }
        },
    ) {
        error?.let { item { ErrorBox(it) } }
        item {
            SBCard(onClick = { picking = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Storefront, null, tint = SB.Brand700)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        if (shop == null) Text("Choose a shop", fontWeight = FontWeight.SemiBold, color = SB.Brand700)
                        else {
                            Text(shop.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                listOfNotNull(shop.city, if (shop.outstanding > 0) "${inr(shop.outstanding)} due" else null, if (shop.creditLimit > 0) "limit ${inr(shop.creditLimit)}" else null,
                                    shop.priceLevel?.let { lv -> levels.firstOrNull { it.first == lv }?.second }).joinToString(" · "),
                                color = SB.Slate500, fontSize = 12.sp,
                            )
                        }
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = SB.Slate400)
                }
            }
        }
        if (opts.warehouses.size > 1) {
            item { SectionTitle("Ship from") }
            item { ChipsRow(opts.warehouses, warehouseId ?: -1) { warehouseId = it; qty.clear() } }
        }

        item { SectionTitle("Products", action = { if (chosen.isNotEmpty()) Text("${chosen.size} added", color = SB.Brand700, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }) }
        item { SearchField(q, { q = it }, "Search products") }
        item { Spacer(Modifier.height(8.dp)) }
        if (items.isEmpty()) item { EmptyState(Icons.Outlined.Inventory2, "No products found") }
        itemsIndexed(items, key = { _, p -> p.id }) { i, p ->
            val have = stock.data?.get(p.id)
            val n = qty[p.id] ?: 0
            GroupedRow(i, items.size) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(p.name, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${inr(priceFor(p, shop, levels))} / ${p.unit} · " + when { have == null -> "…"; have <= 0 -> "Out of stock"; else -> "$have in stock" },
                            color = if (have != null && have <= 0) SB.Rose600 else SB.Slate500, fontSize = 12.sp,
                        )
                    }
                    if (have != null && have <= 0 && n == 0) Text("—", color = SB.Slate400)
                    else QtyStepper(n, { v -> if (v <= 0) qty.remove(p.id) else qty[p.id] = v }, max = have)
                }
            }
        }

        if (chosen.isNotEmpty()) {
            item { SectionTitle("Summary") }
            item {
                SBCard {
                    Column {
                        MoneyRow("Subtotal", inr(subtotal))
                        SBTextField(
                            discountText, { t -> discountText = t.filter { it.isDigit() || it == '.' } }, "Discount (₹)", Modifier.padding(top = 8.dp),
                            placeholder = if (s.manager) "0" else "Up to ${inr(maxDiscount)} (${s.settings.spMaxDiscountPct.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }}%)",
                            keyboardType = KeyboardType.Decimal,
                        )
                        if (discount > maxDiscount + 0.001) Text("Over your discount limit of ${inr(maxDiscount)}. Ask a manager for a bigger discount.", color = SB.Rose700, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                        if (discount > 0) MoneyRow("Discount", "− ${inr(discount)}")
                        if (tax > 0) MoneyRow("GST (estimated)", inr(tax), muted = true)
                        HorizontalDivider(color = SB.Slate100, modifier = Modifier.padding(vertical = 4.dp))
                        MoneyRow(if (tax > 0) "Estimated total" else "Total", inr(total), strong = true)
                        if (s.settings.gstEnabled && s.settings.pricesIncludeGst) Text("Prices include GST.", color = SB.Slate500, fontSize = 12.sp)
                    }
                }
            }
            if (overLimit && shop != null) item {
                Column(Modifier.padding(top = 12.dp)) {
                    Notice(
                        "Over credit limit: ${shop.name} owes ${inr(shop.outstanding)} and this order takes it to ${inr(shop.outstanding + total)}, over the limit of ${inr(shop.creditLimit)}." +
                            when { mode == "warn" -> ""; s.manager -> ""; else -> " Collect a payment first or ask a manager to place it." },
                        color = if (mode == "block") SB.Rose800 else SB.Amber800, background = if (mode == "block") SB.Rose50 else SB.Amber50,
                    )
                    if (mode == "block" && s.manager) Row(Modifier.clickable { overrideCredit = !overrideCredit }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(overrideCredit, { overrideCredit = it }, colors = CheckboxDefaults.colors(checkedColor = SB.Brand600))
                        Text("Override the credit limit for this order", fontSize = 14.sp)
                    }
                }
            }
            item { Column(Modifier.padding(top = 12.dp)) { SBTextField(notes, { notes = it }, "Notes (optional)", singleLine = false, minLines = 2) } }
        }
    }

    if (picking) ShopPicker(opts.shops, onDismiss = { picking = false }) { picked ->
        if (picked.id != shopId) { shopId = picked.id; overrideCredit = false }
        picking = false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopPicker(shops: List<ShopOption>, onDismiss: () -> Unit, onPick: (ShopOption) -> Unit) {
    var q by remember { mutableStateOf("") }
    val list = shops.filter { q.isBlank() || it.name.contains(q.trim(), true) || (it.city ?: "").contains(q.trim(), true) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            Text("Choose a shop", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { SearchField(q, { q = it }, "Search shops") }
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                if (list.isEmpty()) item { Text("No shops found", color = SB.Slate500, modifier = Modifier.padding(16.dp)) }
                items(list, key = { it.id }) { shop ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(shop) }) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(shop.name, fontWeight = FontWeight.Medium)
                                shop.city?.let { Text(it, color = SB.Slate500, fontSize = 12.sp) }
                            }
                            if (shop.outstanding > 0) Text("${inr(shop.outstanding)} due", color = if (shop.creditLimit > 0 && shop.outstanding > shop.creditLimit) SB.Rose600 else SB.Amber700, fontSize = 12.sp)
                        }
                        ListDivider()
                    }
                }
            }
        }
    }
}
