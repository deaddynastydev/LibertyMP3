import SwiftUI

struct ExternalSourceView: View {
    @EnvironmentObject var model: AppModel
    let source: ExternalSourceKind
    @State private var query = ""

    var body: some View {
        ZStack {
            AppBackground()
            ScrollView {
                LazyVStack(spacing: 12) {
                    header
                    warningBanner
                    HarmoniaSearchField(
                        placeholder: L("external_search_hint", source.displayName),
                        text: $query,
                        onSubmit: { model.submitExternalSearch(query) },
                        onChange: { value in
                            if value.isEmpty && model.externalActiveQuery != nil {
                                model.externalBackToPanel()
                            }
                            model.externalQueryChanged(value)
                        }
                    )

                    if model.externalActiveQuery == nil {
                        panelChips
                        contextHeader(title: L(model.externalPanel.labelKey), count: model.externalTracks.count)
                    } else {
                        contextHeader(
                            title: L("external_search_results_title", source.displayName),
                            count: model.externalTracks.count,
                            showBack: true
                        )
                    }
                    content
                }
                .padding(.horizontal, 16)
                .padding(.top, 8)
                .padding(.bottom, 86)
            }
            .scrollDismissesKeyboard(.immediately)
        }
        .navigationBarBackButtonHidden(true)
        .toolbar(.hidden, for: .navigationBar)
        .onAppear {
            if model.externalSource != source {
                model.openExternal(source)
            } else if model.externalTracks.isEmpty && !model.externalLoading {
                model.openExternal(source)
            }
        }
    }

    private var header: some View {
        HStack(spacing: 10) {
            Button(action: {
                if model.externalActiveQuery != nil {
                    query = ""
                    hideKeyboard()
                    model.externalBackToPanel()
                } else {
                    model.closeExternal()
                }
            }) {
                Image(systemName: "chevron.left")
                    .font(.system(size: 15, weight: .bold))
                    .frame(width: 38, height: 38)
                    .background(Circle().fill(Color.harmoniaCard))
                    .overlay(Circle().stroke(Color.harmoniaCardBorder, lineWidth: 1))
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L("back"))
            VStack(alignment: .leading, spacing: 1) {
                Text(source.displayName)
                    .font(.title2.weight(.heavy))
                Text(L(source.subtitleKey))
                    .font(.caption)
                    .foregroundColor(.secondary)
                    .lineLimit(2)
            }
            Spacer(minLength: 4)
            Button(action: {
                if model.externalActiveQuery != nil {
                    model.submitExternalSearch(query)
                } else {
                    model.refreshExternal()
                }
            }) {
                Image(systemName: "arrow.clockwise")
                    .font(.system(size: 15, weight: .semibold))
                    .frame(width: 38, height: 38)
                    .background(Circle().fill(Color.harmoniaCard))
                    .overlay(Circle().stroke(Color.harmoniaCardBorder, lineWidth: 1))
            }
            .buttonStyle(.plain)
            .disabled(model.externalLoading)
            .accessibilityLabel(L("external_refresh"))
        }
    }

    private var warningBanner: some View {
        HStack(spacing: 8) {
            Image(systemName: "exclamationmark.triangle.fill")
                .foregroundColor(.orange)
                .font(.footnote)
            Text(L("warning_banner"))
                .font(.caption)
                .foregroundColor(.secondary)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 9)
        .background(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .fill(Color.orange.opacity(0.12))
        )
    }

    private var panelChips: some View {
        HStack(spacing: 8) {
            ForEach(ExternalPanelTab.allCases) { panel in
                HarmoniaChip(
                    title: L(panel.labelKey),
                    selected: model.externalPanel == panel,
                    action: {
                        query = ""
                        hideKeyboard()
                        model.selectExternalPanel(panel)
                    }
                )
            }
            Spacer(minLength: 0)
        }
    }

    private func contextHeader(title: String, count: Int, showBack: Bool = false) -> some View {
        HStack(spacing: 8) {
            if showBack {
                Button(action: {
                    query = ""
                    hideKeyboard()
                    model.externalBackToPanel()
                }) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 13, weight: .bold))
                        .frame(width: 30, height: 30)
                        .background(Circle().fill(Color.harmoniaCard))
                        .overlay(Circle().stroke(Color.harmoniaCardBorder, lineWidth: 1))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(L("back"))
            }
            Text(title)
                .font(.headline)
                .lineLimit(1)
            Spacer()
            if count > 0 {
                Text(L("tracks_count", count))
                    .font(.caption)
                    .foregroundColor(.secondary)
            }
        }
    }

    @ViewBuilder
    private var content: some View {
        if model.externalLoading && model.externalTracks.isEmpty {
            LoadingStateView(text: L("external_loading"))
        } else if let error = model.externalError, model.externalTracks.isEmpty {
            ErrorStateView(
                title: L("error_title"),
                subtitle: error,
                retryTitle: L("retry"),
                onRetry: {
                    if model.externalActiveQuery != nil { model.submitExternalSearch(query) } else { model.refreshExternal() }
                }
            )
        } else if model.externalTracks.isEmpty {
            EmptyStateView(
                systemImage: "music.note.list",
                title: L("external_empty_title"),
                subtitle: L("external_empty_subtitle")
            )
        } else {
            ForEach(Array(model.externalTracks.enumerated()), id: \.element.id) { index, track in
                TrackRow(
                    track: track,
                    isCurrent: model.player.currentTrack?.id == track.id,
                    isPlaying: model.player.isPlaying,
                    isFavorite: model.isFavorite(track),
                    isDownloading: model.downloadProgress[track.id] != nil,
                    isDownloaded: model.isDownloaded(track),
                    onTap: { model.player.play(tracks: model.externalTracks, startIndex: index) },
                    onToggleFavorite: { model.toggleFavorite(track) },
                    onDownload: { model.toggleDownload(track) }
                )
                .onAppear {
                    if index == model.externalTracks.count - 1 { model.loadMoreExternal() }
                }
            }
            if model.externalLoadingMore {
                ProgressView().padding(.vertical, 8)
            } else if model.externalHasMore {
                Button(L("load_more")) { model.loadMoreExternal() }
                    .buttonStyle(.bordered)
                    .tint(.harmoniaPrimary)
                    .padding(.vertical, 6)
            }
        }
    }
}
