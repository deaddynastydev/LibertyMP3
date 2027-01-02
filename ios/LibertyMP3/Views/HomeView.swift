import SwiftUI

struct HomeView: View {
    @EnvironmentObject var model: AppModel
    let onOpenStreaming: () -> Void
    let onOpenExternal: (ExternalSourceKind) -> Void
    let onOpenRadio: () -> Void
    let onOpenSettings: () -> Void

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                brandHeader
                HomeHeroCard(hasTracks: !model.homeTracks.isEmpty && !model.homeLoading) {
                    if !model.homeTracks.isEmpty { model.player.play(tracks: model.homeTracks, startIndex: 0) }
                }
                RadioBanner(onOpen: onOpenRadio)
                StreamingBanner(onOpen: onOpenStreaming)
                ExternalSourcesCard(onOpen: onOpenExternal)
                categoryRow
                HStack(alignment: .firstTextBaseline) {
                    Text(localizedCategory(model.homeCategory))
                        .font(.title3.weight(.bold))
                    Spacer()
                    if !model.homeTracks.isEmpty {
                        Text(L("tracks_count", model.homeTracks.count))
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                }
                .padding(.top, 6)

                content
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 86)
        }
        .scrollDismissesKeyboard(.immediately)
        .background(AppBackground())
    }

    private var brandHeader: some View {
        HStack(spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(
                        LinearGradient(
                            colors: [.harmoniaPrimary, .harmoniaSecondary],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: 46, height: 46)
                Image(systemName: "waveform")
                    .font(.system(size: 22, weight: .bold))
                    .foregroundColor(.white)
            }
            VStack(alignment: .leading, spacing: 1) {
                Text("LibertyMP3")
                    .font(.title.weight(.heavy))
                Text(L("tagline"))
                    .font(.caption)
                    .foregroundColor(.secondary)
            }
            Spacer()
            Button(action: onOpenSettings) {
                Image(systemName: "gearshape.fill")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(.harmoniaPrimary)
                    .frame(width: 40, height: 40)
                    .background(Circle().fill(Color.harmoniaCard))
                    .overlay(Circle().stroke(Color.harmoniaCardBorder, lineWidth: 1))
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L("settings_title"))
        }
        .padding(.top, 2)
    }

    private var categoryRow: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(FeedCatalog.categories) { category in
                    HarmoniaChip(
                        title: localizedCategory(category),
                        selected: category.id == model.homeCategory.id,
                        action: { model.selectCategory(category) }
                    )
                }
            }
            .padding(.vertical, 2)
        }
        .padding(.horizontal, -16)
        .padding(.horizontal, 16)
    }

    @ViewBuilder
    private var content: some View {
        if model.homeLoading && model.homeTracks.isEmpty {
            LoadingStateView(text: L("loading_music"))
        } else if let error = model.homeError, model.homeTracks.isEmpty {
            ErrorStateView(
                title: L("error_title"),
                subtitle: error,
                retryTitle: L("retry"),
                onRetry: { model.retryHome() }
            )
        } else if model.homeTracks.isEmpty {
            EmptyStateView(
                systemImage: "music.note.list",
                title: L("feed_empty_title"),
                subtitle: L("feed_empty_subtitle")
            )
        } else {
            ForEach(Array(model.homeTracks.enumerated()), id: \.element.id) { index, track in
                TrackRow(
                    track: track,
                    isCurrent: model.player.currentTrack?.id == track.id,
                    isPlaying: model.player.isPlaying,
                    isFavorite: model.isFavorite(track),
                    isDownloading: model.downloadProgress[track.id] != nil,
                    isDownloaded: model.isDownloaded(track),
                    onTap: { model.player.play(tracks: model.homeTracks, startIndex: index) },
                    onToggleFavorite: { model.toggleFavorite(track) },
                    onDownload: { model.toggleDownload(track) }
                )
                .onAppear {
                    if index == model.homeTracks.count - 1 { model.loadMoreHome() }
                }
            }
            if !model.homeEndReached {
                if model.homeLoadingMore {
                    ProgressView().padding(.vertical, 8)
                } else {
                    Button(L("load_more")) { model.loadMoreHome() }
                        .buttonStyle(.bordered)
                        .tint(.harmoniaPrimary)
                        .padding(.vertical, 6)
                }
            }
        }
    }
}

private struct HomeHeroCard: View {
    let hasTracks: Bool
    let onPlay: () -> Void

