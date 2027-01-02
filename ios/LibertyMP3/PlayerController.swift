import Foundation
import AVFoundation
import MediaPlayer
import Combine
import UIKit

/// Background-capable audio player used for Internet Archive tracks, external picks, radio
/// streams and downloaded files. Supports queue playback, shuffle, repeat, seeking, lock-screen
/// metadata and remote commands.
final class PlayerController: NSObject, ObservableObject {
    enum RepeatMode {
        case off
        case all
        case one
    }

    @Published var currentTrack: Track?
    @Published var isPlaying = false
    @Published var isBuffering = false
    @Published var position: Double = 0
    @Published var duration: Double = 0
    @Published var queue: [Track] = []
    @Published var currentIndex = -1
    @Published var shuffle = false
    @Published var repeatMode: RepeatMode = .off
    @Published var errorMessage: String?
    @Published var artworkImage: UIImage?

    /// Resolves a downloaded local file for a track id (set by AppModel).
    var localFileLookup: ((String) -> URL?)?

    private let player = AVPlayer()
    private var timeObserver: Any?
    private var endObserver: NSObjectProtocol?
    private var failObserver: NSObjectProtocol?
    private var statusCancellable: AnyCancellable?
    private var timeControlCancellable: AnyCancellable?
    private var artworkTask: URLSessionDataTask?

    override init() {
        super.init()
        configureAudioSession()
        player.automaticallyWaitsToMinimizeStalling = true
        timeObserver = player.addPeriodicTimeObserver(
            forInterval: CMTime(seconds: 0.4, preferredTimescale: 600),
            queue: .main
        ) { [weak self] time in
            guard let self = self else { return }
            if time.seconds.isFinite {
                self.position = max(0, time.seconds)
            }
            if let itemDuration = self.player.currentItem?.duration.seconds, itemDuration.isFinite, itemDuration > 0 {
                self.duration = itemDuration
            }
            self.updateNowPlaying()
        }
        timeControlCancellable = player.publisher(for: \.timeControlStatus)
            .receive(on: RunLoop.main)
            .sink { [weak self] status in
                guard let self = self else { return }
                switch status {
                case .playing:
                    self.isPlaying = true
                    self.isBuffering = false
                case .waitingToPlayAtSpecifiedRate:
                    self.isBuffering = true
                    self.isPlaying = false
                default:
                    self.isPlaying = false
                    self.isBuffering = false
                }
                self.updateNowPlaying()
            }
        configureRemoteCommands()
    }

    deinit {
        if let observer = timeObserver { player.removeTimeObserver(observer) }
        if let observer = endObserver { NotificationCenter.default.removeObserver(observer) }
        if let observer = failObserver { NotificationCenter.default.removeObserver(observer) }
        artworkTask?.cancel()
    }

    // MARK: - Public controls

    func play(tracks: [Track], startIndex: Int) {
        guard !tracks.isEmpty else { return }
        queue = tracks
        currentIndex = min(max(startIndex, 0), tracks.count - 1)
        playTrack(at: currentIndex)
    }

    func playTrack(at index: Int) {
        guard index >= 0, index < queue.count else { return }
        currentIndex = index
        let track = queue[index]
        currentTrack = track
        errorMessage = nil
        position = 0
        duration = (track.durationMs ?? 0) / 1000.0
        artworkImage = nil

        let url: URL?
        if let local = localFileLookup?(track.id), FileManager.default.fileExists(atPath: local.path) {
            url = local
        } else {
            url = URL(string: track.streamUrl)
        }
        guard let playURL = url else {
            errorMessage = "Invalid stream URL"
            return
        }

        let item = AVPlayerItem(url: playURL)
        statusCancellable = item.publisher(for: \.status)
            .receive(on: RunLoop.main)
            .sink { [weak self] status in
                guard let self = self, status == .failed else { return }
                self.errorMessage = self.player.currentItem?.error?.localizedDescription ?? "Playback failed"
                self.isBuffering = false
                self.isPlaying = false
            }
        if let observer = endObserver { NotificationCenter.default.removeObserver(observer) }
        endObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemDidPlayToEndTime,
            object: item,
            queue: .main
        ) { [weak self] _ in
            self?.handleTrackEnded()
        }
        if let observer = failObserver { NotificationCenter.default.removeObserver(observer) }
        failObserver = NotificationCenter.default.addObserver(
            forName: .AVPlayerItemFailedToPlayToEndTime,
            object: item,
            queue: .main
        ) { [weak self] note in
            let error = note.userInfo?[AVPlayerItemFailedToPlayToEndTimeErrorKey] as? Error
            self?.errorMessage = error?.localizedDescription ?? "Playback failed"
        }

