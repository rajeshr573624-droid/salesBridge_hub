import SwiftUI

struct NewOrderView: View {
    let initialShopId: Int?
    @Environment(HubSession.self) private var s
    @State private var options: Options?
    @State private var loadError: String?
    @State private var shopId: Int?
    @State private var warehouseId: Int?
    @State private var stock: [Int: Int]?
    @State private var qty: [Int: Int] = [:]
    @State private var q = ""
    @State private var discountText = ""
    @State private var notes = ""
    @State private var overrideCredit = false
    @State private var picking = false
    @State private var busy = false
    @State private var error: String?

    init(initialShopId: Int?) {
        self.initialShopId = initialShopId
        _shopId = State(initialValue: initialShopId)
    }

    var body: some View {
        Group {
            if let opts = options {
                content(opts)
            } else {
                Screen("New order") {
                    if let loadError { ErrorBox(message: loadError) { Task { await loadOptions() } } } else { LoadingView() }
                }
            }
        }
        .task { await loadOptions() }
        .task(id: warehouseId) {
            guard let warehouseId else { return }
            stock = nil
            stock = try? await Sb.stock(warehouseId: warehouseId)
        }
    }

    @ViewBuilder
    private func content(_ opts: Options) -> some View {
        let settings = s.settings
        let shop = opts.shops.first { $0.id == shopId }
        let levels = settings.priceLevels
        let chosen = opts.products.filter { (qty[$0.id] ?? 0) > 0 }
        let subtotal = round2(chosen.reduce(0) { $0 + priceFor($1, shop, levels) * Double(qty[$1.id] ?? 0) })
        let discount = min(max(Double(discountText) ?? 0, 0), subtotal)
        let maxDiscount = s.manager ? subtotal : round2(subtotal * settings.spMaxDiscountPct / 100)
        let share = subtotal > 0 ? 1 - discount / subtotal : 1
        let tax = settings.gstEnabled && !settings.pricesIncludeGst
            ? round2(chosen.reduce(0) { $0 + priceFor($1, shop, levels) * Double(qty[$1.id] ?? 0) * share * ($1.gstRate ?? 0) / 100 })
            : 0
        let total = round2(subtotal - discount + tax)
        let mode = settings.creditLimitMode
        let overLimit = shop.map { mode != "off" && $0.creditLimit > 0 && $0.outstanding + total > $0.creditLimit } ?? false
        let blocked = overLimit && mode == "block" && !(s.manager && overrideCredit)
        let items = opts.products.filter { p in q.trimmed.isEmpty || [p.name, p.sku, p.category ?? ""].contains { $0.localizedCaseInsensitiveContains(q.trimmed) } }

        Screen("New order", subtitle: shop?.name) {
            if let error { ErrorBox(message: error) }
            Card(action: { picking = true }) {
                HStack(spacing: 12) {
                    Image(systemName: "storefront").foregroundStyle(SB.brand700)
                    VStack(alignment: .leading, spacing: 2) {
                        if let shop {
                            Text(shop.name).fontWeight(.semibold)
                            let level = shop.priceLevel.flatMap { lv in levels.first { $0.0 == lv }?.1 }
                            Text([shop.city, shop.outstanding > 0 ? "\(inr(shop.outstanding)) due" : nil, shop.creditLimit > 0 ? "limit \(inr(shop.creditLimit))" : nil, level]
                                .compactMap { $0 }.joined(separator: " · "))
                                .font(.caption).foregroundStyle(SB.slate500)
                        } else {
                            Text("Choose a shop").fontWeight(.semibold).foregroundStyle(SB.brand700)
                        }
                    }
                    Spacer()
                    Image(systemName: "chevron.right").font(.footnote).foregroundStyle(SB.slate400)
                }
            }

            if opts.warehouses.count > 1 {
                SectionTitle("Ship from")
                Chips(options: opts.warehouses.map { ($0.id, $0.name) }, selection: Binding(
                    get: { warehouseId ?? -1 },
                    set: { warehouseId = $0; qty = [:] }
                ))
            }

            SectionTitle("Products")
            SearchField(text: $q, prompt: "Search products").padding(.bottom, 8)
            if items.isEmpty {
                EmptyState(systemImage: "shippingbox", title: "No products found")
            } else {
                CardList(items: items) { p in
                    let have = stock?[p.id]
                    let n = qty[p.id] ?? 0
                    HStack(spacing: 8) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(p.name).fontWeight(.medium).lineLimit(2)
                            Text("\(inr(priceFor(p, shop, levels))) / \(p.unit) · " + (have == nil ? "…" : (have ?? 0) <= 0 ? "Out of stock" : "\(have ?? 0) in stock"))
                                .font(.caption)
                                .foregroundStyle(have.map { $0 <= 0 } ?? false ? SB.rose600 : SB.slate500)
                        }
                        Spacer(minLength: 8)
                        if let have, have <= 0, n == 0 {
                            Text("—").foregroundStyle(SB.slate400)
                        } else {
                            QtyStepper(value: n, max: have) { v in qty[p.id] = v <= 0 ? nil : v }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                }
            }

            if !chosen.isEmpty {
                SectionTitle("Summary")
                Card {
                    MoneyRow(label: "Subtotal", value: inr(subtotal))
                    FormField(label: "Discount (₹)", text: $discountText,
                              prompt: s.manager ? "0" : "Up to \(inr(maxDiscount)) (\(plainAmount(settings.spMaxDiscountPct))%)",
                              keyboard: .decimalPad)
                        .padding(.top, 8)
                        .onChange(of: discountText) { _, t in
                            let clean = t.filter { $0.isNumber || $0 == "." }
                            if clean != t { discountText = clean }
                        }
                    if discount > maxDiscount + 0.001 {
                        Text("Over your discount limit of \(inr(maxDiscount)). Ask a manager for a bigger discount.")
                            .font(.caption).foregroundStyle(SB.rose700).padding(.bottom, 8)
                    }
                    if discount > 0 { MoneyRow(label: "Discount", value: "− \(inr(discount))") }
                    if tax > 0 { MoneyRow(label: "GST (estimated)", value: inr(tax), muted: true) }
                    Divider().padding(.vertical, 4)
                    MoneyRow(label: tax > 0 ? "Estimated total" : "Total", value: inr(total), strong: true)
                    if settings.gstEnabled && settings.pricesIncludeGst { Text("Prices include GST.").font(.caption).foregroundStyle(SB.slate500) }
                }

                if overLimit, let shop {
                    let block = mode == "block"
                    Notice(
                        text: "Over credit limit: \(shop.name) owes \(inr(shop.outstanding)) and this order takes it to \(inr(shop.outstanding + total)), over the limit of \(inr(shop.creditLimit))."
                            + (mode == "warn" || s.manager ? "" : " Collect a payment first or ask a manager to place it."),
                        foreground: block ? SB.rose800 : SB.amber800,
                        background: block ? SB.rose50 : SB.amber50
                    )
                    .padding(.top, 12)
                    if block && s.manager {
                        Toggle("Override the credit limit for this order", isOn: $overrideCredit)
                            .font(.subheadline)
                            .tint(SB.brand600)
                            .padding(.vertical, 8)
                    }
                }
                FormField(label: "Notes (optional)", text: $notes, multiline: true).padding(.top, 12)
            }
        } footer: {
            PrimaryButton(chosen.isEmpty ? "Add products" : "Place order · \(inr(total))", busy: busy,
                          enabled: shop != nil && warehouseId != nil && !chosen.isEmpty && discount <= maxDiscount + 0.001 && !blocked) {
                place(chosen.map { NewOrderLine(productId: $0.id, quantity: qty[$0.id] ?? 0) }, discount: discount)
            }
        }
        .sheet(isPresented: $picking) {
            ShopPicker(shops: opts.shops) { picked in
                if picked.id != shopId {
                    shopId = picked.id
                    overrideCredit = false
                }
                picking = false
            }
        }
    }

