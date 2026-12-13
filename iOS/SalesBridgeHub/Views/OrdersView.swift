import SwiftUI

struct OrdersView: View {
    @Environment(HubSession.self) private var s
    @State private var q = ""
    @State private var query = ""

    var body: some View {
        @Bindable var session = s
        let status = s.ordersFilter
        Screen("Orders", large: true) {
            SearchField(text: $q, prompt: "Search order no. or shop").padding(.bottom, 12)
            Chips(options: [("all", "All")] + s.settings.statuses.map { ($0.key, $0.label) }, selection: $session.ordersFilter).padding(.bottom, 12)
            Loaded(id: "\(status)|\(query)|\(s.version)", fetch: {
                try await Sb.orders(status: status == "all" ? nil : status, q: query.isEmpty ? nil : query)
            }) { list in
                if list.isEmpty {
                    EmptyState(systemImage: "list.bullet.rectangle.portrait", title: "No orders found", text: query.isEmpty ? nil : "Try another search.")
                } else {
                    CardList(items: list, onTap: { s.push(.order($0.id)) }) { o in OrderListRow(order: o) }
                }
            }
        }
        .refreshable { s.changed() }
        .task(id: q) {
            // Search once typing pauses.
            try? await Task.sleep(nanoseconds: 350_000_000)
            if !Task.isCancelled { query = q.trimmed }
        }
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { s.push(.newOrder(shopId: nil)) } label: { Image(systemName: "plus") }.accessibilityLabel("New order")
            }
        }
    }
}

/// One order in a list: shop, number and date on the left; total, due and status on the right.
struct OrderListRow: View {
    let order: OrderRow
    var showShop = true
    @Environment(HubSession.self) private var s

    var body: some View {
        let st = s.status(order.status)
        let cancelled = st.kind == "cancelled"
        let due = cancelled ? 0 : max(0, order.total - order.paid)
        HStack(spacing: 8) {
            VStack(alignment: .leading, spacing: 3) {
                if showShop { Text(order.shopName).fontWeight(.semibold).foregroundStyle(SB.slate900).lineLimit(1) }
                HStack(spacing: 6) {
                    Text(order.orderNo)
                        .font(showShop ? .caption : .subheadline.weight(.semibold))
                        .foregroundStyle(showShop ? SB.slate500 : SB.slate900)
                    Badge(st.label, tone: st.tone)
                }
                Text(date(order.createdAt) + (s.manager ? " · \(order.salespersonName)" : "")).font(.caption).foregroundStyle(SB.slate500).lineLimit(1)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 2) {
                Text(inr(order.total)).fontWeight(.bold).foregroundStyle(cancelled ? SB.slate400 : SB.slate900).strikethrough(cancelled)
                if !cancelled {
                    Text(due > 0.005 ? "\(inr(due)) due" : "Paid").font(.caption).foregroundStyle(due > 0.005 ? SB.amber700 : SB.brand700)
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
    }
}