        player.replaceCurrentItem(with: item)
        activateAudioSession()
        player.play()
        loadArtwork(for: track)
        updateNowPlaying()
    }

    func togglePlayPause() {
        guard currentTrack != nil else { return }
        if player.timeControlStatus == .paused {
            if duration > 0 && position >= duration - 0.4 { seek(to: 0) }
            activateAudioSession()
            player.play()
        } else {
            player.pause()
        }
    }

    func resume() {
        guard currentTrack != nil else { return }
        activateAudioSession()
        player.play()
    }

    func pause() {
        player.pause()
    }

    func next() {
        if queue.isEmpty { return }
        if repeatMode == .one {
            seek(to: 0)
            player.play()
            return
        }
        var nextIndex: Int?
        if shuffle && queue.count > 1 {
            var candidate = Int.random(in: 0..<queue.count)
            if candidate == currentIndex { candidate = (candidate + 1) % queue.count }
            nextIndex = candidate
        } else if currentIndex + 1 < queue.count {
            nextIndex = currentIndex + 1
        } else if repeatMode == .all {
            nextIndex = 0
        }
        if let index = nextIndex {
            playTrack(at: index)
        } else {
            player.pause()
            isPlaying = false
            updateNowPlaying()
        }
    }

    func previous() {
        if queue.isEmpty { return }
        if position > 3.0 {
            seek(to: 0)
        } else if currentIndex > 0 {
            playTrack(at: currentIndex - 1)
        } else if repeatMode == .all {
            playTrack(at: queue.count - 1)
        } else {
            seek(to: 0)
        }
    }

    func seek(to seconds: Double) {
        let clamped = max(0, seconds)
        player.seek(
            to: CMTime(seconds: clamped, preferredTimescale: 600),
            toleranceBefore: .zero,
            toleranceAfter: .zero
        )
        position = clamped
        updateNowPlaying()
    }

    func toggleShuffle() {
        shuffle.toggle()
    }

    func cycleRepeatMode() {
        switch repeatMode {
        case .off: repeatMode = .all
        case .all: repeatMode = .one
        case .one: repeatMode = .off
        }
    }

    func stop() {
        player.pause()
        player.replaceCurrentItem(with: nil)
        currentTrack = nil
        currentIndex = -1
        position = 0
        duration = 0
        isPlaying = false
        MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
    }

    // MARK: - Internals

    private func handleTrackEnded() {
        if repeatMode == .one {
            seek(to: 0)
            player.play()
        } else {
            next()
        }
    }

    private func configureAudioSession() {
        do {
            let session = AVAudioSession.sharedInstance()
            try session.setCategory(.playback, mode: .default, options: [])
        } catch {
            // Audio session errors are non-fatal; playback may still work in foreground.
        }
    }

    private func activateAudioSession() {
        do {
            try AVAudioSession.sharedInstance().setActive(true)
        } catch {
            // Ignore; AVPlayer will report a playback error if audio is unavailable.
        }
    }

    private func loadArtwork(for track: Track) {
        artworkTask?.cancel()
        guard let url = URL(string: track.artworkUrl), !track.artworkUrl.isEmpty else { return }
        artworkTask = URLSession.shared.dataTask(with: url) { [weak self] data, _, _ in
            guard let data = data, let image = UIImage(data: data) else { return }
            DispatchQueue.main.async {
                guard let self = self, self.currentTrack?.id == track.id else { return }
                self.artworkImage = image
                self.updateNowPlaying()
            }
        }
        artworkTask?.resume()
    }

    private func configureRemoteCommands() {
        let center = MPRemoteCommandCenter.shared()
        center.playCommand.addTarget { [weak self] _ in
            DispatchQueue.main.async { self?.resume() }
            return .success
        }
        center.pauseCommand.addTarget { [weak self] _ in
            DispatchQueue.main.async { self?.pause() }
            return .success
        }
        center.togglePlayPauseCommand.addTarget { [weak self] _ in
            DispatchQueue.main.async { self?.togglePlayPause() }
            return .success
        }
        center.nextTrackCommand.addTarget { [weak self] _ in
            DispatchQueue.main.async { self?.next() }
            return .success
        }
        center.previousTrackCommand.addTarget { [weak self] _ in
            DispatchQueue.main.async { self?.previous() }
            return .success
        }
        center.changePlaybackPositionCommand.addTarget { [weak self] event in
            guard let event = event as? MPChangePlaybackPositionCommandEvent else { return .commandFailed }
            DispatchQueue.main.async { self?.seek(to: event.positionTime) }
            return .success
        }
    }

    func updateNowPlaying() {
        guard let track = currentTrack else {
            MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
            return
        }
        var info: [String: Any] = [
            MPMediaItemPropertyTitle: track.title,
            MPMediaItemPropertyArtist: track.artist,
            MPMediaItemPropertyAlbumTitle: track.album,
            MPNowPlayingInfoPropertyElapsedPlaybackTime: position,
            MPNowPlayingInfoPropertyPlaybackRate: isPlaying ? 1.0 : 0.0
        ]
        if duration > 0 { info[MPMediaItemPropertyPlaybackDuration] = duration }
        if let image = artworkImage {
            info[MPMediaItemPropertyArtwork] = MPMediaItemArtwork(boundsSize: image.size) { _ in image }
        }
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }
}
