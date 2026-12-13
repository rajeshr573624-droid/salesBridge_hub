import SwiftUI

struct HomeView: View {
    @Environment(HubSession.self) private var s
    @State private var period = "month"

    private var range: (String, String) {
        let cal = Calendar.current
        let today = Date()
        let from: Date
        switch period {
        case "today": from = today
        case "week": from = cal.date(byAdding: .day, value: -6, to: today) ?? today
        default: from = cal.date(from: cal.dateComponents([.year, .month], from: today)) ?? today
        }
        return (dayKey(from), dayKey(today))
    }

    var body: some View {
        let (from, to) = range
        Screen("Hi, \(s.user.name.firstWord)", subtitle: s.settings.companyName.isEmpty ? nil : s.settings.companyName, large: true) {
            Chips(options: [("today", "Today"), ("week", "Last 7 days"), ("month", "This month")], selection: $period).padding(.bottom, 12)
            Loaded(id: "\(period)-\(s.version)", fetch: { try await Sb.dashboard(from: from, to: to) }) { d in
                DashboardContent(d: d)
            }
        }
        .refreshable { s.changed() }
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button { s.push(.profile) } label: {
                    Image(systemName: "person.fill")
                        .font(.subheadline)
                        .foregroundStyle(SB.brand700)
                        .frame(width: 34, height: 34)
                        .background(SB.brand50, in: Circle())
                }
                .accessibilityLabel("Profile")
            }
        }
        .overlay(alignment: .bottomTrailing) {
            Button { s.push(.newOrder(shopId: nil)) } label: {
                Label("New order", systemImage: "plus")
                    .font(.body.weight(.semibold))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 20)
                    .padding(.vertical, 14)
                    .background(SB.brand600, in: Capsule())
                    .shadow(color: .black.opacity(0.18), radius: 8, y: 4)
            }
            .buttonStyle(Pressable())
            .padding(20)
        }
    }
}

private struct DashboardContent: View {
    let d: Dashboard
    @Environment(HubSession.self) private var s

    var body: some View {
        let k = d.kpis
        HeroCard {
            Text(s.manager ? "Team sales" : "Your sales").font(.subheadline).foregroundStyle(SB.brand100)
            Text(inr(k.revenue)).font(.system(size: 34, weight: .heavy)).lineLimit(1).minimumScaleFactor(0.6)
            Text("\(plural(k.orders, "order")) · avg \(inr(k.avgOrder.rounded()))").font(.caption).foregroundStyle(SB.brand100)
            if d.daily.count > 1 {
                let top = max(d.daily.map(\.revenue).max() ?? 1, 1)
                HStack(alignment: .bottom, spacing: 3) {
                    ForEach(d.daily) { p in
                        UnevenRoundedRectangle(topLeadingRadius: 3, topTrailingRadius: 3)
                            .fill(Color.white.opacity(p.revenue > 0 ? 0.85 : 0.3))
                            .frame(height: max(64 * p.revenue / top, 3))
                    }
                }
                .frame(height: 64, alignment: .bottom)
                .padding(.top, 16)
                .accessibilityHidden(true)
            }
        }

        Grid(horizontalSpacing: 12, verticalSpacing: 12) {
            GridRow {
                Kpi(label: "Collected", value: inr(k.collections))
                Kpi(label: "Outstanding", value: inr(k.outstanding), note: k.overLimit > 0 ? "\(k.overLimit) over credit limit" : nil, warn: k.overLimit > 0)
            }
            GridRow {
                Kpi(label: "Visits", value: "\(k.visits)", note: "\(k.productiveVisits) with orders")
                Kpi(label: "Strike rate", value: "\(Int((k.strikeRate * 100).rounded()))%", note: "\(plural(k.shopsVisited, "shop")) visited")
            }
        }
        .padding(.top, 12)

        if k.pendingOrders > 0 {
            Card(action: { s.goOrders(s.settings.statuses.first?.key) }) {
                HStack {
                    Text("\(plural(k.pendingOrders, "order")) waiting for confirmation").font(.subheadline).foregroundStyle(SB.slate800)
                    Spacer()
                    Image(systemName: "chevron.right").font(.footnote).foregroundStyle(SB.slate400)
                }
            }
            .padding(.top, 12)
        }

        if s.manager && !d.bySalesperson.isEmpty {
            SectionTitle("Team")
            CardList(items: Array(d.bySalesperson.enumerated()).map { Ranked(rank: $0.offset + 1, row: $0.element) }) { r in
                HStack(spacing: 12) {
                    Text("\(r.rank)").font(.caption.weight(.bold)).foregroundStyle(SB.slate600)
                        .frame(width: 30, height: 30).background(SB.slate100, in: Circle())
                    VStack(alignment: .leading, spacing: 2) {
                        Text(r.row.name).fontWeight(.semibold)
                        Text("\(plural(r.row.orders, "order")) · \(plural(r.row.visits, "visit")) · \(inr(r.row.collections)) collected")
                            .font(.caption).foregroundStyle(SB.slate500)
                    }
                    Spacer()
                    Text(inr(r.row.revenue)).fontWeight(.bold)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
        }

        if !d.topProducts.isEmpty {
            SectionTitle("Top products")
            CardList(items: Array(d.topProducts.prefix(5))) { p in
                HStack(spacing: 8) {
                    Text(p.name).font(.subheadline).lineLimit(1)
                    Spacer()
                    Text("\(Int(p.quantity.rounded())) \(p.unit)").font(.subheadline).foregroundStyle(SB.slate500)
                    Text(inr(p.revenue)).font(.subheadline.weight(.semibold)).frame(minWidth: 80, alignment: .trailing)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
            }
        }

        SectionTitle("Recent orders")
        if d.recentOrders.isEmpty {
            Card { Text("No orders yet").font(.subheadline).foregroundStyle(SB.slate500) }
        } else {
            CardList(items: d.recentOrders, onTap: { s.push(.order($0.id)) }) { o in
                let st = s.status(o.status)
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(o.shopName).fontWeight(.semibold).lineLimit(1)
                        Text("\(o.orderNo) · \(date(o.createdAt))").font(.caption).foregroundStyle(SB.slate500)
                    }
                    Spacer()
                    VStack(alignment: .trailing, spacing: 4) {
                        Text(inr(o.total)).fontWeight(.bold)
                        Badge(st.label, tone: st.tone)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
        }
        Spacer().frame(height: 72) // room for the New order button
    }
}

private struct Ranked: Identifiable {
    var id: Int { row.id }
    let rank: Int
    let row: SalespersonRow
}

private struct Kpi: View {
    let label: String
    let value: String
    var note: String?
    var warn = false

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(.caption.weight(.medium)).foregroundStyle(SB.slate500)
            Text(value).font(.title3.weight(.bold)).lineLimit(1).minimumScaleFactor(0.7).padding(.top, 2)
            Text(note ?? " ").font(.caption).foregroundStyle(warn ? SB.rose600 : SB.slate500).lineLimit(1)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.white, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(SB.slate200))
    }
}
