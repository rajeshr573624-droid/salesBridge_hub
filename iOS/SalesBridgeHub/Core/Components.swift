import Observation
import SwiftUI

// MARK: - Screen

/// A scrolling screen on the canvas background, with an optional pinned footer (buttons).
struct Screen<Content: View, Footer: View>: View {
    let title: String
    var subtitle: String?
    /// Large title, for a tab's first screen.
    var large: Bool
    var showFooter: Bool
    @ViewBuilder var content: () -> Content
    @ViewBuilder var footer: () -> Footer

    init(_ title: String, subtitle: String? = nil, large: Bool = false, showFooter: Bool = true, @ViewBuilder content: @escaping () -> Content, @ViewBuilder footer: @escaping () -> Footer) {
        self.title = title
        self.subtitle = subtitle
        self.large = large
        self.showFooter = showFooter
        self.content = content
        self.footer = footer
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                if large, let subtitle {
                    Text(subtitle).font(.subheadline.weight(.medium)).foregroundStyle(SB.slate500).padding(.bottom, 12)
                }
                content()
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 32)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(SB.canvas)
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(large ? .large : .inline)
        .toolbar {
            if !large, let subtitle {
                ToolbarItem(placement: .principal) {
                    VStack(spacing: 1) {
                        Text(title).font(.headline).lineLimit(1)
                        Text(subtitle).font(.caption).foregroundStyle(SB.slate500).lineLimit(1)
                    }
                }
            }
        }
        .safeAreaInset(edge: .bottom) {
            if showFooter && Footer.self != EmptyView.self {
                VStack(spacing: 0) {
                    Divider()
                    footer().padding(.horizontal, 16).padding(.vertical, 12)
                }
                .background(Color.white)
            }
        }
    }
}

extension Screen where Footer == EmptyView {
    init(_ title: String, subtitle: String? = nil, large: Bool = false, @ViewBuilder content: @escaping () -> Content) {
        self.init(title, subtitle: subtitle, large: large, showFooter: false, content: content, footer: { EmptyView() })
    }
}

// MARK: - Cards and lists

/// White rounded card with a hairline border.
struct Card<Content: View>: View {
    var padding: CGFloat = 16
    var action: (() -> Void)?
    @ViewBuilder var content: () -> Content

    var body: some View {
        if let action {
            Button(action: action) { box.contentShape(Rectangle()) }.buttonStyle(Pressable())
        } else {
            box
        }
    }

    private var box: some View {
        VStack(alignment: .leading, spacing: 0) { content() }
            .padding(padding)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.white, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(SB.slate200))
    }
}

/// Rows in one white card, separated by hairlines; rows are tappable when `onTap` is set.
struct CardList<Item: Identifiable, Row: View>: View {
    let items: [Item]
    var onTap: ((Item) -> Void)?
    @ViewBuilder var row: (Item) -> Row

    var body: some View {
        LazyVStack(spacing: 0) {
            ForEach(Array(items.enumerated()), id: \.element.id) { index, item in
                VStack(spacing: 0) {
                    if index > 0 { Divider().overlay(SB.slate100).padding(.horizontal, 16) }
                    if let onTap {
                        Button { onTap(item) } label: { row(item).contentShape(Rectangle()) }.buttonStyle(RowPress())
                    } else {
                        row(item)
                    }
                }
            }
        }
        .background(Color.white)
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }
}

/// A thin progress bar (credit used, visits done).
struct Meter: View {
    let fraction: Double
    var fill: Color = .white
    var track: Color = Color.white.opacity(0.2)

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .leading) {
                Capsule().fill(track)
                Capsule().fill(fill).frame(width: geo.size.width * min(max(fraction, 0), 1))
            }
        }
        .frame(height: 8)
    }
}

/// Gradient summary card at the top of a screen.
struct HeroCard<Content: View>: View {
    @ViewBuilder var content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 2) { content() }
            .padding(20)
            .frame(maxWidth: .infinity, alignment: .leading)
            .foregroundStyle(.white)
            .background(SB.hero, in: RoundedRectangle(cornerRadius: 24, style: .continuous))
    }
}

struct SectionTitle: View {
    let text: String
    var actionLabel: String?
    var action: (() -> Void)?

    init(_ text: String, actionLabel: String? = nil, action: (() -> Void)? = nil) {
        self.text = text
        self.actionLabel = actionLabel
        self.action = action
    }

    var body: some View {
        HStack {
            Text(text.uppercased()).font(.caption.weight(.semibold)).tracking(0.6).foregroundStyle(SB.slate500)
            Spacer()
            if let actionLabel, let action {
                Button(actionLabel, action: action).font(.subheadline.weight(.semibold)).foregroundStyle(SB.brand700)
            }
        }
        .padding(.top, 22)
        .padding(.bottom, 8)
    }
}

struct Badge: View {
    let label: String
    var tone = "slate"

    init(_ label: String, tone: String = "slate") {
        self.label = label
        self.tone = tone
    }

    var body: some View {
        let colors = SB.tone(tone)
        Text(label)
            .font(.caption.weight(.semibold))
            .lineLimit(1)
            .foregroundStyle(colors.fg)
            .padding(.horizontal, 10)
            .padding(.vertical, 3)
            .background(colors.bg, in: Capsule())
    }
}

