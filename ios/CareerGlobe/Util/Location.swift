import CoreLocation

/// One-shot "where am I", asked only when the Near me button is pressed.
@MainActor
final class LocationProvider: NSObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var cont: CheckedContinuation<CLLocation, Error>?
    override init() { super.init(); manager.delegate = self; manager.desiredAccuracy = kCLLocationAccuracyHundredMeters }

    func current() async throws -> CLLocation {
        switch manager.authorizationStatus {
        case .denied, .restricted: throw ApiError(status: 0, code: "denied", message: "Location is blocked for this app. Allow it in Settings, then try again.")
        default: break
        }
        return try await withCheckedThrowingContinuation { k in
            cont = k
            if manager.authorizationStatus == .notDetermined { manager.requestWhenInUseAuthorization() } else { manager.requestLocation() }
        }
    }
    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        Task { @MainActor in
            switch manager.authorizationStatus {
            case .authorizedWhenInUse, .authorizedAlways: if cont != nil { manager.requestLocation() }
            case .denied, .restricted: cont?.resume(throwing: ApiError(status: 0, code: "denied", message: "Location is blocked for this app. Allow it in Settings, then try again.")); cont = nil
            default: break
            }
        }
    }
    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        Task { @MainActor in if let l = locations.last { cont?.resume(returning: l); cont = nil } }
    }
    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in cont?.resume(throwing: ApiError(status: 0, code: "location", message: "Your phone could not find your location. Check that location is on.")); cont = nil }
    }
}
