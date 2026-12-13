import SwiftUI

/// Email + password sign-in with Firebase Auth, on a brand gradient header.
struct LoginView: View {
    let appName: String
    let tagline: String
    let systemImage: String
    let emailPrompt: String
    let footer: String
    var demoLabel: String?
    var onDemo: (() -> Void)?

    @State private var email = ""
    @State private var password = ""
    @State private var busy = false
    @State private var error: String?
    @State private var notice: String?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                VStack(alignment: .leading, spacing: 10) {
                    Image(systemName: systemImage)
                        .font(.system(size: 30, weight: .semibold))
                        .foregroundStyle(.white)
                        .frame(width: 64, height: 64)
                        .background(Color.white.opacity(0.18), in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                        .padding(.bottom, 12)
                    Text(appName).font(.largeTitle.weight(.bold)).foregroundStyle(.white)
                    Text(tagline).font(.body).foregroundStyle(SB.brand100)
                }
                .padding(.horizontal, 24)
                .padding(.top, 72)
                .padding(.bottom, 48)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(LinearGradient(colors: [SB.brand500, SB.brand800], startPoint: .topLeading, endPoint: .bottomTrailing))

                VStack(alignment: .leading, spacing: 0) {
                    if let error { ErrorBox(message: error) }
                    if let notice { Notice(text: notice, foreground: SB.brand800, background: SB.brand50).padding(.bottom, 12) }
                    FormField(label: "Email", text: $email, prompt: emailPrompt, keyboard: .emailAddress)
                    FormField(label: "Password", text: $password, secure: true)
                    PrimaryButton("Sign in", busy: busy, enabled: !email.trimmed.isEmpty && !password.isEmpty) { signIn() }
                        .padding(.top, 4)
                    Button("Forgot password?") { reset() }
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(SB.brand700)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 16)
                        .disabled(busy)

                    if let onDemo, let demoLabel {
                        HStack(spacing: 12) {
                            Rectangle().fill(SB.slate200).frame(height: 1)
                            Text("or").font(.caption).foregroundStyle(SB.slate400)
                            Rectangle().fill(SB.slate200).frame(height: 1)
                        }
                        .padding(.vertical, 12)
                        SecondaryButton(demoLabel, systemImage: "sparkles", action: onDemo)
                    }
                    Text(footer)
                        .font(.footnote)
                        .foregroundStyle(SB.slate500)
                        .multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity)
                        .padding(.top, 24)
                }
                .padding(24)
                .background(Color.white, in: UnevenRoundedRectangle(topLeadingRadius: 28, topTrailingRadius: 28, style: .continuous))
                .offset(y: -24)
            }
        }
        .scrollDismissesKeyboard(.interactively)
        .background(alignment: .top) { SB.brand600.frame(height: 300).ignoresSafeArea() }
        .background(Color.white)
        .ignoresSafeArea(edges: .top)
    }

    private func signIn() {
        busy = true
        error = nil
        notice = nil
        Task {
            do { try await Auth.shared.signIn(email: email, password: password) } catch { self.error = error.localizedDescription }
            busy = false
        }
    }

    private func reset() {
        error = nil
        notice = nil
        Task {
            do {
                try await Auth.shared.sendPasswordReset(email: email)
                notice = "We've emailed a link to reset your password to \(email.trimmed)."
            } catch { self.error = error.localizedDescription }
        }
    }
}
