import SwiftUI

struct SettingsView: View {
    @EnvironmentObject var model: AppModel
    @EnvironmentObject var language: LanguageStore
    @Environment(\.dismiss) private var dismiss
    @AppStorage("libertymp3_ios_appearance_v1") private var appearance = "system"
    @State private var showDisclaimer = false

    var body: some View {
        NavigationStack {
            ZStack {
                AppBackground()
                ScrollView {
                    VStack(spacing: 14) {
                        appearanceSection
                        languageSection
                        updatesSection
                        legalSection
                        aboutSection
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 8)
                    .padding(.bottom, 24)
                }
            }
            .navigationTitle(L("settings_title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(L("update_close")) { dismiss() }
                        .fontWeight(.semibold)
                }
            }
            .alert(L("warning_title"), isPresented: $showDisclaimer) {
                Button(L("update_ok"), role: .cancel) {}
            } message: {
                Text(L("warning_text_1") + "\n\n" + L("warning_text_2"))
            }
        }
        .tint(.harmoniaPrimary)
    }

    private var appearanceSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            sectionTitle(L("settings_appearance"), subtitle: L("settings_appearance_sub"), icon: "paintbrush.fill")
            HStack(spacing: 8) {
                appearanceButton(value: "system", labelKey: "theme_device", icon: "circle.lefthalf.filled")
                appearanceButton(value: "light", labelKey: "theme_light", icon: "sun.max.fill")
                appearanceButton(value: "dark", labelKey: "theme_dark", icon: "moon.stars.fill")
            }
        }
        .padding(14)
        .harmoniaCard(cornerRadius: 24)
    }

    private func appearanceButton(value: String, labelKey: String, icon: String) -> some View {
        let selected = appearance == value
        return Button(action: {
            withAnimation(.easeInOut(duration: 0.2)) { appearance = value }
        }) {
            VStack(spacing: 6) {
                Image(systemName: icon)
                    .font(.system(size: 18, weight: .semibold))
                Text(L(labelKey))
                    .font(.caption.weight(selected ? .bold : .regular))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 11)
            .background(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(selected ? Color.harmoniaPrimary : Color.harmoniaCard)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .stroke(selected ? Color.clear : Color.harmoniaCardBorder, lineWidth: 1)
            )
            .foregroundColor(selected ? .white : .primary)
        }
        .buttonStyle(.plain)
    }

    private var languageSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            sectionTitle(L("settings_language"), subtitle: L("settings_language_sub"), icon: "globe")
            ForEach(LanguageStore.options, id: \.code) { option in
                Button(action: { language.code = option.code }) {
                    HStack(spacing: 10) {
                        Image(systemName: language.code == option.code ? "largecircle.fill.circle" : "circle")
                            .foregroundColor(language.code == option.code ? .harmoniaPrimary : .secondary)
                        Text(L(option.labelKey))
                            .font(.body.weight(language.code == option.code ? .semibold : .regular))
                            .foregroundColor(.primary)
                        Spacer()
                    }
                    .padding(.vertical, 8)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                if option.code != LanguageStore.options.last?.code {
                    Divider().opacity(0.5)
                }
            }
        }
        .padding(14)
        .harmoniaCard(cornerRadius: 24)
    }

    private var updatesSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            sectionTitle(L("settings_updates_title"), subtitle: L("settings_updates_hint_ios"), icon: "arrow.triangle.2.circlepath")
            updateStatusView
            Button(action: { model.checkForUpdates() }) {
                HStack(spacing: 8) {
                    if case .checking = model.updateState {
                        ProgressView().scaleEffect(0.8)
                    } else {
                        Image(systemName: "arrow.clockwise")
                    }
                    Text(checking ? L("settings_checking_updates") : L("settings_check_updates"))
                        .font(.subheadline.weight(.semibold))
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 11)
            }
            .buttonStyle(.borderedProminent)
            .tint(.harmoniaPrimary)
            .disabled(checking)
        }
        .padding(14)
        .harmoniaCard(cornerRadius: 24)
    }

    private var checking: Bool {
        if case .checking = model.updateState { return true }
        return false
    }

    @ViewBuilder
    private var updateStatusView: some View {
        switch model.updateState {
        case .idle:
            EmptyView()
        case .checking:
            HStack(spacing: 8) {
                ProgressView().scaleEffect(0.8)
                Text(L("update_checking_title"))
                    .font(.footnote)
                    .foregroundColor(.secondary)
            }
        case .upToDate:
            Text(L("update_latest_text", model.currentVersion))
                .font(.footnote)
                .foregroundColor(.secondary)
        case .available(let version, let url):
            VStack(alignment: .leading, spacing: 6) {
                Text(L("update_available_title"))
                    .font(.subheadline.weight(.semibold))
                Text(L("update_available_text", version, model.currentVersion))
                    .font(.footnote)
                    .foregroundColor(.secondary)
                if let url = url {
                    Link(destination: url) {
                        Label(L("update_release_page"), systemImage: "arrow.up.right.square")
                            .font(.subheadline.weight(.semibold))
                    }
                }
            }
        case .error(let message):
            Text(L("update_error_check"))
                .font(.footnote)
                .foregroundColor(.secondary)
            Text(message)
                .font(.caption2)
                .foregroundColor(.secondary)
        }
    }

    private var legalSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            sectionTitle(L("warning_title"), subtitle: nil, icon: "exclamationmark.shield.fill")
            Text(L("warning_banner"))
                .font(.footnote)
                .foregroundColor(.secondary)
            Button(action: { showDisclaimer = true }) {
                Text(L("settings_warning_button"))
                    .font(.subheadline.weight(.semibold))
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
            }
            .buttonStyle(.bordered)
            .tint(.harmoniaPrimary)
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .harmoniaCard(cornerRadius: 24)
    }

    private var aboutSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            sectionTitle(L("settings_about"), subtitle: L("about_version", model.currentVersion), icon: "info.circle.fill")
            Text(L("about_text"))
                .font(.footnote)
                .foregroundColor(.secondary)
                .fixedSize(horizontal: false, vertical: true)
            Text(L("about_note"))
                .font(.caption)
                .foregroundColor(.secondary)
            HStack(spacing: 10) {
                if let archive = URL(string: "https://archive.org/") {
                    Link(destination: archive) {
                        Label(L("about_open_source"), systemImage: "building.columns")
                            .font(.footnote.weight(.semibold))
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(Capsule().fill(Color.harmoniaPrimary.opacity(0.13)))
                    }
                }
                if let github = URL(string: "https://github.com/deaddynastydev/LibertyMP3") {
                    Link(destination: github) {
                        Label(L("about_github"), systemImage: "chevron.left.forwardslash.chevron.right")
                            .font(.footnote.weight(.semibold))
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(Capsule().fill(Color.harmoniaPrimary.opacity(0.13)))
                    }
                }
            }
            .foregroundColor(.harmoniaPrimary)
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .harmoniaCard(cornerRadius: 24)
    }

    private func sectionTitle(_ title: String, subtitle: String?, icon: String) -> some View {
        HStack(spacing: 10) {
            Image(systemName: icon)
                .font(.system(size: 16, weight: .semibold))
                .foregroundColor(.harmoniaPrimary)
                .frame(width: 28)
            VStack(alignment: .leading, spacing: 1) {
                Text(title)
                    .font(.headline)
                if let subtitle = subtitle, !subtitle.isEmpty {
                    Text(subtitle)
                        .font(.caption)
                        .foregroundColor(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
    }
}
