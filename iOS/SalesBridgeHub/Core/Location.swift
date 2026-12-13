import CoreLocation

/// One-shot device location for visit check-in and check-out.
@MainActor
final class GeoLocation: NSObject, CLLocationManagerDelegate {
    static let shared = GeoLocation()

    private let manager = CLLocationManager()
    private var authWaiters: [CheckedContinuation<Void, Never>] = []
    private var fixWaiters: [CheckedContinuation<CLLocation?, Never>] = []
    private var generation = 0

    override private init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyNearestTenMeters
    }

    /// Where the device is, rounded to 6 decimals; nil when location isn't allowed or no fix comes within 12 seconds.
    /// Asks for permission the first time. The server decides whether a location is required.
    func current() async -> (lat: Double?, lng: Double?) {
        if manager.authorizationStatus == .notDetermined {
            await withCheckedContinuation { c in
                authWaiters.append(c)
                manager.requestWhenInUseAuthorization()
            }
        }
        let status = manager.authorizationStatus
        guard status != .denied && status != .restricted && status != .notDetermined else { return (nil, nil) }

        let location = await withCheckedContinuation { (c: CheckedContinuation<CLLocation?, Never>) in
            fixWaiters.append(c)
            guard fixWaiters.count == 1 else { return } // a request is already running
            generation += 1
            let mine = generation
            manager.requestLocation()
            Task { @MainActor in
                try? await Task.sleep(nanoseconds: 12_000_000_000)
                if self.generation == mine { self.finish(self.manager.location) } // fall back to the last known position
            }
        }
        guard let c = location?.coordinate else { return (nil, nil) }
        return (round6(c.latitude), round6(c.longitude))
    }

    private func round6(_ v: Double) -> Double { (v * 1_000_000).rounded() / 1_000_000 }

    private func finish(_ location: CLLocation?) {
        generation += 1
        let waiters = fixWaiters
        fixWaiters = []
        waiters.forEach { $0.resume(returning: location) }
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        MainActor.assumeIsolated {
            guard manager.authorizationStatus != .notDetermined else { return }
            let waiters = authWaiters
            authWaiters = []
            waiters.forEach { $0.resume() }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        MainActor.assumeIsolated { finish(locations.last) }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        MainActor.assumeIsolated { finish(manager.location) }
    }
}
