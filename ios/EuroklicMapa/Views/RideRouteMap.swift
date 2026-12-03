import MapKit
import SwiftUI
import UIKit

/// Mapa spojení v průvodci: trasa jízdy po silnici nebo po kolejích (jak ji dopočítal server), úseky pěšky
/// po chodnících (Apple Mapy, jinak přerušovaná čára), zastávky aktuálního úseku, cíl a poloha telefonu.
/// Bez internetu zůstane trasa a zastávky vidět, jen bez podkladových dlaždic.
struct RideRouteMap: UIViewRepresentable {
    let journey: Journey
    let rideIndex: Int
    let destination: CLLocationCoordinate2D?
    /// `true` = mapa jede s polohou telefonu, `false` = ukazuje celý aktuální úsek.
    let follow: Bool
    /// `false` = jen náhled na stránce (nezachytává tahy, stránka se přes něj dá posouvat).
    var interactive = true

    func makeUIView(context: Context) -> MKMapView {
        let map = MKMapView()
        map.delegate = context.coordinator
        map.showsUserLocation = true
        map.isRotateEnabled = false
        map.preferredConfiguration = MKStandardMapConfiguration()
        map.applyBasemap(MapProvider.stored, attribution: true)
        map.isAccessibilityElement = false
        map.isScrollEnabled = interactive
        map.isZoomEnabled = interactive
        return map
    }

    func updateUIView(_ map: MKMapView, context: Context) {
        let coordinator = context.coordinator
        map.isScrollEnabled = interactive
        map.isZoomEnabled = interactive
        let key = "\(journey.id)|\(rideIndex)|\(destination?.latitude ?? 0)|\(destination?.longitude ?? 0)"
        if coordinator.key != key {
            coordinator.key = key
            coordinator.rebuild(map, journey: journey, rideIndex: rideIndex, destination: destination)
            coordinator.fit(map)
        }
        if coordinator.follow != follow {
            coordinator.follow = follow
            if follow {
                map.setUserTrackingMode(.follow, animated: true)
            } else {
                map.setUserTrackingMode(.none, animated: false)
                coordinator.fit(map)
            }
        }
    }

    func makeCoordinator() -> Coordinator { Coordinator() }

    // MARK: Typy overlayů a anotací

    final class RideLine: MKPolyline {
        var mode: String?
        var isCurrent = false
        var isWalk = false
        var isPast = false
    }

    final class StopPin: NSObject, MKAnnotation {
        enum Kind { case board, exit, middle, destination }
        let coordinate: CLLocationCoordinate2D
        let title: String?
        let kind: Kind

        init(coordinate: CLLocationCoordinate2D, title: String, kind: Kind) {
            self.coordinate = coordinate
            self.title = title
            self.kind = kind
        }
    }

    final class Coordinator: NSObject, MKMapViewDelegate {
        var key = ""
        var follow = false
        private var generation = 0
        private var currentRect: MKMapRect = .null

        func fit(_ map: MKMapView) {
            guard !currentRect.isNull, currentRect.size.width > 0 || currentRect.size.height > 0 else { return }
            map.setVisibleMapRect(
                currentRect,
                edgePadding: UIEdgeInsets(top: 36, left: 28, bottom: 36, right: 28),
                animated: false
            )
        }

        func rebuild(_ map: MKMapView, journey: Journey, rideIndex: Int, destination: CLLocationCoordinate2D?) {
            generation += 1
            let generation = generation
            map.removeOverlays(map.overlays.filter { $0 is RideLine })
            map.removeAnnotations(map.annotations.filter { $0 is StopPin })
            currentRect = .null

            var rideNumber = -1
            var lastRideEnd: CLLocationCoordinate2D?
            var walks: [(CLLocationCoordinate2D, CLLocationCoordinate2D)] = []
            for leg in journey.legs {
                switch leg {
                case .ride(let ride):
                    rideNumber += 1
                    let points = ride.routePoints.map { CLLocationCoordinate2D(latitude: $0.lat, longitude: $0.lng) }
                    guard points.count >= 2 else { continue }
                    var coordinates = points
                    let line = RideLine(coordinates: &coordinates, count: coordinates.count)
                    line.mode = ride.mode
                    line.isCurrent = rideNumber == rideIndex
                    line.isPast = rideNumber < rideIndex
                    map.addOverlay(line, level: .aboveLabels)
                    if rideNumber == rideIndex {
                        currentRect = line.boundingMapRect
                        addPins(for: ride, to: map)
                    }
                    lastRideEnd = points.last
                case .walk(let walk):
                    if let from = walk.from.coordinate, let to = walk.to.coordinate,
                       !(walk.from.name == walk.to.name && walk.seconds <= 90) {
                        walks.append((from, to))
                    }
                }
            }
            if let lastRideEnd, let destination, rideNumber >= 0 {
                walks.append((lastRideEnd, destination))
            }
            if let destination {
                map.addAnnotation(StopPin(coordinate: destination, title: L("Cíl"), kind: .destination))
                if rideIndex > rideNumber {
                    // Zbývá chůze k cíli: ukážeme ji celou.
                    let points = [lastRideEnd, destination].compactMap { $0 }.map { MKMapPoint($0) }
                    currentRect = points.reduce(MKMapRect.null) { rect, point in
                        rect.union(MKMapRect(origin: point, size: MKMapSize(width: 1, height: 1)))
                    }
                }
            }
            for (from, to) in walks {
                addWalk(from: from, to: to, onMap: map, generation: generation)
            }
        }

