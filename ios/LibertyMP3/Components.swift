import SwiftUI

struct HarmoniaSearchField: View {
    let placeholder: String
    @Binding var text: String
    var onSubmit: (() -> Void)? = nil
    var onChange: ((String) -> Void)? = nil
    @FocusState private var focused: Bool

    var body: some View {
        HStack(spacing: 10) {
            Image(systemName: "magnifyingglass")
                .foregroundColor(.secondary)
            TextField(placeholder, text: $text)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled(true)
                .submitLabel(.search)
                .focused($focused)
                .onSubmit {
                    focused = false
                    onSubmit?()
                }
                .onChange(of: text) { newValue in
                    onChange?(newValue)
                }
            if !text.isEmpty {
                Button {
                    text = ""
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .foregroundColor(.secondary)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(L("clear_search"))
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 11)
        .background(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(Color.harmoniaCard)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .stroke(Color.harmoniaCardBorder, lineWidth: 1)
        )
    }
}

struct HarmoniaChip: View {
    let title: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(selected ? .semibold : .regular))
                .lineLimit(1)
                .padding(.horizontal, 14)
                .padding(.vertical, 9)
                .background(
                    Capsule().fill(selected ? Color.harmoniaPrimary : Color.harmoniaCard)
                )
                .overlay(
                    Capsule().stroke(selected ? Color.clear : Color.harmoniaCardBorder, lineWidth: 1)
                )
                .foregroundColor(selected ? .white : .primary)
        }
        .buttonStyle(.plain)
    }
}

struct ArtworkView: View {
    let urlString: String
    var size: CGFloat = 56
    var cornerRadius: CGFloat = 14

    var body: some View {
        Group {
            if let url = URL(string: urlString), !urlString.isEmpty {
                AsyncImage(url: url) { phase in
                    switch phase {
                    case .success(let image):
                        image.resizable().scaledToFill()
                    default:
                        placeholder
                    }
                }
            } else {
                placeholder
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: cornerRadius, style: .continuous))
    }

    private var placeholder: some View {
        ZStack {
            LinearGradient(
                colors: [Color.harmoniaPrimary, Color.harmoniaTertiary],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
            Image(systemName: "music.note")
                .font(.system(size: max(14, size * 0.32), weight: .semibold))
                .foregroundColor(.white.opacity(0.9))
        }
    }
}

struct TrackRow: View {
    let track: Track
    var isCurrent: Bool = false
    var isPlaying: Bool = false
    var isFavorite: Bool = false
    var isDownloading: Bool = false
    var isDownloaded: Bool = false
    var showDownload: Bool = true
    let onTap: () -> Void
    var onToggleFavorite: (() -> Void)? = nil
    var onDownload: (() -> Void)? = nil

