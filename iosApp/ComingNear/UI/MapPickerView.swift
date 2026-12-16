import CoreLocation
import MapKit
import Shared
import SwiftUI

struct MapPickerView: View {
    @Environment(\.dismiss) private var dismiss
    @EnvironmentObject private var viewModel: AppViewModel
    @EnvironmentObject private var geofenceManager: GeofenceManager

    @State private var centerCoordinate = CLLocationCoordinate2D(latitude: 10.7769, longitude: 106.7009)
    @State private var radiusMeters: Double = 500
    @State private var radiusText: String = "500"
    @State private var recenterTrigger: Int = 0

    var body: some View {
        VStack(spacing: 0) {
            ZStack {
                MapKitPickerRepresentable(
                    centerCoordinate: $centerCoordinate,
                    radiusMeters: radiusMeters,
                    recenterTrigger: recenterTrigger
                )

                Image(systemName: "mappin.circle.fill")
                    .font(.system(size: 36))
                    .foregroundStyle(Color.accentColor)
                    .shadow(radius: 3)

                VStack {
                    Spacer()
                    HStack {
                        Spacer()
                        Button {
                            if let current = geofenceManager.currentCoordinate {
                                centerCoordinate = current
                                recenterTrigger += 1
                            } else {
                                geofenceManager.requestWhenInUsePermission()
                            }
                        } label: {
                            Image(systemName: "location.fill")
                                .padding(12)
                                .background(.regularMaterial, in: Circle())
                                .shadow(radius: 2)
                        }
                        .padding()
                    }
                }
            }

            VStack(spacing: 12) {
                HStack {
                    Text(String(format: "%.5f, %.5f", centerCoordinate.latitude, centerCoordinate.longitude))
                        .font(.caption.monospacedDigit())
                        .foregroundStyle(.secondary)
                    Spacer()
                    Text("\(Int(radiusMeters)) m")
                        .font(.subheadline.bold())
                }

                HStack(spacing: 12) {
                    Slider(value: $radiusMeters, in: 100...1000, step: 25)
                        .onChange(of: radiusMeters) { newVal in
                            radiusText = String(Int(newVal.rounded()))
                        }
                    TextField("500", text: $radiusText)
                        .keyboardType(.numberPad)
                        .textFieldStyle(.roundedBorder)
                        .frame(width: 72)
                        .onChange(of: radiusText) { text in
                            if let parsed = Double(text) {
                                radiusMeters = min(max(parsed, 100), 1000)
                            }
                        }
                }

                Button {
                    Task {
                        await viewModel.saveTargetLocation(
                            latitude: centerCoordinate.latitude,
                            longitude: centerCoordinate.longitude,
                            radiusMeters: Float(radiusMeters),
                            geofenceManager: geofenceManager
                        )
                        dismiss()
                    }
                } label: {
                    Text("Save Target Zone")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
            }
            .padding()
            .background(.regularMaterial)
        }
        .navigationTitle("Pick Target Zone")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            if let existing = viewModel.targetLocation {
                centerCoordinate = CLLocationCoordinate2D(latitude: existing.latitude, longitude: existing.longitude)
                radiusMeters = Double(existing.radiusMeters)
                radiusText = String(Int(existing.radiusMeters))
                recenterTrigger += 1
            } else if let current = geofenceManager.currentCoordinate {
                centerCoordinate = current
                recenterTrigger += 1
            }
        }
    }
}

private struct MapKitPickerRepresentable: UIViewRepresentable {
    @Binding var centerCoordinate: CLLocationCoordinate2D
    let radiusMeters: Double
    let recenterTrigger: Int

    func makeCoordinator() -> Coordinator {
        Coordinator(parent: self)
    }

    func makeUIView(context: Context) -> MKMapView {
        let mapView = MKMapView()
        mapView.delegate = context.coordinator
        mapView.showsUserLocation = true
        let region = MKCoordinateRegion(
            center: centerCoordinate,
            latitudinalMeters: max(radiusMeters * 4, 1500),
            longitudinalMeters: max(radiusMeters * 4, 1500)
        )
        mapView.setRegion(region, animated: false)
        context.coordinator.lastRecenterTrigger = recenterTrigger
        return mapView
    }

    func updateUIView(_ mapView: MKMapView, context: Context) {
        if context.coordinator.lastRecenterTrigger != recenterTrigger {
            context.coordinator.lastRecenterTrigger = recenterTrigger
            let region = MKCoordinateRegion(
                center: centerCoordinate,
                latitudinalMeters: max(radiusMeters * 4, 1500),
                longitudinalMeters: max(radiusMeters * 4, 1500)
            )
            mapView.setRegion(region, animated: true)
        }

        mapView.removeOverlays(mapView.overlays)
        let circle = MKCircle(center: centerCoordinate, radius: radiusMeters)
        mapView.addOverlay(circle)
    }

    final class Coordinator: NSObject, MKMapViewDelegate {
        var parent: MapKitPickerRepresentable
        var lastRecenterTrigger: Int = 0

        init(parent: MapKitPickerRepresentable) {
            self.parent = parent
        }

        func mapView(_ mapView: MKMapView, regionDidChangeAnimated animated: Bool) {
            let newCenter = mapView.centerCoordinate
            DispatchQueue.main.async {
                self.parent.centerCoordinate = newCenter
            }
        }

        func mapView(_ mapView: MKMapView, rendererFor overlay: MKOverlay) -> MKOverlayRenderer {
            if let circle = overlay as? MKCircle {
                let renderer = MKCircleRenderer(circle: circle)
                renderer.fillColor = UIColor.systemPink.withAlphaComponent(0.18)
                renderer.strokeColor = UIColor.systemPink.withAlphaComponent(0.75)
                renderer.lineWidth = 2
                return renderer
            }
            return MKOverlayRenderer(overlay: overlay)
        }
    }
}
