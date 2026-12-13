import Observation
import SwiftUI

@main
struct SalesBridgeHubApp: App {
    var body: some Scene {
        WindowGroup {
            HubRoot().tint(SB.brand600).toastOverlay()
        }
    }
}

enum Tab: Hashable { case home, visits, orders, collections }

enum Route: Hashable {
    case order(Int)
    case newOrder(shopId: Int?)
    case shop(Int)
    case collect(shopId: Int, orderId: Int?)
    case profile
}

/// The signed-in employee, company settings and navigation.
@MainActor
@Observable
final class HubSession {
    let user: User
    let settings: Settings
    var manager: Bool { user.isManager }

    private(set) var version = 0
    var tab: Tab = .home
    var paths: [Tab: [Route]] = [:]
    /// Status filter on the Orders tab: "all" or a status key.
    var ordersFilter = "all"

    init(user: User, settings: Settings) {
        self.user = user
        self.settings = settings
    }

    /// Something changed on the server: screens reload.
    func changed() { version += 1 }

    func path(_ t: Tab) -> Binding<[Route]> {
        Binding(get: { self.paths[t] ?? [] }, set: { self.paths[t] = $0 })
    }

    func select(_ t: Tab) {
        paths[t] = []
        tab = t
    }

    func goOrders(_ status: String?) {
        ordersFilter = status ?? "all"
        select(.orders)
    }

    func push(_ r: Route) { paths[tab, default: []].append(r) }

    func back() {
        if paths[tab]?.isEmpty == false { paths[tab]?.removeLast() }
    }

    func replace(_ r: Route) {
        var p = paths[tab] ?? []
        if !p.isEmpty { p.removeLast() }
        p.append(r)
        paths[tab] = p
    }

    func signOut() { Auth.shared.signOut() }

    func status(_ key: String) -> OrderStatus {
        settings.statuses.first { $0.key == key } ?? OrderStatus(key: key, label: key.capitalized, tone: "slate", kind: "open")
    }
}

struct HubRoot: View {
    @State private var auth = Auth.shared

    var body: some View {
        if auth.signedIn {
            SessionHost().id(auth.email ?? "signed-in")
        } else {
            LoginView(
                appName: "SalesBridge Hub",
                tagline: "Visits, orders and collections for your sales team.",
                systemImage: "point.3.connected.trianglepath.dotted",
                emailPrompt: "you@company.com",
                footer: "Use the email and password you sign in to SalesBridge with. New here? Ask your admin to add you under Settings → Users & Access."
            )
        }
    }
}

/// Loads the employee and the company settings, then shows the tabs.
private struct SessionHost: View {
    @State private var session: HubSession?
    @State private var error: Error?
    @State private var attempt = 0

    var body: some View {
        Group {
            if let session {
                MainTabs().environment(session)
            } else if let error {
                Denied(error: error) { self.error = nil; attempt += 1 }
            } else {
                LoadingView(label: "Signing you in…").frame(maxHeight: .infinity).background(SB.canvas)
            }
        }
        .task(id: attempt) {
            do {
                async let user = Sb.me()
                async let settings = Sb.settings()
                session = HubSession(user: try await user, settings: try await settings)
            } catch is CancellationError {
            } catch {
                self.error = error
            }
        }
    }
}

private struct MainTabs: View {
    @Environment(HubSession.self) private var session

    var body: some View {
        @Bindable var s = session
        TabView(selection: $s.tab) {
            NavigationStack(path: session.path(.home)) { HomeView().hubDestinations() }
                .tabItem { Label("Home", systemImage: "house") }
                .tag(Tab.home)
            NavigationStack(path: session.path(.visits)) { TodayView().hubDestinations() }
                .tabItem { Label("Visits", systemImage: "map") }
                .tag(Tab.visits)
            NavigationStack(path: session.path(.orders)) { OrdersView().hubDestinations() }
                .tabItem { Label("Orders", systemImage: "list.bullet.rectangle.portrait") }
                .tag(Tab.orders)
            NavigationStack(path: session.path(.collections)) { CollectionsView().hubDestinations() }
                .tabItem { Label("Collections", systemImage: "wallet.pass") }
                .tag(Tab.collections)
        }
    }
}

extension View {
    func hubDestinations() -> some View {
        navigationDestination(for: Route.self) { route in
            switch route {
            case .order(let id): OrderDetailView(id: id)
            case .newOrder(let shopId): NewOrderView(initialShopId: shopId)
            case .shop(let id): ShopAccountView(shopId: id)
            case .collect(let shopId, let orderId): CollectView(shopId: shopId, initialOrderId: orderId)
            case .profile: ProfileView()
            }
        }
    }
}

private struct Denied: View {
    let error: Error
    let retry: () -> Void

    var body: some View {
        let denied = (error as? APIError).map { $0.status == 401 || $0.status == 403 } ?? false
        VStack(spacing: 8) {
            Spacer()
            if denied {
                Text("You can't use SalesBridge Hub").font(.title3.weight(.bold))
                Text("This login isn't an active employee of a SalesBridge organization. Ask your admin to add you under Settings → Users & Access.")
                    .font(.subheadline).foregroundStyle(SB.slate600).multilineTextAlignment(.center).padding(.bottom, 12)
            } else {
                ErrorBox(message: error.localizedDescription, retry: retry)
            }
            SecondaryButton("Sign out", systemImage: "rectangle.portrait.and.arrow.right") { Auth.shared.signOut() }
            Spacer()
        }
        .padding(24)
        .background(SB.canvas)
    }
}
