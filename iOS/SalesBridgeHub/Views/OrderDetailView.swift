import SwiftUI

struct OrderDetailView: View {
    let id: Int
    @Environment(HubSession.self) private var s
    @State private var order: OrderDetail?
    @State private var loadError: String?
    @State private var busy = false
    @State private var error: String?
    @State private var picking = false
    @State private var confirmCancel = false

    var body: some View {
        Group {
            if let o = order {
                content(o)
            } else {
                Screen("Order") {
                    if let loadError { ErrorBox(message: loadError) { Task { await load() } } } else { LoadingView() }
                }
            }
        }
        .task(id: s.version) { await load() }
    }

    @ViewBuilder
    private func content(_ o: OrderDetail) -> some View {
        let r = o.row
        let st = s.status(r.status)
        let cancelled = st.kind == "cancelled"
        let due = cancelled ? 0 : max(0, r.total - r.paid)
        let cancelStatus = s.settings.statuses.first { $0.kind == "cancelled" }
        // Managers move an order to any other status; cancelling is blocked once it's delivered or has payments.
        let targets = !s.manager ? [] : s.settings.statuses.filter { t in
            t.key != r.status && !(t.kind == "cancelled" && (st.kind == "done" || r.paid > 0))
        }
        // Salespeople may cancel their own unpaid orders while they're still in the first status, if the company allows it.
        let spCancel = !s.manager && s.settings.spCanCancelPending && r.salespersonId == s.user.id
            && r.status == s.settings.statuses.first?.key && r.paid == 0 && cancelStatus != nil

        Screen(r.orderNo, subtitle: dateTime(r.createdAt), showFooter: !targets.isEmpty || spCancel || due > 0.005) {
            if let error { ErrorBox(message: error) }
            Card(action: { s.push(.shop(r.shopId)) }) {
                HStack {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(r.shopName).font(.body.weight(.semibold))
                        let contact = [o.shopAddress ?? r.shopCity, o.shopPhone].compactMap { $0 }.joined(separator: " · ")
                        if !contact.isEmpty { Text(contact).font(.subheadline).foregroundStyle(SB.slate500) }
                        HStack(spacing: 6) {
                            Badge(st.label, tone: st.tone)
                            if !r.warehouseName.isEmpty { Badge(r.warehouseName) }
                        }
                        .padding(.top, 6)
                    }
                    Spacer()
                    Image(systemName: "chevron.right").font(.footnote).foregroundStyle(SB.slate400)
                }
            }
            VStack(alignment: .leading, spacing: 2) {
                if s.manager { Text("By \(r.salespersonName)").foregroundStyle(SB.slate500) }
                if let at = o.deliveredAt { Text("Delivered \(dateTime(at))").foregroundStyle(SB.slate600) }
                if let at = o.cancelledAt { Text("Cancelled \(dateTime(at))").foregroundStyle(SB.rose700) }
            }
            .font(.caption)
            .padding(.top, 8)

            SectionTitle("Items")
            CardList(items: o.items) { line in
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(line.productName).fontWeight(.medium)
                        Text("\(line.quantity) \(line.unit) × \(inr(line.unitPrice)) · \(line.sku)").font(.caption).foregroundStyle(SB.slate500)
                    }
                    Spacer(minLength: 12)
                    Text(inr(line.lineTotal)).fontWeight(.semibold)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }

            Card {
                MoneyRow(label: "Subtotal", value: inr(r.subtotal))
                if r.discount > 0 { MoneyRow(label: "Discount", value: "− \(inr(r.discount))") }
                if let g = o.gst {
                    if g.igst > 0 { MoneyRow(label: "IGST", value: inr(g.igst), muted: true) }
                    if g.cgst > 0 { MoneyRow(label: "CGST", value: inr(g.cgst), muted: true) }
                    if g.sgst > 0 { MoneyRow(label: "SGST", value: inr(g.sgst), muted: true) }
                }
                Divider().padding(.vertical, 4)
                MoneyRow(label: "Total", value: inr(r.total), strong: true)
                if !cancelled {
                    MoneyRow(label: "Paid", value: inr(r.paid), muted: true)
                    if due > 0.005 {
                        MoneyRow(label: "Due", value: inr(due), strong: true, valueColor: SB.amber700)
                    } else {
                        MoneyRow(label: "Fully paid", value: "✓", valueColor: SB.brand700)
                    }
                }
            }
            .padding(.top, 12)

            if let notes = o.notes {
                SectionTitle("Notes")
                Card { Text(notes).font(.subheadline).foregroundStyle(SB.slate700) }
            }
            if !o.payments.isEmpty {
                SectionTitle("Payments")
                CardList(items: o.payments) { p in
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("\(p.receiptNo) · \(methodLabel(p.method))").fontWeight(.medium)
                            Text("\(date(p.collectedAt)) · \(p.collectedByName)" + (p.reference.map { " · \($0)" } ?? "")).font(.caption).foregroundStyle(SB.slate500)
                        }
                        Spacer()
                        Text(inr(p.amount)).fontWeight(.semibold).foregroundStyle(SB.brand700)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                }
            }
        } footer: {
            HStack(spacing: 12) {
                if !targets.isEmpty { SecondaryButton("Change status", systemImage: "arrow.left.arrow.right", busy: busy) { picking = true } }
                if spCancel { SecondaryButton("Cancel order", systemImage: "xmark.circle", danger: true, busy: busy) { confirmCancel = true } }
                if due > 0.005 { PrimaryButton("Collect", systemImage: "wallet.pass") { s.push(.collect(shopId: r.shopId, orderId: r.id)) } }
            }
        }
        .confirmationDialog("Move \(r.orderNo) to", isPresented: $picking, titleVisibility: .visible) {
            ForEach(targets, id: \.key) { t in
                Button(t.label, role: t.kind == "cancelled" ? .destructive : nil) { setStatus(r.id, t) }
            }
            Button("Keep \(st.label)", role: .cancel) {}
        }
        .alert("Cancel \(r.orderNo)?", isPresented: $confirmCancel) {
            Button("Cancel order", role: .destructive) { if let c = cancelStatus { setStatus(r.id, c) } }
            Button("Keep it", role: .cancel) {}
        } message: {
            Text("The stock goes back to \(r.warehouseName.isEmpty ? "the warehouse" : r.warehouseName).")
        }
    }

    private func load() async {
        do {
            order = try await Sb.order(id)
            loadError = nil
        } catch is CancellationError {
        } catch {
            if order == nil { loadError = error.localizedDescription }
        }
    }

    private func setStatus(_ id: Int, _ target: OrderStatus) {
        busy = true
        error = nil
        Task {
            do {
                try await Sb.setStatus(id, target.key)
                toast("Marked \(target.label)")
                s.changed()
            } catch {
                self.error = error.localizedDescription
            }
            busy = false
        }
    }
}
