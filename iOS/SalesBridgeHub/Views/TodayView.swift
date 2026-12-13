import SwiftUI

struct TodayView: View {
    @Environment(HubSession.self) private var s
    @Environment(\.openURL) private var openURL
    @State private var plan: [PlanShop]?
    @State private var active: Visit?
    @State private var loadError: String?
    @State private var busyShop: Int?
    @State private var error: String?
    @State private var checkout: Visit?

    private static let heading: DateFormatter = {
        let f = DateFormatter()
        f.dateFormat = "EEEE, d MMM"
        return f
    }()

    var body: some View {
        Screen("Today's visits", subtitle: Self.heading.string(from: Date()), large: true) {
            if let error { ErrorBox(message: error) }
            if let visit = active { ActiveVisitCard(visit: visit) { checkout = visit } }

            if let plan {
                if plan.isEmpty {
                    EmptyState(systemImage: "point.topleft.down.to.point.bottomright.curvepath", title: "No route planned for today",
                               text: "Shops on routes assigned to you for today appear here. Routes are set up in the web app.")
                } else {
                    let done = plan.filter(\.visitedToday).count
                    HStack(spacing: 12) {
                        Meter(fraction: Double(done) / Double(plan.count), fill: SB.brand600, track: SB.slate200)
                        Text("\(done)/\(plan.count) visited").font(.subheadline.weight(.semibold)).foregroundStyle(SB.slate600)
                    }
                    .padding(.bottom, 4)
                    ForEach(routes(plan), id: \.0) { route, shops in
                        SectionTitle(route)
                        ForEach(shops) { shop in shopCard(shop).padding(.bottom, 8) }
                    }
                }
            } else if let loadError {
                ErrorBox(message: loadError) { Task { await load() } }
            } else {
                LoadingView()
            }
        }
        .refreshable { await load() }
        .task(id: s.version) { await load() }
        .sheet(item: $checkout) { visit in
            CheckoutSheet(visit: visit) {
                checkout = nil
                s.changed()
            }
        }
    }

    /// Shops grouped by route, in plan order.
    private func routes(_ plan: [PlanShop]) -> [(String, [PlanShop])] {
        var order: [String] = []
        var groups: [String: [PlanShop]] = [:]
        for shop in plan {
            if groups[shop.routeName] == nil { order.append(shop.routeName) }
            groups[shop.routeName, default: []].append(shop)
        }
        return order.map { ($0, groups[$0] ?? []) }
    }