        private func addPins(for ride: JourneyRide, to map: MKMapView) {
            for (index, stop) in ride.stops.enumerated() {
                guard let lat = stop.lat, let lng = stop.lng else { continue }
                let kind: StopPin.Kind = index == 0 ? .board : (index == ride.stops.count - 1 ? .exit : .middle)
                map.addAnnotation(StopPin(coordinate: CLLocationCoordinate2D(latitude: lat, longitude: lng), title: stop.name, kind: kind))
            }
            if ride.stops.count < 2 {
                if let lat = ride.from.lat, let lng = ride.from.lng {
                    map.addAnnotation(StopPin(coordinate: CLLocationCoordinate2D(latitude: lat, longitude: lng), title: ride.from.name, kind: .board))
                }
                if let lat = ride.to.lat, let lng = ride.to.lng {
                    map.addAnnotation(StopPin(coordinate: CLLocationCoordinate2D(latitude: lat, longitude: lng), title: ride.to.name, kind: .exit))
                }
            }
        }

        /// Nejdřív přerušovaná čára, a když Apple najde trasu po chodnících, nahradí se jí.
        private func addWalk(from: CLLocationCoordinate2D, to: CLLocationCoordinate2D, onMap map: MKMapView, generation: Int) {
            var straight = [from, to]
            let fallback = RideLine(coordinates: &straight, count: 2)
            fallback.isWalk = true
            map.addOverlay(fallback, level: .aboveLabels)

            let request = MKDirections.Request()
            request.source = MKMapItem(placemark: MKPlacemark(coordinate: from))
            request.destination = MKMapItem(placemark: MKPlacemark(coordinate: to))
            request.transportType = .walking
            Task { @MainActor [weak self, weak map] in
                guard let route = try? await MKDirections(request: request).calculate().routes.first,
                      let self, let map, self.generation == generation else { return }
                let count = route.polyline.pointCount
                var coordinates = [CLLocationCoordinate2D](repeating: kCLLocationCoordinate2DInvalid, count: count)
                route.polyline.getCoordinates(&coordinates, range: NSRange(location: 0, length: count))
                let line = RideLine(coordinates: &coordinates, count: count)
                line.isWalk = true
                map.removeOverlay(fallback)
                map.addOverlay(line, level: .aboveLabels)
            }
        }

        // MARK: MKMapViewDelegate

        func mapView(_ mapView: MKMapView, rendererFor overlay: MKOverlay) -> MKOverlayRenderer {
            if let tiles = overlay as? MKTileOverlay {
                return MKTileOverlayRenderer(tileOverlay: tiles)
            }
            guard let line = overlay as? RideLine else { return MKOverlayRenderer(overlay: overlay) }
            let renderer = MKPolylineRenderer(polyline: line)
            renderer.lineCap = .round
            renderer.lineJoin = .round
            if line.isWalk {
                renderer.strokeColor = .systemGray
                renderer.lineWidth = 5
                renderer.lineDashPattern = [1, 8]
            } else {
                renderer.strokeColor = Self.color(for: line.mode).withAlphaComponent(line.isCurrent ? 1 : (line.isPast ? 0.35 : 0.6))
                renderer.lineWidth = line.isCurrent ? 7 : 4
            }
            return renderer
        }

        func mapView(_ mapView: MKMapView, viewFor annotation: MKAnnotation) -> MKAnnotationView? {
            guard let pin = annotation as? StopPin else { return nil }
            switch pin.kind {
            case .middle:
                let view = mapView.dequeueReusableAnnotationView(withIdentifier: "middle")
                    ?? MKAnnotationView(annotation: pin, reuseIdentifier: "middle")
                view.annotation = pin
                view.image = Self.dot
                view.canShowCallout = true
                view.displayPriority = .defaultLow
                return view
            case .board, .exit, .destination:
                let view = (mapView.dequeueReusableAnnotationView(withIdentifier: "marker") as? MKMarkerAnnotationView)
                    ?? MKMarkerAnnotationView(annotation: pin, reuseIdentifier: "marker")
                view.annotation = pin
                view.canShowCallout = true
                view.displayPriority = .required
                switch pin.kind {
                case .board:
                    view.markerTintColor = .systemGreen
                    view.glyphImage = UIImage(systemName: "figure.walk.arrival")
                case .exit:
                    view.markerTintColor = .systemRed
                    view.glyphImage = UIImage(systemName: "arrow.down.to.line")
                default:
                    view.markerTintColor = UIColor(Theme.brand)
                    view.glyphImage = UIImage(systemName: "flag.fill")
                }
                return view
            }
        }

        private static let dot: UIImage = {
            let size = CGSize(width: 12, height: 12)
            return UIGraphicsImageRenderer(size: size).image { _ in
                let rect = CGRect(origin: .zero, size: size).insetBy(dx: 1.5, dy: 1.5)
                UIColor.white.setFill()
                UIBezierPath(ovalIn: rect).fill()
                UIColor.darkGray.setStroke()
                let path = UIBezierPath(ovalIn: rect)
                path.lineWidth = 2
                path.stroke()
            }
        }()

        private static func color(for mode: String?) -> UIColor {
            switch mode {
            case "tram": return .systemRed
            case "metro": return .systemGreen
            case "train": return .systemPurple
            case "trolleybus": return .systemTeal
            default: return UIColor(Theme.brand)
            }
        }
    }
}

extension JourneyStop {
    var coordinate: CLLocationCoordinate2D? {
        guard let lat, let lng else { return nil }
        return CLLocationCoordinate2D(latitude: lat, longitude: lng)
    }
}