struct MoneyRow: View {
    let label: String
    let value: String
    var strong = false
    var muted = false
    var valueColor: Color?

    var body: some View {
        HStack {
            Text(label).foregroundStyle(muted ? SB.slate500 : SB.slate800)
            Spacer(minLength: 12)
            Text(value).foregroundStyle(valueColor ?? (muted ? SB.slate500 : SB.slate900)).multilineTextAlignment(.trailing)
        }
        .font(strong ? .body.weight(.bold) : .subheadline)
        .padding(.vertical, 5)
    }
}

// MARK: - Buttons

struct PrimaryButton: View {
    let title: String
    var systemImage: String?
    var busy = false
    var enabled = true
    let action: () -> Void

    init(_ title: String, systemImage: String? = nil, busy: Bool = false, enabled: Bool = true, action: @escaping () -> Void) {
        self.title = title
        self.systemImage = systemImage
        self.busy = busy
        self.enabled = enabled
        self.action = action
    }

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if busy { ProgressView().tint(.white) } else if let systemImage { Image(systemName: systemImage) }
                Text(title).fontWeight(.semibold).lineLimit(1)
            }
            .frame(maxWidth: .infinity, minHeight: 50)
            .foregroundStyle(.white)
            .background(enabled ? SB.brand600 : SB.brand200, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(Pressable())
        .disabled(!enabled || busy)
    }
}

struct SecondaryButton: View {
    let title: String
    var systemImage: String?
    var danger = false
    var busy = false
    let action: () -> Void

    init(_ title: String, systemImage: String? = nil, danger: Bool = false, busy: Bool = false, action: @escaping () -> Void) {
        self.title = title
        self.systemImage = systemImage
        self.danger = danger
        self.busy = busy
        self.action = action
    }

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                if busy { ProgressView() } else if let systemImage { Image(systemName: systemImage) }
                Text(title).fontWeight(.semibold).lineLimit(1)
            }
            .frame(maxWidth: .infinity, minHeight: 50)
            .foregroundStyle(danger ? SB.rose700 : SB.slate800)
            .background(danger ? SB.rose50 : Color.white, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(danger ? SB.rose200 : SB.slate200))
            .contentShape(Rectangle())
        }
        .buttonStyle(Pressable())
        .disabled(busy)
    }
}

/// Small pill button (Reorder, Call…).
struct PillButton: View {
    let title: String
    let systemImage: String
    var foreground = SB.brand700
    var background = SB.brand50
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Label(title, systemImage: systemImage)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(foreground)
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(background, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
        .buttonStyle(Pressable())
    }
}

struct Pressable: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.opacity(configuration.isPressed ? 0.75 : 1).scaleEffect(configuration.isPressed ? 0.98 : 1)
    }
}

struct RowPress: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.background(configuration.isPressed ? SB.slate100 : Color.clear)
    }
}

// MARK: - Inputs

struct FormField: View {
    let label: String
    @Binding var text: String
    var prompt: String?
    var secure = false
    var keyboard: UIKeyboardType = .default
    var multiline = false

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label).font(.subheadline.weight(.medium)).foregroundStyle(SB.slate700)
            Group {
                if secure {
                    SecureField(prompt ?? "", text: $text)
                } else if multiline {
                    TextField(prompt ?? "", text: $text, axis: .vertical).lineLimit(3...6)
                } else {
                    TextField(prompt ?? "", text: $text)
                }
            }
            .keyboardType(keyboard)
            .textInputAutocapitalization(keyboard == .default && !secure ? .sentences : .never)
            .autocorrectionDisabled(keyboard != .default || secure)
            .padding(.horizontal, 14)
            .padding(.vertical, 13)
            .background(Color.white, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(SB.slate200))
        }
        .padding(.bottom, 12)
    }
}

struct SearchField: View {
    @Binding var text: String
    let prompt: String

    var body: some View {
        HStack(spacing: 10) {
            Image(systemName: "magnifyingglass").foregroundStyle(SB.slate400)
            TextField(prompt, text: $text).autocorrectionDisabled()
            if !text.isEmpty {
                Button { text = "" } label: { Image(systemName: "xmark.circle.fill").foregroundStyle(SB.slate300) }.buttonStyle(.plain)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(Color.white, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(SB.slate200))
    }
}

/// Horizontally scrolling filter chips.
struct Chips<T: Hashable>: View {
    let options: [(T, String)]
    @Binding var selection: T

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(options.indices, id: \.self) { i in
                    let (value, label) = options[i]
                    let on = value == selection
                    Button { selection = value } label: {
                        Text(label)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(on ? .white : SB.slate700)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 9)
                            .background(on ? SB.brand600 : Color.white, in: Capsule())
                            .overlay(Capsule().stroke(on ? SB.brand600 : SB.slate200))
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(.vertical, 1)
        }
    }
}

/// "Add" until something is added, then − n +.
struct QtyStepper: View {
    let value: Int
    var max: Int?
    let onChange: (Int) -> Void

