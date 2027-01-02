// swift-tools-version:5.9
import PackageDescription

let package = Package(
    name: "LibertyMP3Core",
    platforms: [.iOS(.v16), .macOS(.v13)],
    products: [
        .library(name: "LibertyMP3Core", targets: ["LibertyMP3Core"])
    ],
    targets: [
        .target(name: "LibertyMP3Core", path: "LibertyMP3/Core"),
        .testTarget(name: "LibertyMP3CoreTests", dependencies: ["LibertyMP3Core"], path: "Tests")
    ]
)
