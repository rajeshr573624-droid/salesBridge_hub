import Foundation

// The SalesBridge REST API, as the web app uses it. The server checks every call against the
// signed-in employee's role; salespeople only see their own routes, shops, orders and collections.

struct User {
    let id: Int
    let name: String
    let email: String
    let phone: String?
    let role: String
    let employeeCode: String?
    let territory: String?

    var isManager: Bool { role == "admin" || role == "manager" }
    var roleLabel: String { role == "admin" ? "Admin" : role == "manager" ? "Manager" : "Salesperson" }
}

struct OrderStatus: Hashable {
    let key: String
    let label: String
    let tone: String
    /// open | confirmed | done | cancelled
    let kind: String
}

struct Settings {
    let companyName: String
    let companyPhone: String
    let statuses: [OrderStatus]
    /// off | warn | block
    let creditLimitMode: String
    let spMaxDiscountPct: Double
    let spCanCancelPending: Bool
    let requireReference: Bool
    let requireLocation: Bool
    let requireCheckoutNotes: Bool
    let gstEnabled: Bool
    let pricesIncludeGst: Bool
    /// (key, label)
    let priceLevels: [(String, String)]
}

struct ShopOption: Identifiable {
    let id: Int
    let name: String
    let city: String?
    let routeId: Int?
    let outstanding: Double
    let creditLimit: Double
    let priceLevel: String?
}

struct ProductOption: Identifiable {
    let id: Int
    let sku: String
    let name: String
    let unit: String
    let price: Double
    let prices: [String: Double]
    let category: String?
    let gstRate: Double?
}

struct Warehouse: Identifiable, Hashable {
    let id: Int
    let name: String
}

struct Options {
    let shops: [ShopOption]
    let products: [ProductOption]
    let warehouses: [Warehouse]
}

/// The price a shop pays, as the server works it out: its price level's price if set, else the list price.
func priceFor(_ p: ProductOption, _ shop: ShopOption?, _ levels: [(String, String)]) -> Double {
    guard let level = shop?.priceLevel, levels.contains(where: { $0.0 == level }) else { return p.price }
    return p.prices[level] ?? p.price
}

struct Kpis {
    let revenue: Double, orders: Int, avgOrder: Double, collections: Double, outstanding: Double, overLimit: Int
    let pendingOrders: Int, visits: Int, productiveVisits: Int, shopsVisited: Int, strikeRate: Double
}

struct DayPoint: Identifiable {
    var id: String { day }
    let day: String
    let revenue: Double
}

struct SalespersonRow: Identifiable {
    let id: Int, name: String, orders: Int, revenue: Double, collections: Double, visits: Int
}

struct TopProduct: Identifiable {
    var id: String { name }
    let name: String, unit: String, quantity: Double, revenue: Double
}

struct Dashboard {
    let kpis: Kpis
    let daily: [DayPoint]
    let bySalesperson: [SalespersonRow]
    let topProducts: [TopProduct]
    let recentOrders: [OrderRow]
}

struct PlanShop: Identifiable {
    let id: Int, name: String, city: String?, address: String?, ownerName: String?, ownerPhone: String?
    let lat: Double?, lng: Double?, routeName: String, outstanding: Double, lastVisitAt: String?, visitedToday: Bool
}

struct Visit: Identifiable {
    let id: Int, shopId: Int, shopName: String, shopCity: String?, checkInAt: String, orderCount: Int, orderValue: Double
}

let outcomes = [("order_placed", "Order placed"), ("payment_collected", "Payment collected"), ("no_order", "No order"), ("shop_closed", "Shop closed"), ("follow_up", "Follow up")]

struct OrderRow: Identifiable {
    let id: Int, orderNo: String, shopId: Int, shopName: String, shopCity: String?, salespersonId: Int, salespersonName: String
    let warehouseName: String, status: String, subtotal: Double, discount: Double, total: Double, paid: Double, itemCount: Int, createdAt: String
}