    var body: some View {
        if value <= 0 {
            Button { onChange(1) } label: {
                Text("Add").font(.subheadline.weight(.semibold)).foregroundStyle(SB.brand700)
                    .frame(width: 76, height: 38)
                    .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(SB.slate200))
            }
            .buttonStyle(Pressable())
            .disabled(max.map { $0 <= 0 } ?? false)
        } else {
            HStack(spacing: 0) {
                step("minus") { onChange(value - 1) }
                Text("\(value)").font(.subheadline.weight(.bold)).foregroundStyle(SB.brand900).frame(minWidth: 30)
                step("plus") { onChange(value + 1) }.disabled(max.map { value >= $0 } ?? false)
            }
            .background(SB.brand50, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(SB.brand500))
        }
    }

    private func step(_ icon: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon).font(.footnote.weight(.bold)).foregroundStyle(SB.brand700).frame(width: 38, height: 38)
        }
        .buttonStyle(.plain)
    }
}

// MARK: - States

struct ErrorBox: View {
    let message: String
    var retry: (() -> Void)?

    var body: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: "exclamationmark.circle").foregroundStyle(SB.rose700)
            VStack(alignment: .leading, spacing: 6) {
                Text(message).font(.subheadline).foregroundStyle(SB.rose800)
                if let retry { Button("Try again", action: retry).font(.subheadline.weight(.semibold)).foregroundStyle(SB.rose700) }
            }
            Spacer(minLength: 0)
        }
        .padding(14)
        .background(SB.rose50, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 14, style: .continuous).stroke(SB.rose200))
        .padding(.bottom, 12)
    }
}

struct LoadingView: View {
    var label = "Loading…"

    var body: some View {
        VStack(spacing: 12) {
            ProgressView()
            Text(label).font(.subheadline).foregroundStyle(SB.slate500)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 48)
    }
}

struct EmptyState<Action: View>: View {
    let systemImage: String
    let title: String
    var text: String?
    @ViewBuilder var action: () -> Action

    var body: some View {
        VStack(spacing: 8) {
            Image(systemName: systemImage).font(.system(size: 30)).foregroundStyle(SB.slate300).padding(.bottom, 4)
            Text(title).font(.headline).foregroundStyle(SB.slate800).multilineTextAlignment(.center)
            if let text { Text(text).font(.subheadline).foregroundStyle(SB.slate500).multilineTextAlignment(.center) }
            action().padding(.top, 8)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 32)
        .padding(.horizontal, 16)
    }
}

extension EmptyState where Action == EmptyView {
    init(systemImage: String, title: String, text: String? = nil) {
        self.init(systemImage: systemImage, title: title, text: text, action: { EmptyView() })
    }
}

struct Notice: View {
    let text: String
    var foreground = SB.amber800
    var background = SB.amber50

    var body: some View {
        Text(text)
            .font(.subheadline)
            .foregroundStyle(foreground)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .background(background, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }
}

/// Loads data for a part of a screen, reloading when `id` changes; shows a spinner or an error with retry.
struct Loaded<T, Content: View>: View {
    let id: AnyHashable
    let fetch: () async throws -> T
    @ViewBuilder var content: (T) -> Content

    @State private var data: T?
    @State private var error: String?
    @State private var attempt = 0

    init(id: AnyHashable = 0, fetch: @escaping () async throws -> T, @ViewBuilder content: @escaping (T) -> Content) {
        self.id = id
        self.fetch = fetch
        self.content = content
    }

    var body: some View {
        Group {
            if let data {
                content(data)
            } else if let error {
                ErrorBox(message: error) { self.error = nil; attempt += 1 }
            } else {
                LoadingView()
            }
        }
        .task(id: LoadKey(id: id, attempt: attempt)) {
            do {
                data = try await fetch()
                error = nil
            } catch is CancellationError {
            } catch {
                if data == nil { self.error = error.localizedDescription }
            }
        }
    }
}

struct LoadKey: Equatable {
    let id: AnyHashable
    let attempt: Int
}

// MARK: - Toast

/// A short message at the bottom of the screen.
@MainActor
@Observable
final class Toaster {
    static let shared = Toaster()
    private(set) var message: String?
    @ObservationIgnored private var hide: Task<Void, Never>?

    func show(_ text: String) {
        withAnimation { message = text }
        hide?.cancel()
        hide = Task {
            try? await Task.sleep(nanoseconds: 2_400_000_000)
            if !Task.isCancelled { withAnimation { message = nil } }
        }
    }
}

func toast(_ text: String) { Task { @MainActor in Toaster.shared.show(text) } }

struct ToastOverlay: ViewModifier {
    @State private var toaster = Toaster.shared

    func body(content: Content) -> some View {
        content.overlay(alignment: .bottom) {
            if let message = toaster.message {
                Text(message)
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 18)
                    .padding(.vertical, 12)
                    .background(SB.slate900.opacity(0.92), in: Capsule())
                    .padding(.bottom, 96)
                    .padding(.horizontal, 24)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                    .allowsHitTesting(false)
            }
        }
    }
}

extension View {
    func toastOverlay() -> some View { modifier(ToastOverlay()) }
}
