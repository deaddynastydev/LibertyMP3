import SwiftUI
import UIKit

extension Color {
    static let harmoniaPrimary = Color(red: 0.27, green: 0.36, blue: 0.66)
    static let harmoniaSecondary = Color(red: 0.44, green: 0.36, blue: 0.68)
    static let harmoniaTertiary = Color(red: 0.66, green: 0.36, blue: 0.66)

    static let harmoniaCard = Color(uiColor: UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.14, green: 0.15, blue: 0.24, alpha: 0.94)
            : UIColor(white: 1.0, alpha: 0.84)
    })

    static let harmoniaCardBorder = Color(uiColor: UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(white: 1.0, alpha: 0.10)
            : UIColor(red: 0.78, green: 0.81, blue: 0.90, alpha: 0.9)
    })

    static let harmoniaBackgroundTop = Color(uiColor: UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.05, green: 0.06, blue: 0.12, alpha: 1.0)
            : UIColor(red: 0.92, green: 0.94, blue: 0.99, alpha: 1.0)
    })

    static let harmoniaBackgroundBottom = Color(uiColor: UIColor { trait in
        trait.userInterfaceStyle == .dark
            ? UIColor(red: 0.10, green: 0.08, blue: 0.18, alpha: 1.0)
            : UIColor(red: 0.91, green: 0.89, blue: 0.98, alpha: 1.0)
    })
}

struct AppBackground: View {
    var body: some View {
        LinearGradient(
            colors: [.harmoniaBackgroundTop, .harmoniaBackgroundBottom],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
        .ignoresSafeArea()
    }
}

extension View {
    func harmoniaCard(cornerRadius: CGFloat = 20) -> some View {
        self
            .background(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .fill(Color.harmoniaCard)
            )
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
                    .stroke(Color.harmoniaCardBorder, lineWidth: 1)
            )
    }
}

/// In-app language selection. Mirrors the Android language options: system, English,
/// Russian, Portuguese (Brazil) and Simplified Chinese.
struct LanguageOption: Identifiable, Equatable {
    let id: String
    let labelKey: String
}

final class LanguageStore: ObservableObject {
    static let shared = LanguageStore()

    static let options: [LanguageOption] = [
        LanguageOption(id: "system", labelKey: "language_system"),
        LanguageOption(id: "en", labelKey: "language_english"),
        LanguageOption(id: "ru", labelKey: "language_russian"),
        LanguageOption(id: "pt-BR", labelKey: "language_portuguese"),
        LanguageOption(id: "zh-Hans", labelKey: "language_chinese")
    ]

    @Published var code: String {
        didSet {
            guard oldValue != code else { return }
            UserDefaults.standard.set(code, forKey: "libertymp3_ios_language_v1")
            rebuildBundle()
        }
    }

    private var bundle: Bundle = .main

    private init() {
        code = UserDefaults.standard.string(forKey: "libertymp3_ios_language_v1") ?? "system"
        rebuildBundle()
    }

    private func rebuildBundle() {
        let resolved: String
        if code == "system" {
            let preferred = Locale.preferredLanguages.first ?? "en"
            if preferred.hasPrefix("ru") {
                resolved = "ru"
            } else if preferred.hasPrefix("pt") {
                resolved = "pt-BR"
            } else if preferred.hasPrefix("zh") {
                resolved = "zh-Hans"
            } else {
                resolved = "en"
            }
        } else {
            resolved = code
        }
        if let path = Bundle.main.path(forResource: resolved, ofType: "lproj"), let found = Bundle(path: path) {
            bundle = found
        } else {
            bundle = .main
        }
    }

    func localized(_ key: String) -> String {
        bundle.localizedString(forKey: key, value: nil, table: nil)
    }

    func format(_ key: String, _ args: [CVarArg]) -> String {
        let locale = code == "system" ? Locale.current : Locale(identifier: code)
        return String(format: localized(key), locale: locale, arguments: args)
    }
}

func L(_ key: String) -> String {
    LanguageStore.shared.localized(key)
}

func L(_ key: String, _ args: CVarArg...) -> String {
    LanguageStore.shared.format(key, args)
}

func localizedCategory(_ category: FeedCategory) -> String {
    L(category.labelKey)
}

func hideKeyboard() {
    UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
}
