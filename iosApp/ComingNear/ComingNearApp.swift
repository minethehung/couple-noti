import SwiftUI

@main
struct ComingNearApp: App {
    @StateObject private var viewModel = AppViewModel()
    @StateObject private var geofenceManager = GeofenceManager()

    var body: some Scene {
        WindowGroup {
            NavigationStack {
                HomeView()
            }
            .environmentObject(viewModel)
            .environmentObject(geofenceManager)
            .onAppear {
                geofenceManager.requestWhenInUsePermission()
            }
        }
    }
}
