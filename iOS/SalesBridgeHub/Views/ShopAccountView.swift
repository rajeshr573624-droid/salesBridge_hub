import SwiftUI

struct ShopAccountView: View {
    let shopId: Int
    @Environment(HubSession.self) private var s
    @Environment(\.openURL) private var openURL
    @State private var account: OutstandingRow?
    @State private var loaded = false
    @State private var loadError: String?

    var body: some View {
        Group {
            if let a = account {
                content(a)
            } else {
                Screen("Shop") {
                    if let loadError {
                        ErrorBox(message: loadError) { Task { await load() } }
                    } else if loaded {
                        ErrorBox(message: "This shop isn't in your list.")
                    } else {
                        LoadingView()
                    }
                }
            }
        }
        .task(id: s.version) { await load() }
    }

    private func content(_ a: OutstandingRow) -> some View {
        let overLimit = a.creditLimit > 0 && a.outstanding > a.creditLimit
        let sub = [a.city, a.routeName].compactMap { $0 }.joined(separator: " · ")
        return Screen(a.name, subtitle: sub.isEmpty ? nil : sub) {
            HeroCard {
                Text("Outstanding").font(.subheadline).foregroundStyle(SB.brand100)
                Text(inr(a.outstanding)).font(.system(size: 32, weight: .heavy)).lineLimit(1).minimumScaleFactor(0.6)
                if overLimit {
                    Text("Over the credit limit by \(inr(a.outstanding - a.creditLimit))").font(.caption.weight(.semibold)).foregroundStyle(SB.amber300)
                }
                if let phone = a.ownerPhone, let url = URL(string: "tel:" + phone.filter { !$0.isWhitespace }) {
                    Button { openURL(url) } label: {
                        Label("Call \(a.ownerName ?? phone)", systemImage: "phone")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(Color.white.opacity(0.15), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                    .buttonStyle(Pressable())
                    .padding(.top, 12)
                }
            }
            Card {
                MoneyRow(label: "Total billed", value: inr(a.billed))
                MoneyRow(label: "Total paid", value: inr(a.paid))
                Divider().padding(.vertical, 4)
                MoneyRow(label: "Credit limit", value: a.creditLimit > 0 ? inr(a.creditLimit) : "None", muted: true)
                MoneyRow(label: "Last payment", value: a.lastPaymentAt.map { date($0) } ?? "Never", muted: true)
                if let sp = a.salespersonName { MoneyRow(label: "Salesperson", value: sp, muted: true) }
            }
            .padding(.top, 12)

            SectionTitle("Unpaid orders")
            Loaded(id: "o\(shopId)-\(s.version)", fetch: { try await Sb.orders(shopId: shopId) }) { list in
                let unpaid = list.filter { s.status($0.status).kind != "cancelled" && $0.total - $0.paid > 0.005 }
                if unpaid.isEmpty {
                    Card { Text("No unpaid orders").font(.subheadline).foregroundStyle(SB.slate500) }
                } else {
                    CardList(items: unpaid, onTap: { s.push(.order($0.id)) }) { o in OrderListRow(order: o, showShop: false) }
                }
            }

            SectionTitle("Recent payments")
            Loaded(id: "p\(shopId)-\(s.version)", fetch: { try await Sb.payments(shopId: shopId) }) { list in
                let recent = Array(list.prefix(10))
                if recent.isEmpty {
                    Card { Text("No payments yet").font(.subheadline).foregroundStyle(SB.slate500) }
                } else {
                    CardList(items: recent) { p in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("\(p.receiptNo) · \(methodLabel(p.method))").fontWeight(.medium)
                                Text("\(date(p.collectedAt)) · \(p.orderNo ?? "On account") · \(p.collectedByName)").font(.caption).foregroundStyle(SB.slate500)
                            }
                            Spacer()
                            Text(inr(p.amount)).fontWeight(.semibold).foregroundStyle(SB.brand700)
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)
                    }
                }
            }
        } footer: {
            HStack(spacing: 12) {
                SecondaryButton("Order", systemImage: "bag") { s.push(.newOrder(shopId: shopId)) }
                PrimaryButton("Collect", systemImage: "wallet.pass") { s.push(.collect(shopId: shopId, orderId: nil)) }
            }
        }
        .refreshable { s.changed() }
    }

    private func load() async {
        do {
            account = try await Sb.outstanding().first { $0.id == shopId }
            loaded = true
            loadError = nil
        } catch is CancellationError {
        } catch {
            if account == nil { loadError = error.localizedDescription }
        }
    }
}
