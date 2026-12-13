import SwiftUI

struct ProfileView: View {
    @Environment(HubSession.self) private var s

    var body: some View {
        let u = s.user
        let initials = u.name.split(separator: " ").prefix(2).compactMap(\.first).map { String($0).uppercased() }.joined()
        Screen("Profile") {
            VStack(spacing: 8) {
                Text(initials)
                    .font(.system(size: 26, weight: .bold))
                    .foregroundStyle(SB.brand800)
                    .frame(width: 72, height: 72)
                    .background(SB.brand100, in: Circle())
                Text(u.name).font(.title3.weight(.bold)).padding(.top, 4)
                Badge(u.roleLabel, tone: "green")
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 16)

            Card {
                MoneyRow(label: "Email", value: u.email)
                if let phone = u.phone { MoneyRow(label: "Phone", value: phone) }
                if let code = u.employeeCode { MoneyRow(label: "Employee code", value: code) }
                if let territory = u.territory { MoneyRow(label: "Territory", value: territory) }
                MoneyRow(label: "Company", value: s.settings.companyName.isEmpty ? "—" : s.settings.companyName)
            }

            SecondaryButton("Sign out", systemImage: "rectangle.portrait.and.arrow.right") { s.signOut() }
                .padding(.top, 24)
            Text("SalesBridge Hub \(Config.appVersion)")
                .font(.caption)
                .foregroundStyle(SB.slate400)
                .frame(maxWidth: .infinity)
                .padding(.top, 16)
        }
    }
}