struct OrderItem: Identifiable {
    let id: Int
    let productName: String, sku: String, unit: String, quantity: Int, unitPrice: Double, lineTotal: Double
}

struct Gst {
    let cgst: Double, sgst: Double, igst: Double
}

struct OrderDetail {
    let row: OrderRow
    let items: [OrderItem]
    let gst: Gst?
    let notes: String?
    let shopAddress: String?
    let shopPhone: String?
    let deliveredAt: String?
    let cancelledAt: String?
    let payments: [Payment]
}

struct Payment: Identifiable {
    let id: Int, receiptNo: String, shopId: Int, shopName: String, orderId: Int?, orderNo: String?
    let amount: Double, method: String, reference: String?, collectedByName: String, collectedAt: String
}

struct OutstandingRow: Identifiable {
    let id: Int, name: String, city: String?, ownerName: String?, ownerPhone: String?, creditLimit: Double
    let routeName: String?, salespersonName: String?, billed: Double, paid: Double, outstanding: Double
    let lastPaymentAt: String?, oldestUnpaidAt: String?
}

let methods = [("cash", "Cash"), ("upi", "UPI"), ("cheque", "Cheque"), ("bank_transfer", "Bank transfer")]
func methodLabel(_ key: String) -> String { methods.first { $0.0 == key }?.1 ?? key }

struct NewOrderLine {
    let productId: Int
    let quantity: Int
}

enum Sb {
    static func me() async throws -> User {
        let j = try await API.obj("/api/auth/me")
        return User(id: j.int("id"), name: j.str("name"), email: j.str("email"), phone: j.strOrNil("phone"), role: j.str("role"),
                    employeeCode: j.strOrNil("employee_code"), territory: j.strOrNil("territory"))
    }

    static func settings() async throws -> Settings {
        let j = try await API.obj("/api/settings")
        let company = j.obj("company") ?? [:]
        let orderRules = j.obj("order_rules") ?? [:]
        let visitRules = j.obj("visit_rules") ?? [:]
        let taxRules = j.obj("tax_rules") ?? [:]
        return Settings(
            companyName: company.str("name"),
            companyPhone: company.str("phone"),
            statuses: j.arr("order_statuses").map { OrderStatus(key: $0.str("key"), label: $0.str("label"), tone: $0.str("tone"), kind: $0.str("kind")) },
            creditLimitMode: orderRules.strOrNil("credit_limit_mode") ?? "block",
            spMaxDiscountPct: orderRules.num("sp_max_discount_pct"),
            spCanCancelPending: orderRules.bool("sp_can_cancel_pending"),
            requireReference: j.obj("payment_rules")?.bool("require_reference") ?? false,
            requireLocation: visitRules.bool("require_location"),
            requireCheckoutNotes: visitRules.bool("require_checkout_notes"),
            gstEnabled: taxRules.bool("gst_enabled"),
            pricesIncludeGst: taxRules.bool("prices_include_gst"),
            priceLevels: j.arr("price_levels").map { ($0.str("key"), $0.str("label")) }
        )
    }

    static func options() async throws -> Options {
        let j = try await API.obj("/api/options")
        return Options(
            shops: j.arr("shops").map {
                ShopOption(id: $0.int("id"), name: $0.str("name"), city: $0.strOrNil("city"), routeId: $0.intOrNil("route_id"),
                           outstanding: $0.num("outstanding"), creditLimit: $0.num("credit_limit"), priceLevel: $0.strOrNil("price_level"))
            },
            products: j.arr("products").map { p in
                let raw = p.obj("prices") ?? [:]
                var prices: [String: Double] = [:]
                for key in raw.keys { if let v = raw.numOrNil(key) { prices[key] = v } }
                return ProductOption(id: p.int("id"), sku: p.str("sku"), name: p.str("name"), unit: p.str("unit"), price: p.num("price"),
                                     prices: prices, category: p.strOrNil("category"), gstRate: p.numOrNil("gst_rate"))
            },
            warehouses: j.arr("warehouses").map { Warehouse(id: $0.int("id"), name: $0.str("name")) }
        )
    }

