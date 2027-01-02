import SwiftUI

struct RadioView: View {
    @EnvironmentObject var model: AppModel
    @State private var query = ""

    private let columns = [
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10)
    ]

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                header
                HarmoniaSearchField(
                    placeholder: L("radio_search_hint"),
                    text: $query,
                    onSubmit: { model.submitRadioSearch(query) },
                    onChange: { value in
                        if value.isEmpty && model.radioActiveQuery != nil {
                            model.radioBackToPanel()
                        }
                        model.radioQueryChanged(value)
                    }
                )

                if model.radioActiveQuery == nil && model.radioDetailRef == nil && model.radioCards.isEmpty {
                    panelChips
                }
                if let active = model.radioActiveQuery {
                    contextHeader(title: L("radio_search_results_title", active), showBack: true)
                } else if let detailTitle = model.radioDetailTitle {
                    contextHeader(title: detailTitle, showBack: true)
                }

                content
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 86)
        }
        .scrollDismissesKeyboard(.immediately)
        .background(AppBackground())
        .onAppear { model.openRadioIfNeeded() }
    }

    private var header: some View {
        HStack(alignment: .center, spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(L("radio_title"))
                    .font(.largeTitle.weight(.heavy))
                Text(L("radio_subtitle"))
                    .font(.caption)
                    .foregroundColor(.secondary)
            }
            Spacer(minLength: 4)
            Button(action: {
                if model.radioActiveQuery != nil { model.submitRadioSearch(query) } else { model.refreshRadio() }
            }) {
                Group {
                    if model.radioLoading && (model.radioActiveQuery != nil || model.radioTracks.isEmpty) && query.count >= 2 && model.radioHasLoaded {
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
            .disabled(model.radioLoading)
            .accessibilityLabel(L("external_refresh"))
        }
    }

    private var panelChips: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(RadioPanel.allCases) { panel in
                    HarmoniaChip(
                        title: L(panel.labelKey),
                        selected: model.radioPanel == panel,
                        action: {
                            query = ""
                            hideKeyboard()
                            model.selectRadioPanel(panel)
                        }
                    )
                }
            }
            .padding(.vertical, 2)
        }
    }

    private func contextHeader(title: String, showBack: Bool) -> some View {
        HStack(spacing: 8) {
            if showBack {
                Button(action: {
                    query = ""
                    hideKeyboard()
                    model.radioBackToPanel()
                }) {
                    Image(systemName: "chevron.left")
                        .font(.system(size: 14, weight: .bold))
                        .frame(width: 32, height: 32)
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
            if !model.radioTracks.isEmpty {
                Text(L("radio_stations_count", String(model.radioTracks.count)))
                    .font(.caption)
                    .foregroundColor(.secondary)
            }
        }
    }

    @ViewBuilder
    private var content: some View {
        if model.radioLoading && model.radioTracks.isEmpty && model.radioCards.isEmpty {
            LoadingStateView(text: L("radio_loading"))
        } else if let error = model.radioError, model.radioTracks.isEmpty && model.radioCards.isEmpty {
            ErrorStateView(
                title: L("error_title"),
                subtitle: error,
                retryTitle: L("retry"),
                onRetry: {
                    if model.radioActiveQuery != nil { model.submitRadioSearch(query) } else { model.refreshRadio() }
                }
            )
        } else if !model.radioCards.isEmpty {
            LazyVGrid(columns: columns, spacing: 10) {
                ForEach(model.radioCards) { card in
                    Button(action: { model.openRadioCard(card) }) {
                        VStack(alignment: .leading, spacing: 6) {
                            HStack(spacing: 8) {
                                if let image = card.imageUrl, let url = URL(string: image), !image.isEmpty {
                                    AsyncImage(url: url) { phase in
                                        if case .success(let img) = phase {
                                            img.resizable().scaledToFit()
                                        } else {
                                            Image(systemName: "globe.europe.africa.fill")
                                                .foregroundColor(.harmoniaSecondary)
                                        }
                                    }
                                    .frame(width: 26, height: 20)
                                } else {
                                    Image(systemName: card.kind == "genre" ? "music.quarternote.3" : "globe.europe.africa.fill")
                                        .foregroundColor(.harmoniaSecondary)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(.secondary)
                            }
                            Text(card.title)
                                .font(.subheadline.weight(.semibold))
                                .foregroundColor(.primary)
                                .lineLimit(2)
                                .multilineTextAlignment(.leading)
                            if let subtitle = card.subtitle, !subtitle.isEmpty {
                                Text(subtitle)
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                            }
                        }
                        .padding(12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .harmoniaCard(cornerRadius: 18)
                    }
                    .buttonStyle(.plain)
                }
            }
        } else if model.radioTracks.isEmpty {
            EmptyStateView(
                systemImage: "radio",
                title: L("radio_empty_title"),
                subtitle: L("radio_empty_subtitle")
            )
        } else {
            ForEach(Array(model.radioTracks.enumerated()), id: \.element.id) { index, track in
                TrackRow(
                    track: track,
                    isCurrent: model.player.currentTrack?.id == track.id,
                    isPlaying: model.player.isPlaying,
                    isFavorite: model.isFavorite(track),
                    showDownload: false,
                    onTap: { model.player.play(tracks: model.radioTracks, startIndex: index) },
                    onToggleFavorite: { model.toggleFavorite(track) },
                    onDownload: nil
                )
                .onAppear {
                    if index == model.radioTracks.count - 1 { model.loadMoreRadio() }
                }
            }
            if model.radioLoadingMore {
                ProgressView().padding(.vertical, 8)
            } else if model.radioHasMore {
                Button(L("load_more")) { model.loadMoreRadio() }
                    .buttonStyle(.bordered)
                    .tint(.harmoniaPrimary)
                    .padding(.vertical, 6)
            }
        }
    }
}
