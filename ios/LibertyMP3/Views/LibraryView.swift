import SwiftUI

struct LibraryView: View {
    @EnvironmentObject var model: AppModel
    @State private var section = 0

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                header
                Picker("", selection: $section) {
                    Text("\(L("library_favorites")) (\(model.favorites.count))").tag(0)
                    Text("\(L("library_downloads")) (\(model.downloads.count))").tag(1)
                }
                .pickerStyle(.segmented)

                if section == 0 {
                    favoritesContent
                } else {
                    downloadsContent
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
                Text(L("library_title"))
                    .font(.largeTitle.weight(.heavy))
                Text(L("library_favorites") + " · " + L("library_downloads"))
                    .font(.caption)
                    .foregroundColor(.secondary)
            }
            Spacer()
            if section == 1 && !model.downloads.isEmpty {
                Text(String(format: "%.1f MB", downloadSizeMB))
                    .font(.caption.weight(.semibold))
                    .foregroundColor(.secondary)
            }
        }
    }

    private var downloadSizeMB: Double {
        var bytes = 0.0
        for item in model.downloads {
            let url = model.downloadsDirectory.appendingPathComponent(item.fileName)
            if let attributes = try? FileManager.default.attributesOfItem(atPath: url.path),
               let size = attributes[.size] as? NSNumber {
                bytes += size.doubleValue
            }
        }
        return bytes / (1024 * 1024)
    }

    @ViewBuilder
    private var favoritesContent: some View {
        if model.favorites.isEmpty {
            EmptyStateView(
                systemImage: "heart",
                title: L("favorites_empty_title"),
                subtitle: L("favorites_empty_subtitle")
            )
            .padding(.top, 30)
        } else {
            ForEach(Array(model.favorites.enumerated()), id: \.element.id) { index, track in
                TrackRow(
                    track: track,
                    isCurrent: model.player.currentTrack?.id == track.id,
                    isPlaying: model.player.isPlaying,
                    isFavorite: true,
                    isDownloading: model.downloadProgress[track.id] != nil,
                    isDownloaded: model.isDownloaded(track),
                    onTap: { model.player.play(tracks: model.favorites, startIndex: index) },
                    onToggleFavorite: { model.toggleFavorite(track) },
                    onDownload: { model.toggleDownload(track) }
                )
            }
        }
    }

    @ViewBuilder
    private var downloadsContent: some View {
        if model.downloads.isEmpty {
            EmptyStateView(
                systemImage: "arrow.down.circle",
                title: L("downloads_empty_title"),
                subtitle: L("downloads_empty_subtitle")
            )
            .padding(.top, 30)
        } else {
            let tracks = model.downloads.map { $0.track }
            ForEach(Array(model.downloads.enumerated()), id: \.element.id) { index, item in
                TrackRow(
                    track: item.track,
                    isCurrent: model.player.currentTrack?.id == item.track.id,
                    isPlaying: model.player.isPlaying,
                    isFavorite: model.isFavorite(item.track),
                    isDownloading: false,
                    isDownloaded: true,
                    onTap: { model.player.play(tracks: tracks, startIndex: index) },
                    onToggleFavorite: { model.toggleFavorite(item.track) },
                    onDownload: { model.deleteDownload(trackId: item.track.id) }
                )
                .contextMenu {
                    Button(role: .destructive) {
                        model.deleteDownload(trackId: item.track.id)
                    } label: {
                        Label(L("delete_download"), systemImage: "trash")
                    }
                }
            }
        }
    }
}
