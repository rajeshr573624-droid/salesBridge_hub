package com.rbit.apps.salesbridgehub.data

import com.rbit.apps.salesbridgehub.core.Api
import com.rbit.apps.salesbridgehub.core.bool
import com.rbit.apps.salesbridgehub.core.int
import com.rbit.apps.salesbridgehub.core.intOrNull
import com.rbit.apps.salesbridgehub.core.mapObjects
import com.rbit.apps.salesbridgehub.core.num
import com.rbit.apps.salesbridgehub.core.numOrNull
import com.rbit.apps.salesbridgehub.core.str
import com.rbit.apps.salesbridgehub.core.strOrNull
import org.json.JSONArray
import org.json.JSONObject

// The SalesBridge REST API, as the web app uses it. The server checks every call against the
// signed-in employee's role; salespeople only see their own routes, shops, orders and collections.

data class User(val id: Int, val name: String, val email: String, val phone: String?, val role: String, val employeeCode: String?, val territory: String?) {
    val isManager get() = role == "admin" || role == "manager"
    val roleLabel get() = when (role) { "admin" -> "Admin"; "manager" -> "Manager"; else -> "Salesperson" }
}

data class OrderStatus(val key: String, val label: String, val tone: String, val kind: String) // open | confirmed | done | cancelled

data class Settings(
    val companyName: String, val companyPhone: String,
    val statuses: List<OrderStatus>,
    val creditLimitMode: String, val spMaxDiscountPct: Double, val spCanCancelPending: Boolean,
    val requireReference: Boolean, val requireLocation: Boolean, val requireCheckoutNotes: Boolean,
    val gstEnabled: Boolean, val pricesIncludeGst: Boolean,
    val priceLevels: List<Pair<String, String>>,
)

data class ShopOption(val id: Int, val name: String, val city: String?, val routeId: Int?, val outstanding: Double, val creditLimit: Double, val priceLevel: String?)
data class ProductOption(val id: Int, val sku: String, val name: String, val unit: String, val price: Double, val prices: Map<String, Double>, val category: String?, val gstRate: Double?)
data class Options(val shops: List<ShopOption>, val products: List<ProductOption>, val warehouses: List<Pair<Int, String>>)

/** The price a shop pays, as the server works it out: its price level's price if set, else the list price. */
fun priceFor(p: ProductOption, shop: ShopOption?, levels: List<Pair<String, String>>): Double {
    val level = shop?.priceLevel ?: return p.price
    return if (levels.any { it.first == level }) p.prices[level] ?: p.price else p.price
}

data class Kpis(
    val revenue: Double, val orders: Int, val avgOrder: Double, val collections: Double, val outstanding: Double, val overLimit: Int,
    val pendingOrders: Int, val visits: Int, val productiveVisits: Int, val shopsVisited: Int, val strikeRate: Double,
)
data class DayPoint(val day: String, val revenue: Double)
data class SalespersonRow(val id: Int, val name: String, val orders: Int, val revenue: Double, val collections: Double, val visits: Int)
data class TopProduct(val name: String, val unit: String, val quantity: Double, val revenue: Double)
data class Dashboard(val kpis: Kpis, val daily: List<DayPoint>, val bySalesperson: List<SalespersonRow>, val topProducts: List<TopProduct>, val recentOrders: List<OrderRow>)

data class PlanShop(
    val id: Int, val name: String, val city: String?, val address: String?, val ownerName: String?, val ownerPhone: String?,
    val lat: Double?, val lng: Double?, val routeName: String, val outstanding: Double, val lastVisitAt: String?, val visitedToday: Boolean,
)
data class Visit(val id: Int, val shopId: Int, val shopName: String, val shopCity: String?, val checkInAt: String, val orderCount: Int, val orderValue: Double)
val OUTCOMES = listOf("order_placed" to "Order placed", "payment_collected" to "Payment collected", "no_order" to "No order", "shop_closed" to "Shop closed", "follow_up" to "Follow up")

data class OrderRow(
    val id: Int, val orderNo: String, val shopId: Int, val shopName: String, val shopCity: String?, val salespersonId: Int, val salespersonName: String,
    val warehouseName: String, val status: String, val subtotal: Double, val discount: Double, val total: Double, val paid: Double, val itemCount: Int, val createdAt: String,
)
data class OrderItem(val productName: String, val sku: String, val unit: String, val quantity: Int, val unitPrice: Double, val lineTotal: Double)
data class Gst(val cgst: Double, val sgst: Double, val igst: Double)
data class OrderDetail(
    val row: OrderRow, val items: List<OrderItem>, val gst: Gst?, val notes: String?, val shopAddress: String?, val shopPhone: String?,
    val deliveredAt: String?, val cancelledAt: String?, val payments: List<Payment>,
)
data class Payment(
    val id: Int, val receiptNo: String, val shopId: Int, val shopName: String, val orderId: Int?, val orderNo: String?,
    val amount: Double, val method: String, val reference: String?, val collectedByName: String, val collectedAt: String,
)
data class OutstandingRow(
    val id: Int, val name: String, val city: String?, val ownerName: String?, val ownerPhone: String?, val creditLimit: Double,
    val routeName: String?, val salespersonName: String?, val billed: Double, val paid: Double, val outstanding: Double,
    val lastPaymentAt: String?, val oldestUnpaidAt: String?,
)
val METHODS = listOf("cash" to "Cash", "upi" to "UPI", "cheque" to "Cheque", "bank_transfer" to "Bank transfer")
fun methodLabel(key: String) = METHODS.firstOrNull { it.first == key }?.second ?: key

