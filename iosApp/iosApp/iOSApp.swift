import SwiftUI
import Shared

@main
struct iOSApp: App {
    @Environment(\.scenePhase) private var phase

    var body: some SwiftUI.Scene {
        WindowGroup {
            ComposeView().ignoresSafeArea()
        }
        .onChange(of: phase) { _, newPhase in
            switch newPhase {
            case .background: MainViewControllerKt.appDidEnterBackground()
            case .active: MainViewControllerKt.appWillEnterForeground()
            default: break
            }
        }
    }
}

/// Hosts the shared Compose UI.
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: SwiftUI.UIViewControllerRepresentableContext<ComposeView>) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }
    func updateUIViewController(_ uiViewController: UIViewController, context: SwiftUI.UIViewControllerRepresentableContext<ComposeView>) {}
}
