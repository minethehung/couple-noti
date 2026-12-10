import CoreLocation
import Foundation
import Shared

@MainActor
final class AppViewModel: ObservableObject {
    @Published private(set) var targetLocation: TargetLocation?
    @Published private(set) var trackingEnabled: Bool = false
    @Published private(set) var botToken: String = ""
    @Published private(set) var chatId: String = ""
    @Published private(set) var notificationMessage: String = AppPreferences.companion.DEFAULT_NOTIFICATION_MESSAGE
    @Published private(set) var cooldownMinutes: Int64 = AppPreferences.companion.DEFAULT_COOLDOWN_MINUTES
    @Published private(set) var lastNotificationTimestamp: Int64 = 0

    @Published var statusBannerMessage: String?

    private var cancellable: IosCancellable?

    init() {
        cancellable = IosAppBridge.shared.observeSettings { [weak self] snapshot in
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.targetLocation = snapshot.targetLocation
                self.trackingEnabled = snapshot.trackingEnabled
                self.botToken = snapshot.botToken
                self.chatId = snapshot.chatId
                self.notificationMessage = snapshot.notificationMessage
                self.cooldownMinutes = snapshot.cooldownMinutes
                self.lastNotificationTimestamp = snapshot.lastNotificationTimestamp
            }
        }
    }

    deinit {
        cancellable?.cancel()
    }

    var isTelegramConfigured: Bool {
        !botToken.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
            !chatId.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    var isReadyToTrack: Bool {
        targetLocation != nil && isTelegramConfigured
    }

    func distanceToTarget(from current: CLLocationCoordinate2D?) -> Double? {
        guard let current, let target = targetLocation else { return nil }
        return IosAppBridge.shared.calculateDistance(
            lat1: current.latitude,
            lon1: current.longitude,
            lat2: target.latitude,
            lon2: target.longitude
        )
    }

    func saveTargetLocation(
        latitude: Double,
        longitude: Double,
        radiusMeters: Float,
        geofenceManager: GeofenceManager
    ) async {
        let clamped = min(max(radiusMeters, 100), 1000)
        try? await IosAppBridge.shared.saveTargetLocation(
            latitude: latitude,
            longitude: longitude,
            radiusMeters: clamped
        )
        if trackingEnabled {
            geofenceManager.registerGeofence(
                target: TargetLocation(latitude: latitude, longitude: longitude, radiusMeters: clamped)
            )
        }
    }

    func setTrackingEnabled(_ enabled: Bool, geofenceManager: GeofenceManager) async {
        if enabled {
            guard let target = targetLocation else {
                statusBannerMessage = "Please pick a target location on the map first."
                return
            }
            guard isTelegramConfigured else {
                statusBannerMessage = "Please configure Telegram Bot Token and Chat ID first."
                return
            }
            guard geofenceManager.hasAlwaysPermission else {
                geofenceManager.requestAlwaysPermission()
                return
            }
            geofenceManager.registerGeofence(target: target)
        } else {
            geofenceManager.stopAllMonitoring()
        }

        try? await IosAppBridge.shared.setTrackingEnabled(enabled: enabled)
        statusBannerMessage = nil
    }

    func saveTelegramSettings(
        botToken: String,
        chatId: String,
        notificationMessage: String,
        cooldownMinutes: Int64
    ) async {
        try? await IosAppBridge.shared.saveTelegramSettings(
            botToken: botToken,
            chatId: chatId,
            notificationMessage: notificationMessage,
            cooldownMinutes: cooldownMinutes
        )
    }

    func testTelegram(
        botToken: String,
        chatId: String,
        message: String
    ) async -> TelegramTestResult {
        do {
            return try await IosAppBridge.shared.testTelegram(
                botToken: botToken,
                chatId: chatId,
                message: message
            )
        } catch {
            return TelegramTestResult(success: false, errorMessage: error.localizedDescription)
        }
    }
}
