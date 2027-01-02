import SwiftUI

struct RootView: View {
    @EnvironmentObject var model: AppModel
    @EnvironmentObject var language: LanguageStore
    @AppStorage("libertymp3_ios_appearance_v1") private var appearance = "system"
    @State private var selectedTab = 0
    @State private var showPlayer = false
    @State private var showSettings = false

    var body: some View {
        ZStack(alignment: .bottom) {
            TabView(selection: $selectedTab) {
                HomeView(
                    onOpenStreaming: { showStreaming = true },
                    onOpenExternal: { model.openExternal($0) },
                    onOpenRadio: { selectedTab = 4 },
                    onOpenSettings: { showSettings = true }
                )
                .tabItem { Label(L("nav_home"), systemImage: "house.fill") }
                .tag(0)
                .background(AppBackground())

                SoundWaveView()
                    .tabItem { Label(L("nav_for_you"), systemImage: "waveform") }
                    .tag(1)

                SearchView()
                    .tabItem { Label(L("nav_search"), systemImage: "magnifyingglass") }
                    .tag(2)

                LibraryView()
                    .tabItem { Label(L("nav_library"), systemImage: "music.note.list") }
                    .tag(3)

                RadioView()
                    .tabItem { Label(L("nav_radio"), systemImage: "radio.fill") }
                    .tag(4)
            }
            .id(language.code)
            .tint(.harmoniaPrimary)

            VStack(spacing: 0) {
                MiniPlayerView(onExpand: { showPlayer = true })
            }
            .padding(.bottom, 50)
            .ignoresSafeArea(.keyboard, edges: .bottom)
        }
        .sheet(isPresented: $showSettings) {
            SettingsView()
                .environmentObject(model)
                .environmentObject(language)
        }
        .fullScreenCover(isPresented: $showPlayer) {
            NowPlayingView()
                .environmentObject(model)
        }
        .fullScreenCover(isPresented: $showStreaming) {
            StreamingFlowView(onExit: { showStreaming = false })
        }
        .fullScreenCover(item: $model.externalSource) { source in
            ExternalSourceView(source: source)
                .environmentObject(model)
        }
        .onChange(of: selectedTab) { _ in
            if selectedTab == 1 { model.openWaveIfNeeded() }
        }
        .preferredColorScheme(colorScheme)
    }

    @State private var showStreaming = false

    private var colorScheme: ColorScheme? {
        switch appearance {
        case "light": return .light
        case "dark": return .dark
        default: return nil
        }
    }
}