    var body: some View {
        HStack(spacing: 6) {
            Button(action: onTap) {
                HStack(spacing: 12) {
                    ArtworkView(urlString: track.artworkUrl, size: 56, cornerRadius: 14)
                    VStack(alignment: .leading, spacing: 3) {
                        HStack(spacing: 5) {
                            if isCurrent {
                                Image(systemName: isPlaying ? "waveform" : "speaker.wave.2.fill")
                                    .font(.caption)
                                    .foregroundColor(.harmoniaPrimary)
                            }
                            Text(track.title)
                                .font(.body.weight(.semibold))
                                .lineLimit(1)
                        }
                        Text(track.artist)
                            .font(.subheadline)
                            .foregroundColor(.secondary)
                            .lineLimit(1)
                        Text(subtitle)
                            .font(.caption)
                            .foregroundColor(.secondary)
                            .lineLimit(1)
                    }
                    Spacer(minLength: 0)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)

            if let onToggleFavorite = onToggleFavorite {
                Button(action: onToggleFavorite) {
                    Image(systemName: isFavorite ? "heart.fill" : "heart")
                        .font(.system(size: 19))
                        .foregroundColor(isFavorite ? .pink : .secondary)
                        .frame(width: 34, height: 40)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(isFavorite ? L("remove_favorite") : L("add_favorite"))
            }
            if showDownload, let onDownload = onDownload, !track.fileName.isEmpty {
                Button(action: onDownload) {
                    Group {
                        if isDownloading {
                            ProgressView().scaleEffect(0.75)
                        } else {
                            Image(systemName: isDownloaded ? "checkmark.circle.fill" : "arrow.down.circle")
                                .font(.system(size: 20))
                                .foregroundColor(isDownloaded ? .harmoniaPrimary : .secondary)
                        }
                    }
                    .frame(width: 34, height: 40)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(isDownloaded ? L("downloaded") : L("download"))
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 9)
        .harmoniaCard(cornerRadius: 20)
    }

    private var subtitle: String {
        var parts: [String] = []
        if !track.album.isEmpty { parts.append(track.album) }
        if let duration = track.durationText { parts.append(duration) }
        if parts.isEmpty, track.source != "Internet Archive" { parts.append(track.source) }
        return parts.joined(separator: " · ")
    }
}

struct MiniPlayerView: View {
    @EnvironmentObject var model: AppModel
    let onExpand: () -> Void

    var body: some View {
        MiniPlayerContent(player: model.player, onExpand: onExpand)
    }
}

private struct MiniPlayerContent: View {
    @ObservedObject var player: PlayerController
    let onExpand: () -> Void

    var body: some View {
        if let track = player.currentTrack {
            HStack(spacing: 10) {
                Button(action: onExpand) {
                    HStack(spacing: 10) {
                        ArtworkView(urlString: track.artworkUrl, size: 42, cornerRadius: 12)
                        VStack(alignment: .leading, spacing: 1) {
                            Text(track.title)
                                .font(.subheadline.weight(.semibold))
                                .lineLimit(1)
                            Text(track.artist)
                                .font(.caption)
                                .foregroundColor(.secondary)
                                .lineLimit(1)
                        }
                        Spacer(minLength: 0)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                Button(action: { player.togglePlayPause() }) {
                    Image(systemName: player.isPlaying ? "pause.fill" : "play.fill")
                        .font(.system(size: 18, weight: .semibold))
                        .frame(width: 36, height: 36)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(player.isPlaying ? L("pause") : L("play"))
                Button(action: { player.next() }) {
                    Image(systemName: "forward.fill")
                        .font(.system(size: 15, weight: .semibold))
                        .frame(width: 32, height: 36)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(L("next"))
                if player.isBuffering {
                    ProgressView().scaleEffect(0.7)
                }
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 7)
            .harmoniaCard(cornerRadius: 20)
            .padding(.horizontal, 12)
            .padding(.bottom, 6)
        }
    }
}

struct NowPlayingView: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        NowPlayingContent(player: model.player)
    }
}

private struct NowPlayingContent: View {
    @ObservedObject var player: PlayerController
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack {
            AppBackground()
            ScrollView {
                VStack(spacing: 16) {
                    HStack {
                        Button(action: { dismiss() }) {
                            Image(systemName: "chevron.down")
                                .font(.title3.weight(.semibold))
                                .frame(width: 40, height: 40)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(L("close_player"))
                        Spacer()
                        Text(L("now_playing"))
                            .font(.headline)
                        Spacer()
                        if let track = player.currentTrack,
                           let shareURL = URL(string: track.pageUrl.isEmpty ? track.streamUrl : track.pageUrl) {
                            ShareLink(
                                item: shareURL,
                                subject: Text(L("share_subject", track.title)),
                                message: Text(L("share_message", track.title, track.artist, shareURL.absoluteString))
                            ) {
                                Image(systemName: "square.and.arrow.up")
                                    .font(.system(size: 17, weight: .semibold))
                                    .frame(width: 40, height: 40)
                            }
                            .accessibilityLabel(L("share_track"))
                        } else {
                            Color.clear.frame(width: 40, height: 40)
                        }
                    }
                    if let track = player.currentTrack {
                        ArtworkView(urlString: track.artworkUrl, size: 280, cornerRadius: 28)
                            .shadow(color: .black.opacity(0.2), radius: 20, y: 10)
                            .padding(.top, 8)
                        VStack(spacing: 5) {
                            Text(track.title)
                                .font(.title2.weight(.bold))
                                .multilineTextAlignment(.center)
                                .lineLimit(2)
                            Text(track.artist)
                                .font(.title3)
                                .foregroundColor(.secondary)
                                .multilineTextAlignment(.center)
                                .lineLimit(2)
                            if !track.album.isEmpty {
                                Text(track.album)
                                    .font(.subheadline)
                                    .foregroundColor(.secondary)
                                    .lineLimit(1)
                            }
                        }
                        .padding(.horizontal, 8)

                        if player.duration > 0 {
                            VStack(spacing: 4) {
                                Slider(
                                    value: Binding(
                                        get: { min(max(player.position, 0), max(player.duration, 0.1)) },
                                        set: { player.seek(to: $0) }
                                    ),
                                    in: 0...max(player.duration, 0.1)
                                )
                                .tint(.harmoniaPrimary)
                                HStack {
                                    Text(formatTime(player.position))
                                    Spacer()
                                    Text(formatTime(player.duration))
                                }
                                .font(.caption.monospacedDigit())
                                .foregroundColor(.secondary)
                            }
                        } else {
                            Text(L("live_stream"))
                                .font(.caption.weight(.semibold))
                                .foregroundColor(.harmoniaPrimary)
                        }

                        HStack(spacing: 34) {
                            Button(action: { player.toggleShuffle() }) {
                                Image(systemName: "shuffle")
                                    .font(.title3)
                                    .foregroundColor(player.shuffle ? .harmoniaPrimary : .secondary)
                            }
                            .buttonStyle(.plain)
                            Button(action: { player.previous() }) {
                                Image(systemName: "backward.fill").font(.title2)
                            }
                            .buttonStyle(.plain)
                            Button(action: { player.togglePlayPause() }) {
                                ZStack {
                                    Circle().fill(Color.harmoniaPrimary).frame(width: 68, height: 68)
                                    if player.isBuffering {
                                        ProgressView().tint(.white)
                                    } else {
                                        Image(systemName: player.isPlaying ? "pause.fill" : "play.fill")
                                            .font(.system(size: 28, weight: .bold))
                                            .foregroundColor(.white)
                                    }
                                }
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel(player.isPlaying ? L("pause") : L("play"))
                            Button(action: { player.next() }) {
                                Image(systemName: "forward.fill").font(.title2)
                            }
                            .buttonStyle(.plain)
                            Button(action: { player.cycleRepeatMode() }) {
                                Image(systemName: player.repeatMode == .one ? "repeat.1" : "repeat")
                                    .font(.title3)
                                    .foregroundColor(player.repeatMode == .off ? .secondary : .harmoniaPrimary)
                            }
                            .buttonStyle(.plain)
                        }
                        .padding(.top, 4)

                        if let error = player.errorMessage {
                            Text(error)
                                .font(.footnote)
                                .foregroundColor(.red)
                                .multilineTextAlignment(.center)
                        }
                        if let license = track.licenseUrl, !license.isEmpty, let url = URL(string: license) {
                            Link(L("license"), destination: url)
                                .font(.footnote)
                        }
                    } else {
                        Text(L("nothing_playing"))
                            .foregroundColor(.secondary)
                            .padding(.top, 80)
                    }
                }
                .padding(20)
            }
        }
        .tint(.harmoniaPrimary)
    }

    private func formatTime(_ seconds: Double) -> String {
        guard seconds.isFinite, seconds >= 0 else { return "0:00" }
        let total = Int(seconds)
        let m = total / 60
        let s = total % 60
        if m >= 60 {
            return String(format: "%d:%02d:%02d", m / 60, m % 60, s)
        }
        return String(format: "%d:%02d", m, s)
    }
}

struct EmptyStateView: View {
    let systemImage: String
    let title: String
    let subtitle: String

    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: systemImage)
                .font(.system(size: 40))
                .foregroundColor(.harmoniaPrimary)
            Text(title)
                .font(.headline)
                .multilineTextAlignment(.center)
            Text(subtitle)
                .font(.subheadline)
                .foregroundColor(.secondary)
                .multilineTextAlignment(.center)
        }
        .padding(24)
        .frame(maxWidth: .infinity)
    }
}

struct LoadingStateView: View {
    let text: String
    var body: some View {
        VStack(spacing: 12) {
            ProgressView()
            Text(text)
                .font(.subheadline)
                .foregroundColor(.secondary)
        }
        .padding(24)
        .frame(maxWidth: .infinity)
    }
}

struct ErrorStateView: View {
    let title: String
    let subtitle: String
    let retryTitle: String
    let onRetry: () -> Void

    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: "exclamationmark.triangle")
                .font(.system(size: 36))
                .foregroundColor(.orange)
            Text(title)
                .font(.headline)
            Text(subtitle)
                .font(.subheadline)
                .foregroundColor(.secondary)
                .multilineTextAlignment(.center)
            Button(retryTitle, action: onRetry)
                .buttonStyle(.borderedProminent)
                .tint(.harmoniaPrimary)
        }
        .padding(24)
        .frame(maxWidth: .infinity)
    }
}

struct SectionHeaderView: View {
    let title: String
    var subtitle: String? = nil
    var body: some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title)
                .font(.title3.weight(.bold))
            if let subtitle = subtitle {
                Text(subtitle)
                    .font(.footnote)
                    .foregroundColor(.secondary)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
