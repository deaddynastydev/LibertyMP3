import SwiftUI

struct SoundWaveView: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                header
                WaveBanner(
                    personalized: model.wavePersonalized,
                    hasTracks: !model.waveTracks.isEmpty && !model.waveLoading,
                    onPlay: { model.player.play(tracks: model.waveTracks, startIndex: 0) }
                )
                if model.waveLoading && model.waveTracks.isEmpty {
                    LoadingStateView(text: L("for_you_loading"))
                } else if let error = model.waveError, model.waveTracks.isEmpty {
                    ErrorStateView(
                        title: L("error_title"),
                        subtitle: error == "empty" ? L("for_you_empty_subtitle") : error,
                        retryTitle: L("retry"),
                        onRetry: { model.refreshWave() }
                    )
                } else if model.waveTracks.isEmpty {
                    EmptyStateView(
                        systemImage: "waveform.path",
                        title: L("for_you_empty_title"),
                        subtitle: L("for_you_empty_subtitle")
                    )
                } else {
                    profileCard
                    insightsCard
                    if model.waveExternalCount > 0 {
                        Text(L("for_you_external_note", model.waveExternalCount, model.waveTracks.count))
                            .font(.caption)
                            .foregroundColor(.secondary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    ForEach(Array(model.waveTracks.enumerated()), id: \.element.id) { index, track in
                        TrackRow(
                            track: track,
                            isCurrent: model.player.currentTrack?.id == track.id,
                            isPlaying: model.player.isPlaying,
                            isFavorite: model.isFavorite(track),
                            isDownloading: model.downloadProgress[track.id] != nil,
                            isDownloaded: model.isDownloaded(track),
                            onTap: { model.player.play(tracks: model.waveTracks, startIndex: index) },
                            onToggleFavorite: { model.toggleFavorite(track) },
                            onDownload: { model.toggleDownload(track) }
                        )
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 86)
        }
        .background(AppBackground())
    }

    private var header: some View {
        HStack(alignment: .center, spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(L("for_you_title"))
                    .font(.largeTitle.weight(.heavy))
                Text(L("for_you_subtitle"))
                    .font(.caption)
                    .foregroundColor(.secondary)
                    .lineLimit(2)
            }
            Spacer(minLength: 4)
            Button(action: { model.refreshWave() }) {
                Group {
                    if model.waveRefreshing {
                        ProgressView().scaleEffect(0.8)
                    } else {
                        Image(systemName: "arrow.clockwise")
                            .font(.system(size: 16, weight: .semibold))
                    }
                }
                .frame(width: 40, height: 40)
                .background(Circle().fill(Color.harmoniaCard))
                .overlay(Circle().stroke(Color.harmoniaCardBorder, lineWidth: 1))
            }
            .buttonStyle(.plain)
            .disabled(model.waveLoading || model.waveRefreshing)
            .accessibilityLabel(L("for_you_refresh"))
        }
    }

    private var profileCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                Image(systemName: model.wavePersonalized ? "sparkles" : "wand.and.stars")
                    .foregroundColor(.harmoniaPrimary)
                Text(L("for_you_profile_title"))
                    .font(.headline)
            }
            Text(L("for_you_profile_counts", model.favorites.count, model.downloads.count))
                .font(.caption)
                .foregroundColor(.secondary)
            Text(model.wavePersonalized ? L("for_you_profile_text") : L("for_you_cold_text"))
                .font(.footnote)
                .foregroundColor(.secondary)
                .fixedSize(horizontal: false, vertical: true)
            if !model.wavePersonalized {
                Button(action: { model.refreshWave() }) {
                    HStack(spacing: 6) {
                        Image(systemName: "play.fill").font(.caption)
                        Text(L("for_you_play_all")).font(.subheadline.weight(.semibold))
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                }
                .buttonStyle(.borderedProminent)
                .tint(.harmoniaPrimary)
                .disabled(model.waveTracks.isEmpty)
            }
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .harmoniaCard(cornerRadius: 24)
    }

    @ViewBuilder
    private var insightsCard: some View {
        if model.wavePersonalized && (!model.waveTopArtists.isEmpty || !model.waveTopGenres.isEmpty || !model.waveSources.isEmpty) {
            VStack(alignment: .leading, spacing: 10) {
                if !model.waveTopArtists.isEmpty {
                    tagSection(title: L("for_you_top_artists"), items: model.waveTopArtists, tint: .harmoniaSecondary)
                }
                if !model.waveTopGenres.isEmpty {
                    tagSection(
                        title: L("for_you_top_genres"),
                        items: model.waveTopGenres.map { id in
                            if let category = FeedCatalog.category(byId: id) { return localizedCategory(category) }
                            return id
                        },
                        tint: .harmoniaPrimary
                    )
                }
                if !model.waveSources.isEmpty {
                    tagSection(title: L("for_you_sources_title"), items: model.waveSources, tint: .harmoniaTertiary)
                }
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .harmoniaCard(cornerRadius: 24)
        }
    }

    private func tagSection(title: String, items: [String], tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title)
                .font(.caption.weight(.semibold))
                .foregroundColor(.secondary)
            FlowLayout(spacing: 6) {
                ForEach(Array(items.enumerated()), id: \.offset) { _, item in
                    Text(item)
                        .font(.caption.weight(.medium))
                        .foregroundColor(tint)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(Capsule().fill(tint.opacity(0.14)))
                }
            }
        }
    }
}