data class NewOrderLine(val productId: Int, val quantity: Int)

object Sb {
    suspend fun me(): User = Api.obj("/api/auth/me").let {
        User(it.int("id"), it.str("name"), it.str("email"), it.strOrNull("phone"), it.str("role"), it.strOrNull("employee_code"), it.strOrNull("territory"))
    }

    suspend fun settings(): Settings = Api.obj("/api/settings").let { j ->
        val company = j.optJSONObject("company") ?: JSONObject()
        val orderRules = j.optJSONObject("order_rules") ?: JSONObject()
        val visitRules = j.optJSONObject("visit_rules") ?: JSONObject()
        val taxRules = j.optJSONObject("tax_rules") ?: JSONObject()
        Settings(
            companyName = company.str("name"), companyPhone = company.str("phone"),
            statuses = j.optJSONArray("order_statuses").mapObjects { OrderStatus(it.str("key"), it.str("label"), it.str("tone"), it.str("kind")) },
            creditLimitMode = orderRules.str("credit_limit_mode").ifEmpty { "block" },
            spMaxDiscountPct = orderRules.num("sp_max_discount_pct"),
            spCanCancelPending = orderRules.bool("sp_can_cancel_pending"),
            requireReference = j.optJSONObject("payment_rules")?.bool("require_reference") ?: false,
            requireLocation = visitRules.bool("require_location"),
            requireCheckoutNotes = visitRules.bool("require_checkout_notes"),
            gstEnabled = taxRules.bool("gst_enabled"),
            pricesIncludeGst = taxRules.bool("prices_include_gst"),
            priceLevels = j.optJSONArray("price_levels").mapObjects { it.str("key") to it.str("label") },
        )
    }

    suspend fun options(): Options = Api.obj("/api/options").let { j ->
        Options(
            shops = j.optJSONArray("shops").mapObjects {
                ShopOption(it.int("id"), it.str("name"), it.strOrNull("city"), it.intOrNull("route_id"), it.num("outstanding"), it.num("credit_limit"), it.strOrNull("price_level"))
            },
            products = j.optJSONArray("products").mapObjects { p ->
                val prices = p.optJSONObject("prices")?.let { o -> o.keys().asSequence().associateWith { k -> o.optDouble(k) }.filterValues { !it.isNaN() } } ?: emptyMap()
                ProductOption(p.int("id"), p.str("sku"), p.str("name"), p.str("unit"), p.num("price"), prices, p.strOrNull("category"), p.numOrNull("gst_rate"))
            },
            warehouses = j.optJSONArray("warehouses").mapObjects { it.int("id") to it.str("name") },
        )
    }

    /** Units in stock per product in one warehouse. */
    suspend fun stock(warehouseId: Int): Map<Int, Int> =
        Api.arr("/api/stock", mapOf("warehouse_id" to warehouseId)).mapObjects { it.int("product_id") to it.int("quantity") }.toMap()

    suspend fun dashboard(from: String, to: String): Dashboard = Api.obj("/api/dashboard", mapOf("from" to from, "to" to to)).let { j ->
        val k = j.optJSONObject("kpis") ?: JSONObject()
        Dashboard(
            kpis = Kpis(
                k.num("revenue"), k.int("orders"), k.num("avg_order"), k.num("collections"), k.num("outstanding"), k.int("over_limit"),
                k.int("pending_orders"), k.int("visits"), k.int("productive_visits"), k.int("shops_visited"), k.num("strike_rate"),
            ),
            daily = j.optJSONArray("daily").mapObjects { DayPoint(it.str("day"), it.num("revenue")) },
            bySalesperson = j.optJSONArray("bySalesperson").mapObjects { SalespersonRow(it.int("id"), it.str("name"), it.int("orders"), it.num("revenue"), it.num("collections"), it.int("visits")) },
            topProducts = j.optJSONArray("topProducts").mapObjects { TopProduct(it.str("name"), it.str("unit"), it.num("quantity"), it.num("revenue")) },
            recentOrders = j.optJSONArray("recentOrders").mapObjects(::orderRow),
        )
    }

    suspend fun plan(): List<PlanShop> = Api.arr("/api/visits/plan").mapObjects {
        PlanShop(
            it.int("id"), it.str("name"), it.strOrNull("city"), it.strOrNull("address"), it.strOrNull("owner_name"), it.strOrNull("owner_phone"),
            it.numOrNull("lat"), it.numOrNull("lng"), it.str("route_name"), it.num("outstanding"), it.strOrNull("last_visit_at"), it.bool("visited_today"),
        )
    }