    var body: some View {
        ZStack(alignment: .trailing) {
            RoundedRectangle(cornerRadius: 28, style: .continuous)
                .fill(
                    LinearGradient(
                        colors: [.harmoniaPrimary, .harmoniaSecondary],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    )
                )
            Circle()
                .fill(Color.white.opacity(0.10))
                .frame(width: 190, height: 190)
                .offset(x: 50, y: 20)
            Circle()
                .fill(Color.white.opacity(0.07))
                .frame(width: 280, height: 280)
                .offset(x: 100, y: 80)
            VStack(alignment: .leading, spacing: 8) {
                Text(L("home_hero_title"))
                    .font(.title2.weight(.heavy))
                    .foregroundColor(.white)
                    .lineLimit(2)
                Text(L("home_hero_subtitle"))
                    .font(.footnote)
                    .foregroundColor(.white.opacity(0.9))
                    .lineLimit(4)
                    .fixedSize(horizontal: false, vertical: true)
                Button(action: onPlay) {
                    HStack(spacing: 6) {
                        Image(systemName: "play.fill")
                        Text(L("home_play_featured")).fontWeight(.semibold)
                    }
                    .foregroundColor(.harmoniaPrimary)
                    .padding(.horizontal, 18)
                    .padding(.vertical, 10)
                    .background(Capsule().fill(Color.white.opacity(hasTracks ? 1 : 0.55)))
                }
                .buttonStyle(.plain)
                .disabled(!hasTracks)
                .padding(.top, 4)
            }
            .padding(20)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
    }
}

private struct RadioBanner: View {
    let onOpen: () -> Void

    var body: some View {
        Button(action: onOpen) {
            HStack(spacing: 12) {
                ZStack {
                    Circle().fill(Color.white.opacity(0.18)).frame(width: 42, height: 42)
                    Image(systemName: "radio.fill").foregroundColor(.white).font(.system(size: 20))
                }
                VStack(alignment: .leading, spacing: 1) {
                    Text(L("radio_card_title")).font(.headline).foregroundColor(.white)
                    Text(L("radio_card_subtitle"))
                        .font(.caption)
                        .foregroundColor(.white.opacity(0.9))
                        .lineLimit(2)
                }
                Spacer(minLength: 4)
                Text(L("radio_open")).font(.subheadline.weight(.semibold)).foregroundColor(.white)
                Image(systemName: "chevron.right").font(.footnote.weight(.semibold)).foregroundColor(.white)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 13)
            .background(
                RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .fill(
                        LinearGradient(
                            colors: [.harmoniaSecondary, .harmoniaTertiary],
                            startPoint: .leading,
                            endPoint: .trailing
                        )
                    )
            )
        }
        .buttonStyle(.plain)
    }
}

private struct StreamingBanner: View {
    let onOpen: () -> Void

    var body: some View {
        Button(action: onOpen) {
            HStack(spacing: 12) {
                ZStack {
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(Color.harmoniaPrimary)
                        .frame(width: 46, height: 46)
                    Image(systemName: "headphones")
                        .foregroundColor(.white)
                        .font(.system(size: 22, weight: .semibold))
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(L("streaming_title")).font(.headline)
                    Text(L("streaming_home_card_subtitle"))
                        .font(.caption)
                        .foregroundColor(.secondary)
                        .lineLimit(3)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 4)
                Image(systemName: "chevron.right")
                    .foregroundColor(.harmoniaPrimary)
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .harmoniaCard(cornerRadius: 24)
        }
        .buttonStyle(.plain)
    }
}

private struct ExternalSourcesCard: View {
    let onOpen: (ExternalSourceKind) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 10) {
                ZStack {
                    Circle().fill(Color.pink.opacity(0.22)).frame(width: 36, height: 36)
                    Image(systemName: "globe").foregroundColor(.pink).font(.system(size: 17, weight: .semibold))
                }
                VStack(alignment: .leading, spacing: 1) {
                    Text(L("external_sources_title")).font(.headline)
                    Text(L("external_sources_subtitle"))
                        .font(.caption)
                        .foregroundColor(.secondary)
                        .lineLimit(2)
                }
            }
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(ExternalSourceKind.allCases) { source in
                        Button(action: { onOpen(source) }) {
                            Text(source.displayName)
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(.harmoniaPrimary)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 9)
                                .background(Capsule().fill(Color.harmoniaPrimary.opacity(0.13)))
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.vertical, 1)
            }
        }
        .padding(14)
        .harmoniaCard(cornerRadius: 24)
    }
}
