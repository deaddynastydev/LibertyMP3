import SwiftUI

@main
struct LibertyMP3App: App {
    @StateObject private var model = AppModel()
    @StateObject private var language = LanguageStore.shared

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
                .environmentObject(language)
                .tint(.harmoniaPrimary)
                .task { await model.start() }
        }
    }
}