    private func shopCard(_ shop: PlanShop) -> some View {
        let here = active?.shopId == shop.id
        let ago = daysSince(shop.lastVisitAt)
        return HStack(alignment: .top, spacing: 8) {
            VStack(alignment: .leading, spacing: 3) {
                Button { s.push(.shop(shop.id)) } label: {
                    HStack(spacing: 6) {
                        Text(shop.name).fontWeight(.semibold).foregroundStyle(SB.slate900).lineLimit(1)
                        if shop.visitedToday { Image(systemName: "checkmark.circle.fill").font(.footnote).foregroundStyle(SB.brand600).accessibilityLabel("Visited") }
                    }
                }
                .buttonStyle(.plain)
                Text([shop.ownerName, shop.address ?? shop.city].compactMap { $0 }.joined(separator: " · "))
                    .font(.subheadline).foregroundStyle(SB.slate500).lineLimit(1)
                HStack(spacing: 6) {
                    if shop.outstanding > 0 { Badge("\(inr(shop.outstanding)) due", tone: "amber") }
                    Badge(ago == nil ? "Never visited" : ago == 0 ? "Visited today" : ago == 1 ? "Visited yesterday" : "Visited \(ago ?? 0) days ago")
                }
                .padding(.top, 4)
            }
            Spacer(minLength: 0)
            VStack(alignment: .trailing, spacing: 8) {
                if active == nil {
                    CheckInButton(label: shop.visitedToday ? "Visit again" : "Check in", primary: !shop.visitedToday, busy: busyShop == shop.id) { checkIn(shop) }
                }
                HStack(spacing: 6) {
                    if let phone = shop.ownerPhone, let url = URL(string: "tel:" + phone.filter { !$0.isWhitespace }) {
                        RoundIcon(systemImage: "phone", label: "Call") { openURL(url) }
                    }
                    if let lat = shop.lat, let lng = shop.lng, let url = URL(string: "https://maps.apple.com/?daddr=\(lat),\(lng)") {
                        RoundIcon(systemImage: "arrow.triangle.turn.up.right.diamond", label: "Directions") { openURL(url) }
                    }
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.white, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(here ? SB.brand500 : SB.slate200, lineWidth: here ? 2 : 1))
    }

    private func load() async {
        do {
            async let p = Sb.plan()
            async let a = Sb.activeVisit()
            (plan, active) = try await (p, a)
            loadError = nil
        } catch is CancellationError {
        } catch {
            if plan == nil { loadError = error.localizedDescription }
        }
    }

    /// Checks in with the device's location when allowed; the server decides if a location is required.
    private func checkIn(_ shop: PlanShop) {
        busyShop = shop.id
        error = nil
        Task {
            do {
                let (lat, lng) = await GeoLocation.shared.current()
                try await Sb.checkIn(shopId: shop.id, lat: lat, lng: lng)
                toast("Checked in at \(shop.name)")
                s.changed()
            } catch {
                self.error = error.localizedDescription
            }
            busyShop = nil
        }
    }
}

private struct ActiveVisitCard: View {
    let visit: Visit
    let onCheckout: () -> Void
    @Environment(HubSession.self) private var s

    var body: some View {
        HeroCard {
            Text("CHECKED IN SINCE \(time(visit.checkInAt).uppercased())").font(.caption2.weight(.semibold)).tracking(0.6).foregroundStyle(SB.brand100)
            Text(visit.shopName).font(.title3.weight(.bold)).padding(.top, 2)
            if let city = visit.shopCity { Text(city).font(.subheadline).foregroundStyle(SB.brand100) }
            if visit.orderCount > 0 { Text("\(plural(visit.orderCount, "order")) · \(inr(visit.orderValue))").font(.subheadline).padding(.top, 8) }
            HStack(spacing: 8) {
                heroButton("Order", "bag") { s.push(.newOrder(shopId: visit.shopId)) }
                heroButton("Collect", "wallet.pass") { s.push(.collect(shopId: visit.shopId, orderId: nil)) }
            }
            .padding(.top, 16)
            Button(action: onCheckout) {
                Label("Check out", systemImage: "rectangle.portrait.and.arrow.right")
                    .fontWeight(.semibold)
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(Color.white.opacity(0.4)))
                    .contentShape(Rectangle())
            }
            .buttonStyle(Pressable())
            .padding(.top, 8)
        }
        .padding(.bottom, 16)
    }

    private func heroButton(_ label: String, _ icon: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Label(label, systemImage: icon)
                .fontWeight(.semibold)
                .foregroundStyle(SB.brand800)
                .frame(maxWidth: .infinity, minHeight: 44)
                .background(Color.white, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
        .buttonStyle(Pressable())
    }
}

private struct CheckInButton: View {
    let label: String
    let primary: Bool
    let busy: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 4) {
                if busy {
                    ProgressView().controlSize(.small).tint(primary ? .white : SB.slate600)
                } else if primary {
                    Image(systemName: "mappin.and.ellipse").font(.caption)
                }
                Text(label).font(.footnote.weight(.semibold))
            }
            .foregroundStyle(primary ? .white : SB.slate800)
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(primary ? SB.brand600 : Color.white, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 10, style: .continuous).stroke(primary ? SB.brand600 : SB.slate200))
        }
        .buttonStyle(Pressable())
        .disabled(busy)
    }
}

private struct RoundIcon: View {
    let systemImage: String
    let label: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: systemImage).font(.subheadline).foregroundStyle(SB.slate600)
                .frame(width: 36, height: 36).background(SB.slate100, in: Circle())
        }
        .buttonStyle(Pressable())
        .accessibilityLabel(label)
    }
}

private struct CheckoutSheet: View {
    let visit: Visit
    let onDone: () -> Void
    @Environment(HubSession.self) private var s
    @Environment(\.dismiss) private var dismiss
    @State private var outcome: String
    @State private var notes = ""
    @State private var busy = false
    @State private var error: String?

    init(visit: Visit, onDone: @escaping () -> Void) {
        self.visit = visit
        self.onDone = onDone
        _outcome = State(initialValue: visit.orderCount > 0 ? "order_placed" : "no_order")
    }

    var body: some View {
        NavigationStack {
            Form {
                if let error { Section { Text(error).foregroundStyle(SB.rose700) } }
                Section("Outcome") {
                    Picker("Outcome", selection: $outcome) {
                        ForEach(outcomes, id: \.0) { key, label in Text(label).tag(key) }
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                }
                Section(s.settings.requireCheckoutNotes ? "Notes (required)" : "Notes") {
                    TextField("What happened on this visit?", text: $notes, axis: .vertical).lineLimit(3...6)
                }
            }
            .navigationTitle("Check out of \(visit.shopName)")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    if busy { ProgressView() } else {
                        Button("Check out") { submit() }
                            .fontWeight(.semibold)
                            .disabled(s.settings.requireCheckoutNotes && notes.trimmed.isEmpty)
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
        .interactiveDismissDisabled(busy)
    }

    private func submit() {
        busy = true
        error = nil
        Task {
            do {
                let (lat, lng) = await GeoLocation.shared.current()
                try await Sb.checkOut(id: visit.id, outcome: outcome, notes: notes.trimmed, lat: lat, lng: lng)
                toast("Checked out")
                onDone()
            } catch {
                self.error = error.localizedDescription
                busy = false
            }
        }
    }
}