    /// Units in stock per product in one warehouse.
    static func stock(warehouseId: Int) async throws -> [Int: Int] {
        var out: [Int: Int] = [:]
        for row in try await API.arr("/api/stock", query: ["warehouse_id": warehouseId]) { out[row.int("product_id")] = row.int("quantity") }
        return out
    }

    static func dashboard(from: String, to: String) async throws -> Dashboard {
        let j = try await API.obj("/api/dashboard", query: ["from": from, "to": to])
        let k = j.obj("kpis") ?? [:]
        return Dashboard(
            kpis: Kpis(revenue: k.num("revenue"), orders: k.int("orders"), avgOrder: k.num("avg_order"), collections: k.num("collections"),
                       outstanding: k.num("outstanding"), overLimit: k.int("over_limit"), pendingOrders: k.int("pending_orders"), visits: k.int("visits"),
                       productiveVisits: k.int("productive_visits"), shopsVisited: k.int("shops_visited"), strikeRate: k.num("strike_rate")),
            daily: j.arr("daily").map { DayPoint(day: $0.str("day"), revenue: $0.num("revenue")) },
            bySalesperson: j.arr("bySalesperson").map {
                SalespersonRow(id: $0.int("id"), name: $0.str("name"), orders: $0.int("orders"), revenue: $0.num("revenue"), collections: $0.num("collections"), visits: $0.int("visits"))
            },
            topProducts: j.arr("topProducts").map { TopProduct(name: $0.str("name"), unit: $0.str("unit"), quantity: $0.num("quantity"), revenue: $0.num("revenue")) },
            recentOrders: j.arr("recentOrders").map(orderRow)
        )
    }

    static func plan() async throws -> [PlanShop] {
        try await API.arr("/api/visits/plan").map {
            PlanShop(id: $0.int("id"), name: $0.str("name"), city: $0.strOrNil("city"), address: $0.strOrNil("address"), ownerName: $0.strOrNil("owner_name"),
                     ownerPhone: $0.strOrNil("owner_phone"), lat: $0.numOrNil("lat"), lng: $0.numOrNil("lng"), routeName: $0.str("route_name"),
                     outstanding: $0.num("outstanding"), lastVisitAt: $0.strOrNil("last_visit_at"), visitedToday: $0.bool("visited_today"))
        }
    }

    static func activeVisit() async throws -> Visit? {
        guard let j = try await API.get("/api/visits/active") as? JSONObject, j.value("id") != nil else { return nil }
        return visit(j)
    }

    @discardableResult
    static func checkIn(shopId: Int, lat: Double?, lng: Double?) async throws -> Visit {
        visit(try await API.post("/api/visits/checkin", ["shop_id": shopId, "lat": orNull(lat), "lng": orNull(lng)]) as? JSONObject ?? [:])
    }

    static func checkOut(id: Int, outcome: String, notes: String, lat: Double?, lng: Double?) async throws {
        try await API.post("/api/visits/\(id)/checkout", ["outcome": outcome, "notes": notes, "lat": orNull(lat), "lng": orNull(lng)])
    }

    static func orders(status: String? = nil, q: String? = nil, shopId: Int? = nil) async throws -> [OrderRow] {
        try await API.arr("/api/orders", query: ["status": status, "q": q, "shop_id": shopId]).map(orderRow)
    }

    static func order(_ id: Int) async throws -> OrderDetail { orderDetail(try await API.obj("/api/orders/\(id)")) }

    static func createOrder(shopId: Int, warehouseId: Int, lines: [NewOrderLine], discount: Double, notes: String, overrideCredit: Bool) async throws -> OrderDetail {
        let body: [String: Any] = [
            "shop_id": shopId, "warehouse_id": warehouseId,
            "items": lines.map { ["product_id": $0.productId, "quantity": $0.quantity] },
            "discount": discount, "notes": notes, "override_credit": overrideCredit,
        ]
        return orderDetail(try await API.post("/api/orders", body) as? JSONObject ?? [:])
    }