    suspend fun activeVisit(): Visit? = (Api.get("/api/visits/active") as? JSONObject)?.takeIf { it.has("id") }?.let(::visit)

    suspend fun checkIn(shopId: Int, lat: Double?, lng: Double?): Visit =
        visit(Api.post("/api/visits/checkin", JSONObject().put("shop_id", shopId).put("lat", lat ?: JSONObject.NULL).put("lng", lng ?: JSONObject.NULL)) as JSONObject)

    suspend fun checkOut(id: Int, outcome: String, notes: String, lat: Double?, lng: Double?) {
        Api.post("/api/visits/$id/checkout", JSONObject().put("outcome", outcome).put("notes", notes).put("lat", lat ?: JSONObject.NULL).put("lng", lng ?: JSONObject.NULL))
    }

    suspend fun orders(status: String? = null, q: String? = null, shopId: Int? = null): List<OrderRow> =
        Api.arr("/api/orders", mapOf("status" to status, "q" to q, "shop_id" to shopId)).mapObjects(::orderRow)

    suspend fun order(id: Int): OrderDetail = orderDetail(Api.obj("/api/orders/$id"))

    suspend fun createOrder(shopId: Int, warehouseId: Int, lines: List<NewOrderLine>, discount: Double, notes: String, overrideCredit: Boolean): OrderDetail {
        val items = JSONArray().apply { lines.forEach { put(JSONObject().put("product_id", it.productId).put("quantity", it.quantity)) } }
        val body = JSONObject().put("shop_id", shopId).put("warehouse_id", warehouseId).put("items", items)
            .put("discount", discount).put("notes", notes).put("override_credit", overrideCredit)
        return orderDetail(Api.post("/api/orders", body) as JSONObject)
    }

    suspend fun setStatus(id: Int, status: String): OrderDetail = orderDetail(Api.put("/api/orders/$id/status", JSONObject().put("status", status)) as JSONObject)

    suspend fun outstanding(): List<OutstandingRow> = Api.arr("/api/outstanding").mapObjects {
        OutstandingRow(
            it.int("id"), it.str("name"), it.strOrNull("city"), it.strOrNull("owner_name"), it.strOrNull("owner_phone"), it.num("credit_limit"),
            it.strOrNull("route_name"), it.strOrNull("salesperson_name"), it.num("billed"), it.num("paid"), it.num("outstanding"),
            it.strOrNull("last_payment_at"), it.strOrNull("oldest_unpaid_at"),
        )
    }

    suspend fun payments(shopId: Int? = null): List<Payment> = Api.arr("/api/payments", mapOf("shop_id" to shopId)).mapObjects(::payment)

    suspend fun createPayment(shopId: Int, orderId: Int?, amount: Double, method: String, reference: String, notes: String): Payment {
        val body = JSONObject().put("shop_id", shopId).put("order_id", orderId ?: JSONObject.NULL).put("amount", amount)
            .put("method", method).put("reference", reference).put("notes", notes)
        return payment(Api.post("/api/payments", body) as JSONObject)
    }

    private fun visit(j: JSONObject) = Visit(j.int("id"), j.int("shop_id"), j.str("shop_name"), j.strOrNull("shop_city"), j.str("check_in_at"), j.int("order_count"), j.num("order_value"))

    private fun orderRow(j: JSONObject) = OrderRow(
        j.int("id"), j.str("order_no"), j.int("shop_id"), j.str("shop_name"), j.strOrNull("shop_city"), j.int("salesperson_id"), j.str("salesperson_name"),
        j.str("warehouse_name"), j.str("status"), j.num("subtotal"), j.num("discount"), j.num("total"), j.num("paid"), j.int("item_count"), j.str("created_at"),
    )

    private fun payment(j: JSONObject) = Payment(
        j.int("id"), j.str("receipt_no"), j.int("shop_id"), j.str("shop_name"), j.intOrNull("order_id"), j.strOrNull("order_no"),
        j.num("amount"), j.str("method"), j.strOrNull("reference"), j.str("collected_by_name"), j.str("collected_at"),
    )

    private fun orderDetail(j: JSONObject) = OrderDetail(
        row = orderRow(j),
        items = j.optJSONArray("items").mapObjects { OrderItem(it.str("product_name"), it.str("sku"), it.str("unit"), it.int("quantity"), it.num("unit_price"), it.num("line_total")) },
        gst = j.optJSONObject("gst")?.let { Gst(it.num("cgst"), it.num("sgst"), it.num("igst")) },
        notes = j.strOrNull("notes"), shopAddress = j.strOrNull("shop_address"), shopPhone = j.strOrNull("shop_phone"),
        deliveredAt = j.strOrNull("delivered_at"), cancelledAt = j.strOrNull("cancelled_at"),
        payments = j.optJSONArray("payments").mapObjects(::payment),
    )
}
