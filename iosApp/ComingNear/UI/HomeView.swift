import CoreLocation
import Shared
import SwiftUI

struct HomeView: View {
    @EnvironmentObject private var viewModel: AppViewModel
    @EnvironmentObject private var geofenceManager: GeofenceManager

    @State private var radiusInput: String = "500"
    @State private var showAlwaysPermissionAlert = false

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                heroStatusCard

                if !viewModel.isReadyToTrack || !geofenceManager.hasAlwaysPermission {
                    configurationWarningCard
                }

                if let banner = viewModel.statusBannerMessage ?? geofenceManager.lastError {
                    Text(banner)
                        .font(.footnote)
                        .foregroundStyle(.red)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding()
                        .background(Color.red.opacity(0.08), in: RoundedRectangle(cornerRadius: 12))
                }

                targetLocationCard
                backgroundTrackingCard
            }
            .padding()
        }
        .navigationTitle("Coming Near")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                NavigationLink {
                    SettingsView()
                } label: {
                    Image(systemName: "gearshape")
                }
            }
        }
        .onAppear {
            geofenceManager.startForegroundLocationUpdates()
            if let target = viewModel.targetLocation {
                radiusInput = String(Int(target.radiusMeters))
            }
        }
        .onChange(of: viewModel.targetLocation?.radiusMeters) { newValue in
            if let newValue {
                radiusInput = String(Int(newValue))
            }
        }
        .alert("Always Location Required", isPresented: $showAlwaysPermissionAlert) {
            Button("Allow Always") {
                geofenceManager.requestAlwaysPermission()
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Background geofencing requires 'Always' location access so Coming Near can notify Telegram when you enter the zone.")
        }
    }

    private var heroStatusCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: viewModel.trackingEnabled ? "heart.circle.fill" : "location.circle")
                    .font(.title2)
                    .foregroundStyle(Color.accentColor)
                Text(viewModel.trackingEnabled ? "Tracking Active" : "Tracking Paused")
                    .font(.headline)
                Spacer()
                Text(viewModel.trackingEnabled ? "ON" : "OFF")
                    .font(.caption.bold())
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(
                        (viewModel.trackingEnabled ? Color.green : Color.secondary).opacity(0.18),
                        in: Capsule()
                    )
            }

            if let distance = viewModel.distanceToTarget(from: geofenceManager.currentCoordinate) {
                Text("Current distance: \(formattedDistance(distance))")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            } else if viewModel.targetLocation != nil {
                Text("Waiting for current GPS fix...")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            } else {
                Text("Select a destination on the map to begin.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
        }
        .padding()
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.accentColor.opacity(0.08), in: RoundedRectangle(cornerRadius: 16))
    }

    private var configurationWarningCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            Label("Setup Checklist", systemImage: "exclamationmark.triangle.fill")
                .font(.subheadline.bold())
                .foregroundStyle(.orange)

            if viewModel.targetLocation == nil {
                Text("• Pick a target location on the map.")
                    .font(.footnote)
            }
            if !viewModel.isTelegramConfigured {
                Text("• Enter Telegram Bot Token & Chat ID in Settings.")
                    .font(.footnote)
            }
            if !geofenceManager.hasAlwaysPermission {
                HStack {
                    Text("• Grant 'Always' location permission for background alerts.")
                        .font(.footnote)
                    Spacer()
                    Button(geofenceManager.isPermissionDenied ? "Settings" : "Grant") {
                        geofenceManager.requestAlwaysPermission()
                    }
                    .font(.footnote.bold())
                }
            }
        }
        .padding()
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.orange.opacity(0.1), in: RoundedRectangle(cornerRadius: 12))
    }

    private var targetLocationCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text("Target Zone")
                    .font(.headline)
                Spacer()
                NavigationLink("Pick on Map") {
                    MapPickerView()
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.small)
            }

            if let target = viewModel.targetLocation {
                HStack(spacing: 12) {
                    coordinateTile(title: "Latitude", value: String(format: "%.5f", target.latitude))
                    coordinateTile(title: "Longitude", value: String(format: "%.5f", target.longitude))
                }

                HStack {
                    Text("Radius (100–1,000 m)")
                        .font(.subheadline)
                    Spacer()
                    TextField("500", text: $radiusInput)
                        .keyboardType(.numberPad)
                        .multilineTextAlignment(.trailing)
                        .textFieldStyle(.roundedBorder)
                        .frame(width: 90)
                    Button("Apply") {
                        let parsed = Float(radiusInput) ?? target.radiusMeters
                        Task {
                            await viewModel.saveTargetLocation(
                                latitude: target.latitude,
                                longitude: target.longitude,
                                radiusMeters: parsed,
                                geofenceManager: geofenceManager
                            )
                        }
                    }
                    .buttonStyle(.bordered)
                }
            } else {
                Text("No target location saved yet.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
        }
        .padding()
        .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 16))
    }

    private var backgroundTrackingCard: some View {
        Toggle(isOn: Binding(
            get: { viewModel.trackingEnabled },
            set: { newValue in
                if newValue && !geofenceManager.hasAlwaysPermission {
                    showAlwaysPermissionAlert = true
                    return
                }
                Task {
                    await viewModel.setTrackingEnabled(newValue, geofenceManager: geofenceManager)
                }
            }
        )) {
            VStack(alignment: .leading, spacing: 4) {
                Text("Background Geofence")
                    .font(.headline)
                Text("Automatically notify Telegram on zone ENTER (cooldown: \(viewModel.cooldownMinutes) min)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .padding()
        .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 16))
    }

    private func coordinateTile(title: String, value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(.caption)
                .foregroundStyle(.secondary)
            Text(value)
                .font(.subheadline.monospacedDigit())
        }
        .padding(10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.secondary.opacity(0.08), in: RoundedRectangle(cornerRadius: 10))
    }

    private func formattedDistance(_ meters: Double) -> String {
        if meters >= 1000 {
            return String(format: "%.2f km", meters / 1000.0)
        }
        return "\(Int(meters.rounded())) m"
    }
}