    @discardableResult
    static func setStatus(_ id: Int, _ status: String) async throws -> OrderDetail {
        orderDetail(try await API.put("/api/orders/\(id)/status", ["status": status]) as? JSONObject ?? [:])
    }

    static func outstanding() async throws -> [OutstandingRow] {
        try await API.arr("/api/outstanding").map {
            OutstandingRow(id: $0.int("id"), name: $0.str("name"), city: $0.strOrNil("city"), ownerName: $0.strOrNil("owner_name"), ownerPhone: $0.strOrNil("owner_phone"),
                           creditLimit: $0.num("credit_limit"), routeName: $0.strOrNil("route_name"), salespersonName: $0.strOrNil("salesperson_name"),
                           billed: $0.num("billed"), paid: $0.num("paid"), outstanding: $0.num("outstanding"),
                           lastPaymentAt: $0.strOrNil("last_payment_at"), oldestUnpaidAt: $0.strOrNil("oldest_unpaid_at"))
        }
    }

    static func payments(shopId: Int? = nil) async throws -> [Payment] {
        try await API.arr("/api/payments", query: ["shop_id": shopId]).map(payment)
    }

    static func createPayment(shopId: Int, orderId: Int?, amount: Double, method: String, reference: String, notes: String) async throws -> Payment {
        let body: [String: Any] = ["shop_id": shopId, "order_id": orNull(orderId), "amount": amount, "method": method, "reference": reference, "notes": notes]
        return payment(try await API.post("/api/payments", body) as? JSONObject ?? [:])
    }

    private static func visit(_ j: JSONObject) -> Visit {
        Visit(id: j.int("id"), shopId: j.int("shop_id"), shopName: j.str("shop_name"), shopCity: j.strOrNil("shop_city"),
              checkInAt: j.str("check_in_at"), orderCount: j.int("order_count"), orderValue: j.num("order_value"))
    }

    private static func orderRow(_ j: JSONObject) -> OrderRow {
        OrderRow(id: j.int("id"), orderNo: j.str("order_no"), shopId: j.int("shop_id"), shopName: j.str("shop_name"), shopCity: j.strOrNil("shop_city"),
                 salespersonId: j.int("salesperson_id"), salespersonName: j.str("salesperson_name"), warehouseName: j.str("warehouse_name"),
                 status: j.str("status"), subtotal: j.num("subtotal"), discount: j.num("discount"), total: j.num("total"), paid: j.num("paid"),
                 itemCount: j.int("item_count"), createdAt: j.str("created_at"))
    }

    private static func payment(_ j: JSONObject) -> Payment {
        Payment(id: j.int("id"), receiptNo: j.str("receipt_no"), shopId: j.int("shop_id"), shopName: j.str("shop_name"), orderId: j.intOrNil("order_id"),
                orderNo: j.strOrNil("order_no"), amount: j.num("amount"), method: j.str("method"), reference: j.strOrNil("reference"),
                collectedByName: j.str("collected_by_name"), collectedAt: j.str("collected_at"))
    }

    private static func orderDetail(_ j: JSONObject) -> OrderDetail {
        OrderDetail(
            row: orderRow(j),
            items: j.arr("items").enumerated().map { i, it in
                OrderItem(id: i, productName: it.str("product_name"), sku: it.str("sku"), unit: it.str("unit"), quantity: it.int("quantity"),
                          unitPrice: it.num("unit_price"), lineTotal: it.num("line_total"))
            },
            gst: j.obj("gst").map { Gst(cgst: $0.num("cgst"), sgst: $0.num("sgst"), igst: $0.num("igst")) },
            notes: j.strOrNil("notes"),
            shopAddress: j.strOrNil("shop_address"),
            shopPhone: j.strOrNil("shop_phone"),
            deliveredAt: j.strOrNil("delivered_at"),
            cancelledAt: j.strOrNil("cancelled_at"),
            payments: j.arr("payments").map(payment)
        )
    }
}
