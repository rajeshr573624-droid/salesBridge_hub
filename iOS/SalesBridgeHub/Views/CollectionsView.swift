import SwiftUI

struct CollectionsView: View {
    @Environment(HubSession.self) private var s
    @State private var filter = "due"
    @State private var q = ""

    var body: some View {
        Screen("Collections", large: true) {
            Loaded(id: s.version, fetch: { try await Sb.outstanding() }) { all in
                let dueShops = all.filter { $0.outstanding > 0.005 }
                let over = all.filter { $0.creditLimit > 0 && $0.outstanding > $0.creditLimit }
                HeroCard {
                    Text("Total outstanding").font(.subheadline).foregroundStyle(SB.brand100)
                    Text(inr(dueShops.reduce(0) { $0 + $1.outstanding })).font(.system(size: 32, weight: .heavy)).lineLimit(1).minimumScaleFactor(0.6)
                    Text("\(plural(dueShops.count, "shop")) with dues" + (over.isEmpty ? "" : " · \(over.count) over credit limit")).font(.caption).foregroundStyle(SB.brand100)
                }
                .padding(.bottom, 16)
                SearchField(text: $q, prompt: "Search shops").padding(.bottom, 12)
                Chips(options: [("due", "Has dues"), ("over", "Over limit"), ("all", "All shops")], selection: $filter).padding(.bottom, 12)

                let base = filter == "due" ? dueShops : filter == "over" ? over : all
                let list = base.filter { r in q.trimmed.isEmpty || [r.name, r.city, r.ownerName].compactMap { $0 }.contains { $0.localizedCaseInsensitiveContains(q.trimmed) } }
                if list.isEmpty {
                    EmptyState(systemImage: "wallet.pass", title: filter == "due" && q.trimmed.isEmpty ? "No dues — all shops are paid up" : "No shops found")
                } else {
                    CardList(items: list, onTap: { s.push(.shop($0.id)) }) { r in row(r) }
                }
            }
        }
        .refreshable { s.changed() }
    }

    private func row(_ r: OutstandingRow) -> some View {
        let overLimit = r.creditLimit > 0 && r.outstanding > r.creditLimit
        let oldest = daysSince(r.oldestUnpaidAt)
        let place = [r.city, s.manager ? r.salespersonName : r.routeName].compactMap { $0 }.joined(separator: " · ")
        let age: String
        if r.outstanding <= 0.005 {
            age = r.lastPaymentAt.map { "Last paid \(date($0))" } ?? "No dues"
        } else if let oldest {
            age = "Oldest unpaid \(oldest == 0 ? "today" : "\(oldest) days ago")"
        } else {
            age = "On account"
        }
        return HStack(spacing: 8) {
            VStack(alignment: .leading, spacing: 2) {
                Text(r.name).fontWeight(.semibold).foregroundStyle(SB.slate900).lineLimit(1)
                Text(place.isEmpty ? "—" : place).font(.caption).foregroundStyle(SB.slate500).lineLimit(1)
                Text(age).font(.caption).foregroundStyle((oldest ?? 0) > 30 ? SB.rose600 : SB.slate500)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 2) {
                Text(inr(r.outstanding)).fontWeight(.bold).foregroundStyle(overLimit ? SB.rose700 : r.outstanding > 0.005 ? SB.slate900 : SB.slate400)
                if r.creditLimit > 0 { Text("of \(inr(r.creditLimit))").font(.caption).foregroundStyle(overLimit ? SB.rose600 : SB.slate500) }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
    }
}
