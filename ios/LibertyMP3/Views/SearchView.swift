import SwiftUI

struct SearchView: View {
    @EnvironmentObject var model: AppModel
    @State private var query = ""

    private let suggestions = [
        "Jazz", "Blues", "Rock", "Electronic", "Classical", "Ambient", "Lo-fi", "Folk", "Hip-hop", "Piano"
    ]

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                header
                HarmoniaSearchField(
                    placeholder: L("search_hint"),
                    text: $query,
                    onSubmit: { model.submitSearch(query) },
                    onChange: { value in model.searchQueryChanged(value) }
                )

                if model.searchLoading && model.searchTracks.isEmpty {
                    LoadingStateView(text: L("searching"))
                } else if !model.searchHasSearched {
                    prompt
                } else if let error = model.searchError, model.searchTracks.isEmpty {
                    ErrorStateView(
                        title: L("error_title"),
                        subtitle: error,
                        retryTitle: L("retry"),
                        onRetry: { model.submitSearch(query) }
                    )
                } else if model.searchTracks.isEmpty {
                    EmptyStateView(
                        systemImage: "magnifyingglass",
                        title: L("search_empty_title"),
                        subtitle: L("search_empty_subtitle")
                    )
                } else {
                    HStack {
                        Text(model.searchActiveQuery ?? "")
                            .font(.caption)
                            .foregroundColor(.secondary)
                            .lineLimit(1)
                        Spacer()
                        Text(L("tracks_count", model.searchTracks.count))
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                    ForEach(Array(model.searchTracks.enumerated()), id: \.element.id) { index, track in
                        TrackRow(
                            track: track,
                            isCurrent: model.player.currentTrack?.id == track.id,
                            isPlaying: model.player.isPlaying,
                            isFavorite: model.isFavorite(track),
                            isDownloading: model.downloadProgress[track.id] != nil,
                            isDownloaded: model.isDownloaded(track),
                            onTap: { model.player.play(tracks: model.searchTracks, startIndex: index) },
                            onToggleFavorite: { model.toggleFavorite(track) },
                            onDownload: { model.toggleDownload(track) }
                        )
                        .onAppear {
                            if index == model.searchTracks.count - 1 { model.loadMoreSearch() }
                        }
                    }
                    if model.searchLoadingMore {
                        ProgressView().padding(.vertical, 8)
                    } else if model.searchHasMore {
                        Button(L("load_more")) { model.loadMoreSearch() }
                            .buttonStyle(.bordered)
                            .tint(.harmoniaPrimary)
                            .padding(.vertical, 6)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 86)
        }
        .scrollDismissesKeyboard(.immediately)
        .background(AppBackground())
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(L("search_title"))
                .font(.largeTitle.weight(.heavy))
            Text(L("tagline"))
                .font(.caption)
                .foregroundColor(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var prompt: some View {
        VStack(spacing: 14) {
            EmptyStateView(
                systemImage: "music.note.list",
                title: L("search_prompt_title"),
                subtitle: L("search_prompt_subtitle")
            )
            Text(L("search_suggestions_title"))
                .font(.footnote.weight(.semibold))
                .foregroundColor(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
            FlowLayout(spacing: 8) {
                ForEach(suggestions, id: \.self) { suggestion in
                    HarmoniaChip(title: suggestion, selected: false) {
                        query = suggestion
                        hideKeyboard()
                        model.searchSuggestion(suggestion)
                    }
                }
            }
        }
        .padding(14)
        .harmoniaCard(cornerRadius: 24)
    }
}
