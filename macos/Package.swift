// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "BoxStreamMac",
    platforms: [
        .macOS(.v13)
    ],
    products: [
        .executable(name: "BoxStreamMac", targets: ["BoxStreamMac"])
    ],
    targets: [
        .executableTarget(
            name: "BoxStreamMac",
            path: "Sources/BoxStreamMac",
            swiftSettings: [
                .unsafeFlags(["-F", "/tmp/vlckit-mac/VLCKit.xcframework/macos-arm64_x86_64"])
            ],
            linkerSettings: [
                .unsafeFlags([
                    "-F", "/tmp/vlckit-mac/VLCKit.xcframework/macos-arm64_x86_64",
                    "-framework", "VLCKit",
                    "-Xlinker", "-rpath", "-Xlinker", "@executable_path/../Frameworks",
                    "-Xlinker", "-rpath", "-Xlinker", "/tmp/vlckit-mac/VLCKit.xcframework/macos-arm64_x86_64"
                ])
            ]
        )
    ]
)
