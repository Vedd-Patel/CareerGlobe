import SwiftUI
import MapLibre

/// Talks to the map: where things are on screen, and moving the camera. `tick` changes on every camera frame.
@MainActor
final class MapController: ObservableObject {
    @Published var tick = 0
    @Published var ready = false
    weak var mapView: MLNMapView?
    var onIdle: () -> Void = {}
    var homeZoom = 0.0

    func project(_ lat: Double, _ lon: Double) -> CGPoint? {
        guard let m = mapView else { return nil }
        return m.convert(CLLocationCoordinate2D(latitude: lat, longitude: lon), toPointTo: m)
    }
    func bounds() -> Bounds? {
        guard let m = mapView else { return nil }
        let b = m.visibleCoordinateBounds
        return Bounds(west: b.sw.longitude, south: b.sw.latitude, east: b.ne.longitude, north: b.ne.latitude)
    }
    func center() -> (Double, Double)? { mapView.map { ($0.centerCoordinate.latitude, $0.centerCoordinate.longitude) } }
    var zoom: Double { mapView?.zoomLevel ?? 0 }

    /// Fly to a point, leaving `bottom` points of the screen free for the sheet.
    func flyTo(_ lat: Double, _ lon: Double, zoom: Double, bottom: CGFloat = 0, duration: TimeInterval = 0.9) {
        guard let m = mapView else { return }
        let cam = MLNMapCamera(lookingAtCenter: CLLocationCoordinate2D(latitude: lat, longitude: lon), altitude: altitude(zoom, lat, m), pitch: 0, heading: 0)
        m.fly(to: cam, edgePadding: UIEdgeInsets(top: 0, left: 0, bottom: bottom, right: 0), withDuration: duration, completionHandler: nil)
    }
    func fit(west: Double, south: Double, east: Double, north: Double, pad: CGFloat) {
        let b = MLNCoordinateBounds(sw: CLLocationCoordinate2D(latitude: south, longitude: west), ne: CLLocationCoordinate2D(latitude: north, longitude: east))
        mapView?.setVisibleCoordinateBounds(b, edgePadding: UIEdgeInsets(top: pad, left: pad, bottom: pad, right: pad), animated: true)
    }
    func zoomBy(_ d: Double) { mapView?.setZoomLevel((mapView?.zoomLevel ?? 0) + d, animated: true) }

    private func altitude(_ zoom: Double, _ lat: Double, _ m: MLNMapView) -> CLLocationDistance {
        // Same altitude MapLibre would use for this zoom at this latitude.
        let metersPerPixel = 156543.03392 * cos(lat * .pi / 180) / pow(2, zoom)
        return metersPerPixel * Double(m.bounds.height) / (2 * tan(.pi / 12)) * 1.0
    }
}

struct Bounds { var west: Double, south: Double, east: Double, north: Double }

/// The map, centred on and limited to a region (India): the camera starts with the whole region in view, cannot
/// zoom out past it and cannot be dragged outside it, so only that part of the world is ever shown.
struct CgMapView: UIViewRepresentable {
    @ObservedObject var controller: MapController
    var region: Region, style: MapStyleSource?, topInset: CGFloat, bottomInset: CGFloat

    func makeCoordinator() -> Coordinator { Coordinator(controller) }

    func makeUIView(context: Context) -> MLNMapView {
        let m = MLNMapView(frame: .zero)
        m.delegate = context.coordinator
        m.automaticallyAdjustsContentInset = false
        m.logoView.isHidden = true
        m.compassView.isHidden = true
        m.attributionButton.tintColor = UIColor(Cg.text3)
        m.allowsRotating = false; m.allowsTilting = false
        m.maximumZoomLevel = 19
        controller.mapView = m
        return m
    }

    func updateUIView(_ m: MLNMapView, context: Context) {
        let c = context.coordinator
        if let s = style, c.appliedStyle != s {
            c.appliedStyle = s
            switch s { case .url(let u): m.styleURL = u; case .file(let u): m.styleURL = u }
        }
        c.region = region
        guard m.bounds.width > 0 else { return }
        let key = "\(region.id)-\(Int(m.bounds.width))x\(Int(m.bounds.height))-\(Int(topInset))-\(Int(bottomInset))"
        if c.fitKey != key {
            c.fitKey = key
            // Moving the camera publishes changes, which must not happen while SwiftUI is updating views.
            let controller = self.controller
            DispatchQueue.main.async {
                let b = MLNCoordinateBounds(sw: CLLocationCoordinate2D(latitude: region.south, longitude: region.west), ne: CLLocationCoordinate2D(latitude: region.north, longitude: region.east))
                let cam = m.cameraThatFitsCoordinateBounds(b, edgePadding: UIEdgeInsets(top: topInset, left: 24, bottom: bottomInset, right: 24))
                m.setCamera(cam, animated: false)
                let z = m.zoomLevel
                m.minimumZoomLevel = max(2, z - 0.3)
                controller.homeZoom = z
                controller.tick += 1
            }
        }
    }

    @MainActor
    final class Coordinator: NSObject, MLNMapViewDelegate {
        let controller: MapController
        var appliedStyle: MapStyleSource?
        var fitKey = ""
        var region = Region.india
        init(_ c: MapController) { controller = c }

        func mapView(_ mapView: MLNMapView, didFinishLoading style: MLNStyle) { controller.ready = true; controller.onIdle() }
        func mapViewRegionIsChanging(_ mapView: MLNMapView) { controller.tick += 1 }
        func mapView(_ mapView: MLNMapView, regionDidChangeAnimated animated: Bool) { controller.tick += 1; controller.onIdle() }
        /// Keep the camera inside the region (a little margin), so only that part of the world is shown.
        func mapView(_ mapView: MLNMapView, shouldChangeFrom oldCamera: MLNMapCamera, to newCamera: MLNMapCamera) -> Bool {
            let c = newCamera.centerCoordinate
            return c.latitude >= region.south - 1 && c.latitude <= region.north + 1 && c.longitude >= region.west - 1 && c.longitude <= region.east + 1
        }
    }
}