private struct WaveBanner: View {
    let personalized: Bool
    let hasTracks: Bool
    let onPlay: () -> Void

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 28, style: .continuous)
                .fill(
                    LinearGradient(
                        colors: [Color.harmoniaPrimary, Color.harmoniaTertiary],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                )
            AnimatedWaveformView()
                .stroke(Color.white.opacity(0.35), lineWidth: 2)
                .frame(height: 110)
                .offset(y: 34)
                .clipped()
                .allowsHitTesting(false)
            VStack(alignment: .leading, spacing: 8) {
                Text(personalized ? L("for_you_wave_badge_personal") : L("for_you_wave_badge_cold"))
                    .font(.caption2.weight(.bold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(Capsule().fill(Color.white.opacity(0.22)))
                Text(personalized ? L("for_you_wave_hero_personal") : L("for_you_wave_hero_cold"))
                    .font(.headline.weight(.bold))
                    .foregroundColor(.white)
                    .fixedSize(horizontal: false, vertical: true)
                Button(action: onPlay) {
                    HStack(spacing: 6) {
                        Image(systemName: "play.fill")
                        Text(L("for_you_play_all")).fontWeight(.semibold)
                    }
                    .foregroundColor(.harmoniaPrimary)
                    .padding(.horizontal, 18)
                    .padding(.vertical, 10)
                    .background(Capsule().fill(Color.white.opacity(hasTracks ? 1 : 0.55)))
                }
                .buttonStyle(.plain)
                .disabled(!hasTracks)
                .padding(.top, 2)
            }
            .padding(20)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .frame(minHeight: 178)
        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
    }
}

private struct AnimatedWaveform: Shape {
    var phase: Double = 0

    var animatableData: Double {
        get { phase }
        set { phase = newValue }
    }

    func path(in rect: CGRect) -> Path {
        var path = Path()
        let midY = rect.midY
        let amplitude = rect.height * 0.32
        let steps = 80
        for i in 0...steps {
            let progress = Double(i) / Double(steps)
            let x = rect.minX + rect.width * progress
            let y = midY + amplitude * sin(progress * .pi * 6 + phase) * sin(progress * .pi)
            if i == 0 {
                path.move(to: CGPoint(x: x, y: y))
            } else {
                path.addLine(to: CGPoint(x: x, y: y))
            }
        }
        return path
    }
}

private struct AnimatedWaveformView: View {
    @State private var phase: Double = 0

    var body: some View {
        AnimatedWaveform(phase: phase)
            .onAppear {
                withAnimation(.linear(duration: 5).repeatForever(autoreverses: false)) {
                    phase = .pi * 2
                }
            }
    }
}

/// Simple wrapping layout for chips and tags (iOS 16+).
struct FlowLayout: Layout {
    var spacing: CGFloat = 6

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let maxWidth = proposal.width ?? .infinity
        var x: CGFloat = 0
        var y: CGFloat = 0
        var rowHeight: CGFloat = 0
        var maxRowWidth: CGFloat = 0
        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if x > 0 && x + size.width > maxWidth {
                x = 0
                y += rowHeight + spacing
                rowHeight = 0
            }
            x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
            maxRowWidth = max(maxRowWidth, x - spacing)
        }
        return CGSize(width: min(maxWidth, maxRowWidth), height: y + rowHeight)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let maxWidth = bounds.width
        var x: CGFloat = 0
        var y: CGFloat = 0
        var rowHeight: CGFloat = 0
        for subview in subviews {
            let size = subview.sizeThatFits(.unspecified)
            if x > 0 && x + size.width > maxWidth {
                x = 0
                y += rowHeight + spacing
                rowHeight = 0
            }
            subview.place(
                at: CGPoint(x: bounds.minX + x, y: bounds.minY + y),
                proposal: ProposedViewSize(size)
            )
            x += size.width + spacing
            rowHeight = max(rowHeight, size.height)
        }
    }
}