    private func loadOptions() async {
        guard options == nil else { return }
        do {
            let opts = try await Sb.options()
            options = opts
            loadError = nil
            if warehouseId == nil { warehouseId = opts.warehouses.first?.id }
            if shopId == nil { picking = true }
        } catch is CancellationError {
        } catch {
            loadError = error.localizedDescription
        }
    }

    private func place(_ lines: [NewOrderLine], discount: Double) {
        guard let shopId, let warehouseId else { return }
        busy = true
        error = nil
        Task {
            do {
                let o = try await Sb.createOrder(shopId: shopId, warehouseId: warehouseId, lines: lines, discount: discount, notes: notes.trimmed, overrideCredit: overrideCredit)
                toast("Order \(o.row.orderNo) placed")
                s.changed()
                s.replace(.order(o.row.id))
            } catch {
                self.error = error.localizedDescription
                busy = false
            }
        }
    }
}

/// Searchable list of the shops the employee can order for.
struct ShopPicker: View {
    let shops: [ShopOption]
    let onPick: (ShopOption) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var q = ""

    var body: some View {
        let list = shops.filter { q.trimmed.isEmpty || $0.name.localizedCaseInsensitiveContains(q.trimmed) || ($0.city ?? "").localizedCaseInsensitiveContains(q.trimmed) }
        NavigationStack {
            List {
                if list.isEmpty { Text("No shops found").foregroundStyle(SB.slate500) }
                ForEach(list) { shop in
                    Button { onPick(shop) } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(shop.name).fontWeight(.medium).foregroundStyle(SB.slate900)
                                if let city = shop.city { Text(city).font(.caption).foregroundStyle(SB.slate500) }
                            }
                            Spacer()
                            if shop.outstanding > 0 {
                                Text("\(inr(shop.outstanding)) due").font(.caption)
                                    .foregroundStyle(shop.creditLimit > 0 && shop.outstanding > shop.creditLimit ? SB.rose600 : SB.amber700)
                            }
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
            .listStyle(.plain)
            .searchable(text: $q, prompt: "Search shops")
            .navigationTitle("Choose a shop")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } } }
        }
    }
}
