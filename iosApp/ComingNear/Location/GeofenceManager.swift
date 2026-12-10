import CoreLocation
import Foundation
import Shared
import UIKit

@MainActor
final class GeofenceManager: NSObject, ObservableObject {
    static let geofenceIdentifier = "girlfriend_location"
    static let minRadiusMeters: Double = 100
    static let maxRadiusMeters: Double = 1000

    @Published private(set) var authorizationStatus: CLAuthorizationStatus
    @Published private(set) var currentCoordinate: CLLocationCoordinate2D?
    @Published var lastError: String?

    private let locationManager = CLLocationManager()

    override init() {
        self.authorizationStatus = locationManager.authorizationStatus
        super.init()
        locationManager.delegate = self
        locationManager.desiredAccuracy = kCLLocationAccuracyBest
        locationManager.distanceFilter = 25
    }

    var hasWhenInUsePermission: Bool {
        authorizationStatus == .authorizedWhenInUse || authorizationStatus == .authorizedAlways
    }

    var hasAlwaysPermission: Bool {
        authorizationStatus == .authorizedAlways
    }

    var isPermissionDenied: Bool {
        authorizationStatus == .denied || authorizationStatus == .restricted
    }

    func requestWhenInUsePermission() {
        if authorizationStatus == .notDetermined {
            locationManager.requestWhenInUseAuthorization()
        } else if hasWhenInUsePermission {
            locationManager.startUpdatingLocation()
        }
    }

    func requestAlwaysPermission() {
        switch authorizationStatus {
        case .notDetermined:
            locationManager.requestWhenInUseAuthorization()
        case .authorizedWhenInUse:
            locationManager.requestAlwaysAuthorization()
        case .denied, .restricted:
            openAppSettings()
        case .authorizedAlways:
            break
        @unknown default:
            break
        }
    }

    func startForegroundLocationUpdates() {
        guard hasWhenInUsePermission else { return }
        locationManager.startUpdatingLocation()
    }

    func stopForegroundLocationUpdates() {
        locationManager.stopUpdatingLocation()
    }

    func registerGeofence(target: TargetLocation) {
        guard CLLocationManager.isMonitoringAvailable(for: CLCircularRegion.self) else {
            lastError = "Geofence monitoring is not supported on this device."
            return
        }

        stopAllMonitoring()

        let clampedRadius = min(max(Double(target.radiusMeters), Self.minRadiusMeters), Self.maxRadiusMeters)
        let center = CLLocationCoordinate2D(latitude: target.latitude, longitude: target.longitude)
        let region = CLCircularRegion(
            center: center,
            radius: clampedRadius,
            identifier: Self.geofenceIdentifier
        )
        region.notifyOnEntry = true
        region.notifyOnExit = false

        locationManager.startMonitoring(for: region)
        lastError = nil
    }

    func stopAllMonitoring() {
        for region in locationManager.monitoredRegions where region.identifier == Self.geofenceIdentifier {
            locationManager.stopMonitoring(for: region)
        }
    }

    func openAppSettings() {
        guard let url = URL(string: UIApplication.openSettingsURLString) else { return }
        UIApplication.shared.open(url)
    }
}

extension GeofenceManager: CLLocationManagerDelegate {
    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor [weak self] in
            guard let self else { return }
            self.authorizationStatus = status
            if self.hasWhenInUsePermission {
                manager.startUpdatingLocation()
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let latest = locations.last else { return }
        Task { @MainActor [weak self] in
            self?.currentCoordinate = latest.coordinate
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didEnterRegion region: CLRegion) {
        guard region.identifier == Self.geofenceIdentifier else { return }
        Task { @MainActor in
            var backgroundTaskId: UIBackgroundTaskIdentifier = .invalid
            backgroundTaskId = UIApplication.shared.beginBackgroundTask(withName: "ComingNearGeofenceEnter") {
                if backgroundTaskId != .invalid {
                    UIApplication.shared.endBackgroundTask(backgroundTaskId)
                    backgroundTaskId = .invalid
                }
            }
            defer {
                if backgroundTaskId != .invalid {
                    UIApplication.shared.endBackgroundTask(backgroundTaskId)
                }
            }
            _ = try? await IosAppBridge.shared.handleGeofenceEnter()
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, monitoringDidFailFor region: CLRegion?, withError error: Error) {
        Task { @MainActor [weak self] in
            self?.lastError = error.localizedDescription
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor [weak self] in
            self?.lastError = error.localizedDescription
        }
    }
}
