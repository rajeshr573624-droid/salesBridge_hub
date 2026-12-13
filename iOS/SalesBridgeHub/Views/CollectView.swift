import SwiftUI

struct CollectView: View {
    let shopId: Int
    @Environment(HubSession.self) private var s
    @State private var account: OutstandingRow?
    @State private var unpaid: [OrderRow]?
    @State private var loadError: String?
    @State private var orderId: Int?
    @State private var amount = ""
    @State private var method = "cash"
    @State private var reference = ""
    @State private var notes = ""
    @State private var busy = false
    @State private var error: String?
    @State private var receipt: Payment?

    init(shopId: Int, initialOrderId: Int?) {
        self.shopId = shopId
        _orderId = State(initialValue: initialOrderId)
    }

    var body: some View {
        Group {
            if let receipt {
                ReceiptView(payment: receipt)
            } else if let unpaid {
                form(unpaid)
            } else {
                Screen("Collect payment") {
                    if let loadError { ErrorBox(message: loadError) { Task { await load() } } } else { LoadingView() }
                }
            }
        }
        .task { await load() }
        .onChange(of: orderId) { prefill() }
    }

    private func form(_ unpaid: [OrderRow]) -> some View {
        let value = Double(amount) ?? 0
        let needsRef = s.settings.requireReference && method != "cash"
        return Screen("Collect payment", subtitle: account?.name) {
            if let error { ErrorBox(message: error) }
            if let account {
                Card {
                    HStack {
                        Text("Shop owes").foregroundStyle(SB.slate600)
                        Spacer()
                        Text(inr(account.outstanding)).font(.title3.weight(.bold))
                    }
                }
            }

            SectionTitle("Against")
            VStack(spacing: 0) {
                option("On account", "Not tied to an order", selected: orderId == nil) { orderId = nil }
                ForEach(unpaid) { o in
                    Divider().overlay(SB.slate100).padding(.leading, 48)
                    option(o.orderNo, "\(date(o.createdAt)) · \(inr(o.total - o.paid)) due of \(inr(o.total))", selected: orderId == o.id) { orderId = o.id }
                }
            }
            .background(Color.white, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(SB.slate200))

            SectionTitle("Payment")
            FormField(label: "Amount (₹)", text: $amount, keyboard: .decimalPad)
                .onChange(of: amount) { _, t in
                    let clean = t.filter { $0.isNumber || $0 == "." }
                    if clean != t { amount = clean }
                }
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 8), GridItem(.flexible(), spacing: 8)], spacing: 8) {
                ForEach(methods, id: \.0) { key, label in
                    let on = method == key
                    Button { method = key } label: {
                        Text(label)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(on ? .white : SB.slate700)
                            .frame(maxWidth: .infinity, minHeight: 44)
                            .background(on ? SB.brand600 : Color.white, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(on ? SB.brand600 : SB.slate200))
                    }
                    .buttonStyle(Pressable())
                }
            }
            .padding(.bottom, 12)
            if method != "cash" {
                FormField(label: needsRef ? "Reference (required)" : "Reference", text: $reference,
                          prompt: method == "upi" ? "UPI transaction ID" : method == "cheque" ? "Cheque number" : "Bank reference")
            }
            FormField(label: "Notes (optional)", text: $notes, multiline: true)
        } footer: {
            PrimaryButton("Record \(inr(value))", busy: busy, enabled: value > 0 && (!needsRef || !reference.trimmed.isEmpty)) { record(value) }
        }
    }

    private func option(_ title: String, _ subtitle: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                ZStack {
                    Circle().stroke(selected ? SB.brand600 : SB.slate300, lineWidth: 2).frame(width: 20, height: 20)
                    if selected { Circle().fill(SB.brand600).frame(width: 10, height: 10) }
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).fontWeight(.medium).foregroundStyle(SB.slate900)
                    Text(subtitle).font(.caption).foregroundStyle(SB.slate500)
                }
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .contentShape(Rectangle())
        }
        .buttonStyle(RowPress())
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private func load() async {
        guard unpaid == nil else { return }
        do {
            async let a = Sb.outstanding()
            async let o = Sb.orders(shopId: shopId)
            let (rows, orders) = try await (a, o)
            account = rows.first { $0.id == shopId }
            unpaid = orders.filter { s.status($0.status).kind != "cancelled" && $0.total - $0.paid > 0.005 }
            loadError = nil
            prefill()
        } catch is CancellationError {
        } catch {
            loadError = error.localizedDescription
        }
    }

    /// Prefills the amount with what's due on the chosen order, or the shop's whole balance.
    private func prefill() {
        guard let unpaid else { return }
        let due = unpaid.first { $0.id == orderId }.map { $0.total - $0.paid } ?? account?.outstanding ?? 0
        if due > 0 { amount = plainAmount(round2(due)) }
    }

    private func record(_ value: Double) {
        busy = true
        error = nil
        Task {
            do {
                receipt = try await Sb.createPayment(shopId: shopId, orderId: orderId, amount: round2(value), method: method,
                                                     reference: method == "cash" ? "" : reference.trimmed, notes: notes.trimmed)
                s.changed()
            } catch {
                self.error = error.localizedDescription
            }
            busy = false
        }
    }
}

private struct ReceiptView: View {
    let payment: Payment
    @Environment(HubSession.self) private var s

    var body: some View {
        let p = payment
        Screen("Payment recorded") {
            VStack(spacing: 6) {
                Image(systemName: "checkmark.circle.fill").font(.system(size: 60)).foregroundStyle(SB.brand600)
                Text(inr(p.amount)).font(.system(size: 32, weight: .heavy)).padding(.top, 8)
                Text("received from \(p.shopName)").foregroundStyle(SB.slate600)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 24)
            Card {
                MoneyRow(label: "Receipt", value: p.receiptNo, strong: true)
                MoneyRow(label: "Method", value: methodLabel(p.method))
                if let ref = p.reference { MoneyRow(label: "Reference", value: ref) }
                MoneyRow(label: "Against", value: p.orderNo ?? "On account")
                MoneyRow(label: "Collected by", value: p.collectedByName, muted: true)
                MoneyRow(label: "Time", value: dateTime(p.collectedAt), muted: true)
            }
        } footer: {
            HStack(spacing: 12) {
                SecondaryButton("Shop account") { s.replace(.shop(p.shopId)) }
                PrimaryButton("Done") { s.back() }
            }
        }
        .navigationBarBackButtonHidden()
    }
}
