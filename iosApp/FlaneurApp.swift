import SwiftUI
import UIKit
import FlaneurShared

@main
struct FlaneurApp: App {
    var body: some Scene {
        WindowGroup {
            CatalogueView().ignoresSafeArea()
        }
    }
}

private struct CatalogueView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let selection = Bundle.main.url(forResource: "discovery_selection", withExtension: "json")
            .flatMap { try? String(contentsOf: $0, encoding: .utf8) }
        return MainViewControllerKt.mainViewController(selection: selection ?? "")
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
